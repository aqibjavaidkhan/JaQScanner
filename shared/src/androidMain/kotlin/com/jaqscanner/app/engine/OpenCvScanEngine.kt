package com.jaqscanner.app.engine

import com.jaqscanner.app.domain.engine.CameraFrame
import com.jaqscanner.app.domain.engine.Detection
import com.jaqscanner.app.domain.engine.ImageSize
import com.jaqscanner.app.domain.engine.ScanEngine
import com.jaqscanner.app.domain.engine.ScanEngineException
import com.jaqscanner.app.domain.model.NormPoint
import com.jaqscanner.app.domain.model.PageEdits
import com.jaqscanner.app.domain.model.Quad
import com.jaqscanner.app.engine.nativelib.NativeScanCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual fun createScanEngine(): ScanEngine = OpenCvScanEngine()

internal class OpenCvScanEngine : ScanEngine {
    // One job at a time: a full-size page takes over 100 MB of native memory and OpenCV already uses every core.
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)

    override suspend fun detectPage(imagePath: String): Detection = run { NativeScanCore.detect(imagePath).toDetection() }

    override suspend fun detectPage(frame: CameraFrame): Detection = run {
        with(frame) { NativeScanCore.detectFrame(pixels, width, height, rowBytes, quarterTurns, blueFirst) }.toDetection()
    }

    override suspend fun render(
        sourcePath: String,
        targetPath: String,
        edits: PageEdits,
        maxSide: Int,
        jpegQuality: Int,
    ): ImageSize = run {
        val quad = edits.quad.corners.flatMap { listOf(it.x, it.y) }.toFloatArray()
        NativeScanCore.render(
            sourcePath, targetPath, quad, edits.quarterTurns, edits.filter.nativeId,
            edits.brightness, edits.contrast, edits.details, maxSide, jpegQuality,
        ).toSize()
    }

    override suspend fun clearPaper(sourcePath: String, targetPath: String) = run { NativeScanCore.clearPaper(sourcePath, targetPath) }

    override suspend fun recompress(sourcePath: String, targetPath: String, maxSide: Int, jpegQuality: Int) = run {
        NativeScanCore.recompress(sourcePath, targetPath, maxSide, jpegQuality).toSize()
    }

    private suspend fun <T> run(block: () -> T): T = withContext(dispatcher) {
        try {
            block()
        } catch (e: RuntimeException) {
            throw ScanEngineException(e.message ?: "Scan engine failed")
        }
    }

    private fun FloatArray.toDetection() =
        Detection(Quad.fromCorners(List(4) { NormPoint(this[it * 2], this[it * 2 + 1]) }), this[8])

    private fun Long.toSize() = ImageSize((this ushr 32).toInt(), this.toInt())
}
