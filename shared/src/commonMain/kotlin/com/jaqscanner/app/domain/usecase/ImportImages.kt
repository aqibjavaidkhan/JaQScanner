package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.engine.ScanEngine
import com.jaqscanner.app.domain.model.NormPoint
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.PageEdits
import com.jaqscanner.app.domain.model.Quad
import com.jaqscanner.app.domain.model.ScanFilter
import com.jaqscanner.app.domain.pdf.readJpegInfo
import com.jaqscanner.app.domain.repository.AppClock
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.repository.IdGenerator
import com.jaqscanner.app.domain.repository.ImageImporter
import com.jaqscanner.app.domain.repository.ImageStore
import com.jaqscanner.app.domain.repository.SettingsRepository
import com.jaqscanner.app.domain.repository.SourcePage
import kotlin.math.hypot
import kotlinx.coroutines.CancellationException

/** A page still to be imported. It keeps [id] once it is stored. */
data class WaitingPage(val id: String, val source: String)

/** What a photo shows, and so how it is cut. */
enum class PhotoContent { Page, OpenBook, AsItIs }

/** What the user or the task already settled; the rest is found or comes from the settings. */
data class PhotoCut(val quad: Quad? = null, val filter: ScanFilter? = null)

private const val FILE_SCHEME = "file://"

data class ImportResult(val documentId: String?, val pageIds: List<String>, val failed: Int, val total: Int)

class ImportImages(
    private val documents: DocumentRepository,
    private val importer: ImageImporter,
    private val images: ImageStore,
    private val engine: ScanEngine,
    private val renderPage: RenderPage,
    private val settings: SettingsRepository,
    private val ids: IdGenerator,
    private val clock: AppClock,
) {
    /** [asDrafts] is for photos the camera wrote itself. They are stored at once and rendered later, by [FinishDrafts]. */
    suspend operator fun invoke(
        sources: List<String>,
        intoDocument: String? = null,
        folderId: String? = null,
        content: PhotoContent = PhotoContent.Page,
        cut: PhotoCut = PhotoCut(),
        title: String? = null,
        asDrafts: Boolean = false,
        onWaiting: (List<WaitingPage>) -> Unit = {},
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): ImportResult {
        val workingCopies = sources.map { images.previewPath("import_${ids.newId()}.pdf") }
        try {
            return importPages(sources.zip(workingCopies).flatMap { (source, copy) -> pagesOf(source, copy) }, intoDocument, folderId, content, cut, title, asDrafts, onWaiting, onProgress)
        } finally {
            workingCopies.forEach(images::delete)
        }
    }

    private suspend fun pagesOf(source: String, workingCopy: String): List<SourcePage> = try {
        importer.pagesOf(source, workingCopy)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        listOf(SourcePage(source, isPhoto = true))  // Fails again below, where it is counted.
    }

    private suspend fun importPages(
        sources: List<SourcePage>,
        intoDocument: String?,
        folderId: String?,
        content: PhotoContent,
        cut: PhotoCut,
        title: String?,
        asDrafts: Boolean,
        onWaiting: (List<WaitingPage>) -> Unit,
        onProgress: (done: Int, total: Int) -> Unit,
    ): ImportResult {
        var documentId = intoDocument
        var failed = 0
        val imported = mutableListOf<String>()
        val waiting = sources.map { WaitingPage(ids.newId(), it.uri) }
        onWaiting(waiting)
        sources.forEachIndexed { index, source ->
            // A new document is only created once a first image decodes, so a failed import leaves nothing behind.
            val pageId = waiting[index].id
            val staged = images.previewPath("import_$pageId.jpg")
            try {
                // The camera's own photos can be read as they are.
                val photo = if (asDrafts) source.uri.removePrefix(FILE_SCHEME) else staged.also { importer.import(source.uri, it) }
                val cuts = if (source.isPhoto && content != PhotoContent.AsItIs) cutPhoto(photo, content, cut) else listOf(PageEdits(filter = ScanFilter.Original))
                val target = documentId
                    ?: documents.createDocument(title ?: clock.newDocumentTitle(), folderId).also { documentId = it }
                cuts.forEachIndexed { part, edits ->
                    val id = if (part == 0) pageId else ids.newId()
                    documents.appendPage(newPage(id, target, photo, edits, asDrafts))
                    imported += id
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // One unreadable image must not lose the others.
                failed++
            } finally {
                images.delete(staged)
            }
            onWaiting(waiting.drop(index + 1))
            onProgress(index + 1, sources.size)
        }
        if (imported.isEmpty() && intoDocument == null) {
            documentId?.let { documents.delete(setOf(it)) }
            documentId = null
        }
        return ImportResult(documentId, imported, failed, sources.size)
    }

    private suspend fun cutPhoto(path: String, content: PhotoContent, cut: PhotoCut): List<PageEdits> {
        val prefs = settings.settings.value
        val quad = cut.quad ?: if (prefs.autoCrop) engine.detectPage(path).quad else Quad.Full
        val whole = PageEdits(quad = quad, filter = cut.filter ?: prefs.defaultFilter)
        return if (content == PhotoContent.OpenBook) whole.bookPages(readJpegInfo(images.read(path)).run { width.toFloat() / height }) else listOf(whole)
    }

    private suspend fun newPage(id: String, documentId: String, source: String, edits: PageEdits, asDraft: Boolean): Page {
        val original = images.newOriginalPath(documentId, id)
        images.write(original, images.read(source))
        val draft = Page(id, documentId, position = 0, original, processedPath = original, thumbnailPath = original, width = 0, height = 0, edits)
        return if (asDraft) draft else renderPage(draft)
    }
}

/** An open book is wider than high. If it is not in the photo, the phone was held sideways with its top to the left. */
internal fun PageEdits.bookPages(photoAspect: Float): List<PageEdits> {
    fun length(a: NormPoint, b: NormPoint) = hypot((a.x - b.x) * photoAspect, a.y - b.y)
    val sideways = quad.run { length(topLeft, topRight) + length(bottomLeft, bottomRight) < length(topLeft, bottomLeft) + length(topRight, bottomRight) }
    if (!sideways) return quad.halves().toList().map { copy(quad = it) }
    val upright = quad.rotated(SIDEWAYS_TURNS).halves()
    return upright.toList().map { copy(quad = it.rotated(4 - SIDEWAYS_TURNS), quarterTurns = SIDEWAYS_TURNS) }
}

private const val SIDEWAYS_TURNS = 3
