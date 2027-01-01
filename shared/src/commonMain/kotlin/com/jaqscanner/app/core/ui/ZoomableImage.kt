package com.jaqscanner.app.core.ui

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_MILLIS = 200

@Stable
class ZoomState {
    var scale by mutableStateOf(1f)
        private set
    var pan by mutableStateOf(Offset.Zero)
        private set
    val zoomed: Boolean get() = scale > 1f

    internal fun change(factor: Float, move: Offset, around: Offset, size: IntSize) {
        val next = (scale * factor).coerceIn(1f, MAX_ZOOM)
        pan = panFor(next, move, around, size)
        scale = next
    }

    internal suspend fun toggle(doubleTapScale: Float, around: Offset, size: IntSize) {
        val fromScale = scale
        val fromPan = pan
        val toScale = if (zoomed) 1f else doubleTapScale
        val toPan = panFor(toScale, Offset.Zero, around, size)
        animate(0f, 1f, animationSpec = tween(DOUBLE_TAP_MILLIS)) { done, _ ->
            scale = fromScale + (toScale - fromScale) * done
            pan = lerp(fromPan, toPan, done)
        }
    }

    private fun panFor(next: Float, move: Offset, around: Offset, size: IntSize): Offset {
        val center = Offset(size.width / 2f, size.height / 2f)
        // Keeps the point between the fingers where it is while the scale changes.
        val moved = (pan - (around - center)) * (next / scale) + (around - center) + move
        val limitX = size.width * (next - 1) / 2
        val limitY = size.height * (next - 1) / 2
        return Offset(moved.x.coerceIn(-limitX, limitX), moved.y.coerceIn(-limitY, limitY))
    }
}

/** Pinch or double-tap to zoom. One-finger drags reach the pager until the content is zoomed in. */
@Composable
fun Modifier.zoomGestures(state: ZoomState, doubleTapScale: Float = 2.5f, onTap: () -> Unit = {}): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val scope = rememberCoroutineScope()
    return this
        .pointerInput(state) {
            detectTapGestures(
                onTap = { currentOnTap() },
                onDoubleTap = { scope.launch { state.toggle(doubleTapScale, it, size) } },
            )
        }
        .pinchZoom(state)
}

fun Modifier.pinchZoom(state: ZoomState, oneFingerPans: Boolean = true): Modifier = pointerInput(state, oneFingerPans) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            if (fingers > 1 || (fingers == 1 && oneFingerPans && state.zoomed)) {
                state.change(event.calculateZoom(), event.calculatePan(), event.calculateCentroid(), size)
                event.changes.forEach { if (it.positionChanged()) it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

fun Modifier.zoomed(state: ZoomState): Modifier = graphicsLayer {
    scaleX = state.scale
    scaleY = state.scale
    translationX = state.pan.x
    translationY = state.pan.y
}

@Composable
fun ZoomableImage(path: String, description: String, modifier: Modifier = Modifier, onTap: () -> Unit = {}) {
    val zoom = remember(path) { ZoomState() }
    AsyncImage(
        model = path,
        contentDescription = description,
        contentScale = ContentScale.Fit,
        modifier = modifier.clipToBounds().zoomGestures(zoom, onTap = onTap).zoomed(zoom),
    )
}
