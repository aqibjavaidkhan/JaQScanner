package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.model.ExportFormat
import com.jaqscanner.app.domain.model.ExportQuality
import com.jaqscanner.app.domain.model.PageSize
import com.jaqscanner.app.domain.repository.AppClock
import com.jaqscanner.app.domain.repository.DocumentRepository

/** Stores the pages of a document, joined into one picture, as a new document. */
class SaveLongImage(
    private val documents: DocumentRepository,
    private val exportDocument: ExportDocument,
    private val importImages: ImportImages,
    private val clock: AppClock,
) {
    fun newTitle(): String = clock.newDocumentTitle("Long Image")

    suspend operator fun invoke(documentId: String, title: String): String? {
        val picture = exportDocument(ExportRequest(documentId, ExportFormat.LongImage, PageSize.Auto, ExportQuality.High)).single()
        val folderId = documents.document(documentId)?.folderId
        return importImages(listOf("file://${picture.path}"), folderId = folderId, content = PhotoContent.AsItIs, title = title).documentId
    }
}
