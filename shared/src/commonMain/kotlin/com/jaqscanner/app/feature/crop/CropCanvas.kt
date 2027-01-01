package com.jaqscanner.app.feature.crop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.on
import com.jaqscanner.app.core.ui.polygon
import com.jaqscanner.app.domain.model.NormPoint
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.Quad
import kotlin.math.min

/** What the finger holds: a corner (0..3) or the edge that starts at that corner. */
private data class Grip(val index: Int, val isCorner: Boolean)

private const val PREVIEW_PX = 2048
private const val MAGNIFICATION = 2.5f

/** The original photo with a draggable page outline. Works in displayed (turned) space and reports original space. */
@Composable
fun CropCanvas(imagePath: String, quad: Quad, turns: Int, onQuadChange: (Quad) -> Unit, modifier: Modifier = Modifier, margin: Dp = 20.dp, shade: Float = 0.55f) {
    val context = LocalPlatformContext.current
    val painter = rememberAsyncImagePainter(
        remember(imagePath, context) { ImageRequest.Builder(context).data(imagePath).size(PREVIEW_PX).build() },
    )
    val shown by rememberUpdatedState(quad.rotated(turns))
    val report by rememberUpdatedState { q: Quad -> onQuadChange(q.rotated(-turns)) }
    var grip by remember { mutableStateOf<Grip?>(null) }

    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val bounds = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val reach = with(density) { 36.dp.toPx() }
        val raw = painter.intrinsicSize
        if (!raw.isSpecified || raw.width <= 0f || raw.height <= 0f) return@BoxWithConstraints
        val image = remember(raw, turns, bounds) { fitted(raw, turns, bounds, with(density) { margin.toPx() }) }

        Canvas(
            Modifier.matchParentSize()
                .semantics { contentDescription = "Page outline. Drag corners or edges to fit the paper." }
                .pointerInput(image) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val start = shown
                        val held = grip(start, image, down.position, reach) ?: return@awaitEachGesture
                        down.consume()
                        grip = held
                        var moved = Offset.Zero
                        drag(down.id) { change ->
                            moved += change.position - change.previousPosition
                            change.consume()
                            val dx = moved.x / image.width
                            val dy = moved.y / image.height
                            report(
                                if (held.isCorner) {
                                    val c = start.corners[held.index]
                                    start.withCorner(held.index, NormPoint(c.x + dx, c.y + dy))
                                } else {
                                    start.withEdgeMoved(held.index, dx, dy)
                                },
                            )
                        }
                        grip = null
                    }
                },
        ) {
            drawPhoto(painter, turns, image)
            val corners = shown.corners.map { it.on(image) }
            val outline = polygon(corners)
            val outside = Path().apply {
                op(Path().apply { addRect(image) }, outline, PathOperation.Difference)
            }
            drawPath(outside, Palette.Black.copy(alpha = shade))
            drawOutline(outline, 1f)
            corners.forEachIndexed { i, c ->
                val mid = (c + corners[(i + 1) % 4]) / 2f
                val along = (corners[(i + 1) % 4] - c).let { if (it.getDistance() > 0) it / it.getDistance() else it }
                val half = along * 10.dp.toPx()
                drawLine(Palette.Brand, mid - half, mid + half, 12.dp.toPx(), StrokeCap.Round)
                drawLine(Palette.White, mid - half, mid + half, 8.dp.toPx(), StrokeCap.Round)
                drawCircle(Palette.Brand, 8.dp.toPx(), c)
                drawCircle(Palette.White, 6.dp.toPx(), c)
            }
            grip?.takeIf { it.isCorner }?.let { drawMagnifier(painter, turns, image, outline, corners[it.index]) }
        }
    }
}

private fun fitted(raw: Size, turns: Int, bounds: Size, margin: Float): Rect {
    val size = if (turns % 2 == 0) raw else Size(raw.height, raw.width)
    val s = min((bounds.width - 2 * margin) / size.width, (bounds.height - 2 * margin) / size.height)
    val w = size.width * s
    val h = size.height * s
    return Rect(Offset((bounds.width - w) / 2, (bounds.height - h) / 2), Size(w, h))
}

private fun grip(quad: Quad, image: Rect, at: Offset, reach: Float): Grip? {
    val corners = quad.corners.map { it.on(image) }
    val corner = corners.indices.minBy { (corners[it] - at).getDistance() }
    if ((corners[corner] - at).getDistance() <= reach) return Grip(corner, true)
    val mids = corners.indices.map { (corners[it] + corners[(it + 1) % 4]) / 2f }
    val edge = mids.indices.minBy { (mids[it] - at).getDistance() }
    return Grip(edge, false).takeIf { (mids[edge] - at).getDistance() <= reach }
}

private fun DrawScope.drawPhoto(painter: Painter, turns: Int, image: Rect) {
    val upright = if (turns % 2 == 0) image.size else Size(image.height, image.width)
    withTransform({
        rotate(90f * turns, image.center)
        translate(image.center.x - upright.width / 2, image.center.y - upright.height / 2)
    }) {
        with(painter) { draw(upright) }
    }
}

private fun DrawScope.drawOutline(path: Path, scale: Float) {
    drawPath(path, Palette.Brand, style = Stroke(2.dp.toPx() / scale, join = StrokeJoin.Round))
}

private fun DrawScope.drawMagnifier(painter: Painter, turns: Int, image: Rect, outline: Path, corner: Offset) {
    val radius = 60.dp.toPx()
    val inset = radius + 12.dp.toPx()
    // Sits in the top corner away from the finger.
    val center = Offset(if (corner.x < size.width / 2) size.width - inset else inset, inset)
    val lens = Path().apply { addOval(Rect(center, radius)) }
    clipPath(lens) {
        drawRect(Palette.Black)
        withTransform({
            translate(center.x - corner.x, center.y - corner.y)
            scale(MAGNIFICATION, MAGNIFICATION, corner)
        }) {
            drawPhoto(painter, turns, image)
            drawOutline(outline, MAGNIFICATION)
        }
    }
    drawCircle(Palette.Brand, radius, center, style = Stroke(3.dp.toPx()))
    val arm = 8.dp.toPx()
    drawLine(Palette.White, center - Offset(arm, 0f), center + Offset(arm, 0f), 1.5.dp.toPx())
    drawLine(Palette.White, center - Offset(0f, arm), center + Offset(0f, arm), 1.5.dp.toPx())
}
