package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.core.common.attempt
import com.jaqscanner.app.domain.engine.MarkPainter
import com.jaqscanner.app.domain.engine.ScanEngine
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.PageEdits
import com.jaqscanner.app.domain.model.PageMarks
import com.jaqscanner.app.domain.model.ScanFilter
import com.jaqscanner.app.domain.model.reworded
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.repository.ImageStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Rebuilds a page's processed image and thumbnail. Each render gets fresh paths so image caches never go stale. */
class RenderPage(private val engine: ScanEngine, private val images: ImageStore, private val painter: MarkPainter) {
    suspend operator fun invoke(page: Page): Page {
        val processed = images.newRenderPath(page.documentId, page.id)
        val thumbnail = images.newThumbnailPath(page.documentId, page.id)
        val size = engine.render(page.originalPath, processed, page.edits)
        val marks = page.edits.marks.turnedTo(page.edits.quarterTurns, size.aspectRatio)
        if (marks.items.isNotEmpty()) painter.paint(processed, marks.items, MARKED_QUALITY)
        engine.recompress(processed, thumbnail, THUMBNAIL_SIDE, 80)
        return page.copy(
            processedPath = processed,
            thumbnailPath = thumbnail,
            width = size.width,
            height = size.height,
            edits = page.edits.copy(marks = marks),
        )
    }

    private companion object {
        const val THUMBNAIL_SIDE = 480
        const val MARKED_QUALITY = 95
    }
}

class EditPage(private val documents: DocumentRepository, private val renderPage: RenderPage) {
    private val rendering = Mutex()

    suspend operator fun invoke(pageId: String, change: (PageEdits) -> PageEdits) = rendering.withLock {
        val page = documents.page(pageId) ?: return
        val edits = change(page.edits)
        if (edits == page.edits && !page.isDraft) return
        // Another cut of the photo holds other text.
        val text = page.text?.takeIf { edits.quad == page.edits.quad }?.turned(edits.quarterTurns - page.edits.quarterTurns)
            ?.reworded(page.edits.marks.items, edits.marks.items, page.aspectRatio)
        documents.updatePage(renderPage(page.copy(edits = edits, text = text)))
    }
}

/** Renders the pages that were stored as drafts, so that the camera did not have to wait for it. */
class FinishDrafts(private val documents: DocumentRepository, private val editPage: EditPage, dispatcher: CoroutineDispatcher) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    suspend operator fun invoke(documentId: String) = finish(documents.pages(documentId).filter { it.isDraft })

    fun inBackground() {
        scope.launch {
            // What fails here stays a draft and is tried again later.
            attempt({ finish(documents.drafts()) }) {}
        }
    }

    private suspend fun finish(drafts: List<Page>) = drafts.forEach { page -> editPage(page.id) { it } }
}

/** Small renders of one page, used by the filter strip and the live preview. */
class RenderPreview(private val engine: ScanEngine, private val images: ImageStore, private val painter: MarkPainter) {
    /** Brightness and contrast are left out: the UI applies them live with the same formula the engine uses. */
    suspend operator fun invoke(page: Page, filter: ScanFilter, details: Int, maxSide: Int): String {
        val edits = page.edits.copy(filter = filter, brightness = 0, contrast = 0, details = details)
        val path = images.previewPath("${page.id}_${edits.hashCode().toUInt()}_$maxSide.jpg")
        if (images.size(path) <= 0L) {
            val size = engine.render(page.originalPath, path, edits, maxSide, 85)
            val marks = edits.marks.turnedTo(edits.quarterTurns, size.aspectRatio).items
            if (marks.isNotEmpty()) painter.paint(path, marks, jpegQuality = 85)
        }
        return path
    }

    /** The page as it is stored, but free of the marks on it. */
    suspend fun withoutMarks(page: Page): String {
        if (page.edits.marks.items.isEmpty()) return page.processedPath
        val edits = page.edits.copy(marks = PageMarks())
        val path = images.previewPath("${page.id}_${edits.hashCode().toUInt()}_unmarked.jpg")
        if (images.size(path) <= 0L) engine.render(page.originalPath, path, edits, UNMARKED_SIDE, 90)
        return path
    }

    private companion object {
        const val UNMARKED_SIDE = 2400
    }
}

/** Puts freshly imported pages where an older page was, and removes that page. */
class ReplacePage(private val documents: DocumentRepository) {
    suspend operator fun invoke(documentId: String, oldPageId: String, newPageIds: List<String>) {
        val kept = documents.pages(documentId).map { it.id } - newPageIds.toSet()
        if (oldPageId !in kept) return
        documents.reorderPages(documentId, kept.flatMap { if (it == oldPageId) newPageIds + it else listOf(it) })
        documents.deletePage(oldPageId)
    }
}
