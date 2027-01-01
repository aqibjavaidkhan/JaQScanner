package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.engine.SheetPainter
import com.jaqscanner.app.domain.model.CollageLayout
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.repository.IdGenerator
import com.jaqscanner.app.domain.repository.ImageStore

/** Puts the pages of a document on A4 sheets, several to a sheet, and stores the sheets as a new document. Returns null if any sheet is lost. */
class MakeCollage(
    private val documents: DocumentRepository,
    private val images: ImageStore,
    private val painter: SheetPainter,
    private val importImages: ImportImages,
    private val ids: IdGenerator,
    private val finishDrafts: FinishDrafts,
) {
    suspend operator fun invoke(documentId: String, layout: CollageLayout): String? {
        finishDrafts(documentId)
        val sheets = layout.sheets(documents.pages(documentId)).map { images.previewPath("sheet_${ids.newId()}.jpg") to it }
        try {
            sheets.forEach { (path, placed) -> painter.paintSheet(path, placed) }
            val folderId = documents.document(documentId)?.folderId
            val stored = importImages(sheets.map { "file://${it.first}" }, folderId = folderId, content = PhotoContent.AsItIs)
            if (stored.failed == 0) return stored.documentId
            stored.documentId?.let { documents.delete(setOf(it)) }
            return null
        } finally {
            sheets.forEach { images.delete(it.first) }
        }
    }
}
