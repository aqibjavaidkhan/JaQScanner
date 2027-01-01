package com.jaqscanner.app.domain.engine

import com.jaqscanner.app.domain.model.A4_ASPECT
import com.jaqscanner.app.domain.model.Mark
import com.jaqscanner.app.domain.model.PageEdits
import com.jaqscanner.app.domain.model.PlacedImage
import com.jaqscanner.app.domain.model.Quad

data class ImageSize(val width: Int, val height: Int) {
    val aspectRatio: Float get() = width.toFloat() / height
}

/** [confidence] is 0 when no page was found, in which case [quad] covers the whole image. */
data class Detection(val quad: Quad, val confidence: Float) {
    val found: Boolean get() = confidence > 0f
}

/** Pixels of 4 bytes each, as the sensor delivered them; [quarterTurns] clockwise turns make them upright. */
class CameraFrame(
    val pixels: ByteArray,
    val width: Int,
    val height: Int,
    val rowBytes: Int,
    val quarterTurns: Int,
    val blueFirst: Boolean,
) {
    val uprightAspect: Float get() = if (quarterTurns % 2 == 0) width.toFloat() / height else height.toFloat() / width
}

class ScanEngineException(message: String) : Exception(message)

/** On-device image work. File in, file out: no native handle ever crosses this boundary. */
interface ScanEngine {
    suspend fun detectPage(imagePath: String): Detection

    suspend fun detectPage(frame: CameraFrame): Detection

    /**
     * Applies [edits] to [sourcePath] and writes a JPEG to [targetPath].
     * [maxSide] caps the long edge of the result; 0 keeps full resolution.
     */
    suspend fun render(
        sourcePath: String,
        targetPath: String,
        edits: PageEdits,
        maxSide: Int = 0,
        jpegQuality: Int = 92,
    ): ImageSize

    /** Writes a small picture of the paper alone, without what is written on it. */
    suspend fun clearPaper(sourcePath: String, targetPath: String)

    /** Re-encodes an image without changing its look, only its size and compression. */
    suspend fun recompress(sourcePath: String, targetPath: String, maxSide: Int, jpegQuality: Int): ImageSize
}

interface SheetPainter {
    /** Writes a white sheet with the images on it, A4 at 300 dpi if nothing else is asked for. [height] is in widths, [pixels] is the width. */
    suspend fun paintSheet(targetPath: String, placed: List<PlacedImage>, height: Float = 1 / A4_ASPECT, pixels: Int = 2480)
}

interface MarkPainter {
    /** Draws the marks into the image file. */
    suspend fun paint(imagePath: String, marks: List<Mark>, jpegQuality: Int)
}
