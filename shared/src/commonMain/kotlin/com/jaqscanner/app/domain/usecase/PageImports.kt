package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.repository.AppClock
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.repository.ImageImporter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [failure] is set once an import that lost some pages has ended. */
data class PageImport(val job: Job, val waiting: List<WaitingPage>, val failure: ImportResult? = null)

data class OpenedImport(val documentId: String, val asGrid: Boolean)

/** Imports several images or a PDF into a new document that can be opened, and left, while they are still coming in. */
class PageImports(
    private val documents: DocumentRepository,
    private val importImages: ImportImages,
    private val importer: ImageImporter,
    private val clock: AppClock,
    dispatcher: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val imports = MutableStateFlow<Map<String, PageImport>>(emptyMap())

    fun observe(documentId: String): Flow<PageImport?> = imports.map { it[documentId] }.distinctUntilChanged()

    fun forget(documentId: String) = imports.update { it - documentId }

    /** Returns null for a single photo, which is reviewed before it becomes a document. */
    suspend fun start(sources: List<String>, folderId: String?): OpenedImport? {
        val pdfTitle = sources.singleOrNull()?.let { importer.pdfTitle(it) ?: return null }
        val documentId = documents.createDocument(pdfTitle?.ifBlank { null } ?: clock.newDocumentTitle(), folderId)
        val job = scope.launch(start = CoroutineStart.LAZY) { import(sources, documentId) }
        imports.update { it + (documentId to PageImport(job, sources.mapIndexed { index, source -> WaitingPage("$index", source) })) }
        job.start()
        scope.launch { stopWhenDeleted(documentId, job) }
        return OpenedImport(documentId, asGrid = pdfTitle == null)
    }

    /** Called when a document is left. One that got no page from its import has nothing to show later. */
    fun discardIfEmpty(documentId: String) {
        scope.launch {
            imports.value[documentId]?.job?.join()
            if (documents.pages(documentId).isEmpty()) {
                forget(documentId)
                documents.delete(setOf(documentId))
            }
        }
    }

    private suspend fun import(sources: List<String>, documentId: String) {
        val result = importImages(
            sources, intoDocument = documentId,
            onWaiting = { waiting -> change(documentId) { it.copy(waiting = waiting) } },
        )
        if (result.failed == 0) forget(documentId) else change(documentId) { it.copy(failure = result) }
    }

    private suspend fun stopWhenDeleted(documentId: String, job: Job) = coroutineScope {
        val deletion = launch {
            documents.observeDocument(documentId).first { it == null }
            job.cancel()
        }
        job.join()
        deletion.cancel()
        if (job.isCancelled) {
            forget(documentId)
            // The page being written when its document went may have left files behind.
            documents.delete(setOf(documentId))
        }
    }

    private fun change(documentId: String, change: (PageImport) -> PageImport) =
        imports.update { all -> all[documentId]?.let { all + (documentId to change(it)) } ?: all }
}
