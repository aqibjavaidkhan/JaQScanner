package com.jaqscanner.app.feature.importing

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * A finger that starts sideways selects every item from the first one to the one it reaches, or clears them when the
 * first one was selected. Holding it near the top or bottom scrolls on. Upright drags still scroll the grid.
 */
@Composable
internal fun Modifier.sweepSelection(
    grid: LazyGridState,
    columns: Int,
    isSelected: (Int) -> Boolean,
    onSweep: (items: IntProgression, selected: Boolean) -> Unit,
): Modifier {
    val currentIsSelected by rememberUpdatedState(isSelected)
    val currentOnSweep by rememberUpdatedState(onSweep)
    var finger by remember { mutableStateOf<Offset?>(null) }
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    val scrollStep = with(LocalDensity.current) { 5.dp.toPx() }

    LaunchedEffect(finger != null) {
        val first = grid.itemAt(finger ?: return@LaunchedEffect, columns) ?: return@LaunchedEffect
        val selecting = !currentIsSelected(first)
        var reached = -1
        while (true) {
            val position = finger ?: break
            val height = grid.layoutInfo.viewportSize.height - grid.layoutInfo.afterContentPadding
            if (position.y < edge) grid.scrollBy(-scrollStep) else if (position.y > height - edge) grid.scrollBy(scrollStep)
            val item = grid.itemAt(position, columns)
            if (item != null && item != reached) {
                reached = item
                currentOnSweep(if (item < first) first downTo item else first..item, selecting)
            }
            withFrameNanos {}
        }
    }

    return pointerInput(grid) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
            finger = down.position
            try {
                while (true) {
                    // The first pass comes before the grid, which would otherwise take the drag over once it turns upright.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    finger = event.changes.firstOrNull { it.id == drag.id && it.pressed }?.position ?: break
                }
            } finally {
                finger = null
            }
        }
    }
}

private fun LazyGridState.itemAt(position: Offset, columns: Int): Int? {
    val column = (position.x * columns / layoutInfo.viewportSize.width).toInt().coerceIn(0, columns - 1)
    val y = position.y + layoutInfo.viewportStartOffset
    return layoutInfo.visibleItemsInfo
        .firstOrNull { it.column == column && y >= it.offset.y && y < it.offset.y + it.size.height + layoutInfo.mainAxisItemSpacing }
        ?.index
}
