package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.engine.ScanEngine
import com.jaqscanner.app.domain.engine.SheetPainter
import com.jaqscanner.app.domain.model.ExportFormat
import com.jaqscanner.app.domain.model.ExportQuality
import com.jaqscanner.app.domain.model.ExportedFile
import com.jaqscanner.app.domain.model.PageSize
import com.jaqscanner.app.domain.model.longImage
import com.jaqscanner.app.domain.pdf.PdfWriter
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.repository.ImageStore
import kotlin.math.sqrt

private const val LONG_IMAGE_WIDTH = 1440
// Keeps the picture, at 4 bytes per pixel, within what a phone can hold in memory.
private const val LONG_IMAGE_PIXELS = 40_000_000f
private const val LONGEST_JPEG = 65_000f

data class ExportRequest(
    val documentId: String,
    val format: ExportFormat,
    val pageSize: PageSize,
    val quality: ExportQuality,
)

class ExportDocument(
    private val documents: DocumentRepository,
    private val images: ImageStore,
    private val engine: ScanEngine,
    private val painter: SheetPainter,
    private val finishDrafts: FinishDrafts,
) {
    suspend operator fun invoke(request: ExportRequest, onProgress: (done: Int) -> Unit = {}): List<ExportedFile> {
        val document = requireNotNull(documents.document(request.documentId)) { "Document no longer exists" }
        finishDrafts(request.documentId)
        val pages = documents.pages(request.documentId)
        require(pages.isNotEmpty()) { "Document has no pages" }
        val name = safeFileName(document.title)
        images.clearExports()

        return when (request.format) {
            ExportFormat.Pdf -> {
                val writer = PdfWriter(document.title)
                pages.forEachIndexed { i, page ->
                    writer.addJpegPage(images.read(sized(page.processedPath, page.id, request.quality)), request.pageSize)
                    onProgress(i + 1)
                }
                val path = images.exportPath("$name.pdf")
                images.write(path, writer.finish())
                listOf(ExportedFile(path, "application/pdf", images.size(path)))
            }

            ExportFormat.LongImage -> {
                val (placed, height) = longImage(pages)
                val width = minOf(LONG_IMAGE_WIDTH, sqrt(LONG_IMAGE_PIXELS / height).toInt(), (LONGEST_JPEG / height).toInt())
                val path = images.exportPath("$name.jpg")
                painter.paintSheet(path, placed, height, width)
                onProgress(pages.size)
                listOf(ExportedFile(path, "image/jpeg", images.size(path)))
            }

            ExportFormat.Jpeg -> pages.mapIndexed { i, page ->
                val path = images.exportPath(pictureName(document.title, i, pages.size))
                images.write(path, images.read(sized(page.processedPath, page.id, request.quality)))
                onProgress(i + 1)
                ExportedFile(path, "image/jpeg", images.size(path))
            }
        }
    }

    /** High quality embeds the page JPEG untouched, so nothing is lost to a second compression. */
    private suspend fun sized(path: String, pageId: String, quality: ExportQuality): String {
        if (quality.maxSide == 0) return path
        val target = images.previewPath("export_$pageId.jpg")
        engine.recompress(path, target, quality.maxSide, quality.jpegQuality)
        return target
    }
}

internal fun pictureName(title: String, index: Int, count: Int): String {
    val suffix = if (count > 1) "_${(index + 1).toString().padStart(2, '0')}" else ""
    return "${safeFileName(title)}$suffix.jpg"
}

internal fun safeFileName(title: String): String =
    title.map { if (it in "\\/:*?\"<>|" || it < ' ') '_' else it }
        .joinToString("")
        .trim(' ', '.')
        .take(80)
        .ifEmpty { "Scan" }
