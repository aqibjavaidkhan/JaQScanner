package com.jaqscanner.app.feature.markup

import com.jaqscanner.app.domain.model.contains
import com.jaqscanner.app.domain.model.turned
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.drawMarks
import com.jaqscanner.app.domain.model.InkLine
import com.jaqscanner.app.domain.model.MarkFrame
import com.jaqscanner.app.domain.model.MarkPoint
import com.jaqscanner.app.domain.model.PlacedMark

private const val SMALLEST_FRAME = 0.04f
private val HandleSize = 24.dp
// Leaves a small mark in sight between its handles.
private val SmallestOutline = DpSize(72.dp, 40.dp)

data class Pen(val width: Float, val color: Int = 0, val erases: Boolean = false)

/** Actions on the selected mark. Those left out have no handle. */
internal class FrameActions(val onChange: (PlacedMark) -> Unit, val onRemove: (() -> Unit)? = null, val onEdit: (() -> Unit)? = null)

/** With a [pen], a finger draws; without one, taps are reported with the mark they hit. */
@Composable
internal fun MarkupPage(
    marked: MarkedPage,
    tool: MarkupTool,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    frameActions: FrameActions? = null,
    showsMarks: Boolean = true,
    pen: Pen? = null,
    continuesDrawing: Boolean = false,
    onLine: (InkLine) -> Unit = {},
    onTap: (at: MarkPoint, markIndex: Int?) -> Unit = { _, _ -> },
) {
    val texts = rememberTextMeasurer()
    val currentMarks by rememberUpdatedState(marked.marks)
    val currentTap by rememberUpdatedState(onTap)
    var line by remember { mutableStateOf<InkLine?>(null) }
    BoxWithConstraints(modifier.aspectRatio(marked.page.aspectRatio)) {
        val unit = constraints.maxWidth.toFloat()
        // Until the clean image is there, the stored one already shows the marks.
        AsyncImage(marked.imagePath ?: marked.page.processedPath, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Canvas(
            Modifier.fillMaxSize().then(
                if (pen != null) Modifier.penInput(pen, unit, { line = it }, { finished -> line = null; finished?.let(onLine) })
                else Modifier.pointerInput(unit) {
                    detectTapGestures { at ->
                        val point = MarkPoint(at.x / unit, at.y / unit)
                        currentTap(point, currentMarks.indexOfLast { it is PlacedMark && point in it.frame }.takeIf { it >= 0 })
                    }
                },
            ),
        ) {
            if (marked.imagePath != null && showsMarks) {
                val drawing = line
                drawMarks(if (drawing != null) marked.marks.withLine(drawing, tool, continuesDrawing) else marked.marks, texts, marked.fills)
            }
        }
        val selected = selectedIndex?.let { marked.marks.getOrNull(it) } as? PlacedMark
        if (selected != null && frameActions != null) SelectedFrame(selected, unit, frameActions)
    }
}

/** A second finger ends the line without keeping it, so that pinching leaves no trace. */
private fun Modifier.penInput(pen: Pen, unit: Float, onDrawing: (InkLine) -> Unit, onFinished: (InkLine?) -> Unit) = pointerInput(pen, unit) {
    awaitEachGesture {
        fun point(at: Offset) = MarkPoint(at.x / unit, at.y / unit)
        var line = InkLine(listOf(point(awaitFirstDown(requireUnconsumed = false).position)), pen.width, pen.color, pen.erases)
        onDrawing(line)
        while (true) {
            val event = awaitPointerEvent()
            if (event.changes.size > 1) return@awaitEachGesture onFinished(null)
            val change = event.changes.first()
            if (!change.pressed) return@awaitEachGesture onFinished(line)
            line = line.copy(points = line.points + point(change.position))
            onDrawing(line)
            change.consume()
        }
    }
}

private fun Offset.turned(degrees: Float): Offset = MarkPoint(x, y).turned(degrees).run { Offset(x, y) }

private fun MarkFrame.moved(by: Offset) = copy(center = MarkPoint((center.x + by.x).coerceIn(0f, 1f), (center.y + by.y).coerceAtLeast(0f)))

/** Follows a drag of the bottom right corner, given along the sides of the frame; the top left corner stays. */
internal fun MarkFrame.resized(drag: Offset): MarkFrame {
    val factor = (1 + (drag.x * width + drag.y * height) / (width * width + height * height)).coerceIn(SMALLEST_FRAME / width, 1.5f / width)
    val grown = Offset(width, height) * (factor - 1) / 2f
    return copy(width = width * factor, height = height * factor).moved(grown.turned(degrees))
}

@Composable
private fun SelectedFrame(mark: PlacedMark, unit: Float, actions: FrameActions) {
    val current by rememberUpdatedState(mark)
    val change by rememberUpdatedState(actions.onChange)
    val color = MaterialTheme.colorScheme.primary
    val frame = mark.frame
    with(LocalDensity.current) {
        val width = (frame.width * unit).toDp().coerceAtLeast(SmallestOutline.width)
        val height = (frame.height * unit).toDp().coerceAtLeast(SmallestOutline.height)
        Box(
            Modifier
                .offset((frame.center.x * unit).toDp() - (width + HandleSize) / 2, (frame.center.y * unit).toDp() - (height + HandleSize) / 2)
                .size(width + HandleSize, height + HandleSize)
                .rotate(frame.degrees)
                .pointerInput(unit) {
                    detectDragGestures { pointer, amount ->
                        pointer.consume()
                        change(current.placed(current.frame.moved(amount.turned(current.frame.degrees) / unit)))
                    }
                },
        ) {
            Box(Modifier.fillMaxSize().padding(HandleSize / 2).border(2.dp, color))
            actions.onRemove?.let { FrameHandle(AppIcons.BoldClose, "Remove", Modifier.align(Alignment.TopStart).clickable(role = Role.Button, onClick = it)) }
            actions.onEdit?.let { FrameHandle(AppIcons.MoreSideways, "Edit", Modifier.align(Alignment.TopEnd).clickable(role = Role.Button, onClick = it)) }
            FrameHandle(
                AppIcons.Resize, "Resize",
                Modifier.align(Alignment.BottomEnd).pointerInput(unit) {
                    detectDragGestures { pointer, amount ->
                        pointer.consume()
                        change(current.placed(current.frame.resized(amount / unit)))
                    }
                },
            )
        }
    }
}

@Composable
private fun FrameHandle(icon: ImageVector, description: String, modifier: Modifier) = Icon(
    icon, description, Modifier.size(HandleSize).background(Palette.White, CircleShape).then(modifier).padding(5.dp),
    tint = MaterialTheme.colorScheme.primary,
)
