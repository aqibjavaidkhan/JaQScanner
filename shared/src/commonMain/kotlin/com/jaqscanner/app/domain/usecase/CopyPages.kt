package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.repository.AppClock
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.repository.IdGenerator
import com.jaqscanner.app.domain.repository.ImageStore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Makes a new document of copies of [pages], in their order. If that fails, nothing of it stays. */
class CopyPages(
    private val documents: DocumentRepository,
    private val images: ImageStore,
    private val ids: IdGenerator,
    private val clock: AppClock,
) {
    suspend operator fun invoke(pages: List<Page>, folderId: String?, tags: List<String> = emptyList()): String {
        val documentId = documents.createDocument(clock.newDocumentTitle(), folderId)
        try {
            pages.forEach { documents.appendPage(copy(it, documentId)) }
            documents.setTags(documentId, tags)
        } catch (e: Throwable) {
            withContext(NonCancellable) { documents.delete(setOf(documentId)) }
            throw e
        }
        return documentId
    }

    private fun copy(page: Page, documentId: String): Page {
        val id = ids.newId()
        fun copied(from: String, to: String) = to.also { images.write(it, images.read(from)) }
        val original = copied(page.originalPath, images.newOriginalPath(documentId, id))
        if (page.isDraft) return page.copy(id = id, documentId = documentId, originalPath = original, processedPath = original, thumbnailPath = original)
        return page.copy(
            id = id,
            documentId = documentId,
            originalPath = original,
            processedPath = copied(page.processedPath, images.newRenderPath(documentId, id)),
            thumbnailPath = copied(page.thumbnailPath, images.newThumbnailPath(documentId, id)),
        )
    }
}
