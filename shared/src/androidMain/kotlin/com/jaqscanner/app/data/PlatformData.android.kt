package com.jaqscanner.app.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.exifinterface.media.ExifInterface
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.jaqscanner.app.data.db.AppDatabase
import com.jaqscanner.app.data.db.DATABASE_FILE
import com.jaqscanner.app.domain.repository.ALL_PHOTOS
import com.jaqscanner.app.domain.repository.ImageImporter
import com.jaqscanner.app.domain.repository.PDF_PAGE
import com.jaqscanner.app.domain.repository.PDF_PAGE_SIDE
import com.jaqscanner.app.domain.repository.PhotoAlbum
import com.jaqscanner.app.domain.repository.PhotoLibrary
import com.jaqscanner.app.domain.repository.SourcePage
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

/** Long-edge cap for stored originals: about 16 MP, sharper than a phone resolves on an A4 page. */
private const val MAX_SIDE = 4608

actual val platformDataModule: Module = module {
    single<RoomDatabase.Builder<AppDatabase>> { Room.databaseBuilder(androidContext(), DATABASE_FILE) }
    single { StorageRoots(androidContext().filesDir.path, androidContext().cacheDir.path) }
    single<FontFamily.Resolver> { createFontFamilyResolver(androidContext()) }
    single<ImageImporter> { AndroidImageImporter(androidContext(), get()) }
    single<PhotoLibrary> { AndroidPhotoLibrary(androidContext(), get()) }
}

internal class AndroidImageImporter(context: Context, private val io: CoroutineDispatcher) : ImageImporter {
    private val resolver: ContentResolver = context.contentResolver

    override suspend fun pdfTitle(sourceUri: String): String? = withContext(io) {
        val uri = Uri.parse(sourceUri)
        val name = try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: RuntimeException) {
            null  // The app that owns the file decides what this throws.
        }.orEmpty()
        val isPdf = resolver.getType(uri) == "application/pdf" || name.endsWith(".pdf", ignoreCase = true)
        if (isPdf) name.substringBeforeLast('.') else null
    }

    override suspend fun pagesOf(sourceUri: String, workingCopy: String): List<SourcePage> = withContext(io) {
        val uri = Uri.parse(sourceUri)
        if (uri.scheme == ContentResolver.SCHEME_FILE || resolver.getType(uri)?.startsWith("image/") == true) return@withContext listOf(SourcePage(sourceUri, isPhoto = true))
        // PdfRenderer needs a file it can seek in, which cloud storage does not give.
        val copy = File(workingCopy)
        open(uri).use { source -> copy.outputStream().use { source.copyTo(it) } }
        if (!copy.startsWithPdfMark()) return@withContext listOf(SourcePage(sourceUri, isPhoto = true))
        val count = openPdf(copy) { it.pageCount }
        List(count) { SourcePage(Uri.fromFile(copy).withPdfPage(it), isPhoto = false) }
    }

    private fun File.startsWithPdfMark(): Boolean {
        val mark = "%PDF-".encodeToByteArray()
        return inputStream().use { source -> ByteArray(mark.size).also { source.read(it) } }.contentEquals(mark)
    }

    private fun <T> openPdf(file: File, use: (PdfRenderer) -> T): T =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).use(use) }

    private fun drawPage(pdf: PdfRenderer, index: Int): Bitmap = pdf.openPage(index).use { page ->
        val s = PDF_PAGE_SIDE.toFloat() / max(page.width, page.height)
        val bitmap = Bitmap.createBitmap((page.width * s).roundToInt().coerceAtLeast(1), (page.height * s).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
        bitmap
    }

    override suspend fun import(sourceUri: String, targetPath: String): Unit = withContext(io) {
        val uri = Uri.parse(sourceUri)
        val pdfPage = uri.pdfPage()
        val bitmap = when {
            pdfPage != null -> openPdf(File(uri.path!!)) { drawPage(it, pdfPage) }
            // ImageDecoder also reads HEIC and applies orientation itself; older versions need both steps by hand.
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> decodeModern(uri)
            else -> decodeLegacy(uri)
        }
        try {
            File(targetPath).outputStream().use {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("Could not store image")
            }
        } finally {
            bitmap.recycle()
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeModern(uri: Uri): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = max(info.size.width, info.size.height)
            if (side > MAX_SIDE) {
                val s = MAX_SIDE.toFloat() / side
                decoder.setTargetSize(
                    (info.size.width * s).roundToInt().coerceAtLeast(1),
                    (info.size.height * s).roundToInt().coerceAtLeast(1),
                )
            }
        }

    private fun decodeLegacy(uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val raw = open(uri).use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Unsupported image")

        val exif = open(uri).use { ExifInterface(it) }
        if (exif.rotationDegrees == 0 && !exif.isFlipped) return raw
        val matrix = Matrix().apply {
            if (exif.isFlipped) postScale(-1f, 1f)
            postRotate(exif.rotationDegrees.toFloat())
        }
        val upright = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (upright !== raw) raw.recycle()
        return upright
    }

    private fun Uri.pdfPage(): Int? = fragment?.removePrefix(PDF_PAGE)?.toIntOrNull()

    private fun Uri.withPdfPage(index: Int): String = buildUpon().fragment("$PDF_PAGE$index").build().toString()

    private fun open(uri: Uri) = resolver.openInputStream(uri) ?: throw IOException("Could not open image")
}

internal class AndroidPhotoLibrary(context: Context, private val io: CoroutineDispatcher) : PhotoLibrary {
    private val resolver: ContentResolver = context.contentResolver

    override suspend fun albums(): List<PhotoAlbum> = withContext(io) {
        val images = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val columns = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.BUCKET_ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        val all = mutableListOf<String>()
        val names = mutableMapOf<String, String>()
        val byAlbum = linkedMapOf<String, MutableList<String>>()
        resolver.query(images, columns, null, null, "${MediaStore.Images.Media.DATE_MODIFIED} DESC")?.use { row ->
            while (row.moveToNext()) {
                val photo = ContentUris.withAppendedId(images, row.getLong(0)).toString()
                val album = row.getString(1).orEmpty()
                all += photo
                names.getOrPut(album) { row.getString(2) ?: "Other" }
                byAlbum.getOrPut(album) { mutableListOf() } += photo
            }
        }
        listOf(PhotoAlbum(ALL_PHOTOS, ALL_PHOTOS, all)) + byAlbum.map { (id, photos) -> PhotoAlbum(id, names.getValue(id), photos) }.sortedBy { it.name }
    }
}
