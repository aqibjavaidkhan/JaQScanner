package com.jaqscanner.app.data

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jaqscanner.app.domain.engine.SheetPainter
import com.jaqscanner.app.domain.model.PlacedImage
import com.jaqscanner.app.domain.repository.ImageStore
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.decodeToImageBitmap

class ComposeSheetPainter(private val images: ImageStore, private val io: CoroutineDispatcher) : SheetPainter {
    override suspend fun paintSheet(targetPath: String, placed: List<PlacedImage>, height: Float, pixels: Int) = withContext(io) {
        fun Float.px() = (this * pixels).roundToInt()
        val sheet = ImageBitmap(pixels, height.px())
        val canvas = Canvas(sheet)
        canvas.drawRect(Rect(Offset.Zero, Size(sheet.width.toFloat(), sheet.height.toFloat())), Paint().apply { color = Color.White })
        val smooth = Paint().apply { filterQuality = FilterQuality.High }
        placed.forEach {
            canvas.save()
            if (it.corner > 0f) {
                val corner = CornerRadius(it.corner * pixels)
                val area = Rect(Offset(it.left, it.top) * pixels.toFloat(), Size(it.width, it.height) * pixels.toFloat())
                canvas.clipPath(Path().apply { addRoundRect(RoundRect(area, corner)) })
            }
            canvas.drawImageRect(
                images.read(it.path).decodeToImageBitmap(),
                dstOffset = IntOffset(it.left.px(), it.top.px()), dstSize = IntSize(it.width.px(), it.height.px()), paint = smooth,
            )
            canvas.restore()
        }
        images.write(targetPath, sheet.toJpeg(95))
    }
}
