package com.jaqscanner.app.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

private val DotSize = 12.dp
private val RingedDotSize = 20.dp

/** [value] runs from 0 to 1. With [ringed], the dot is larger and has a white edge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThinSlider(value: Float, onValueChange: (Float) -> Unit, modifier: Modifier = Modifier, ringed: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val dotSize = if (ringed) RingedDotSize else DotSize
    val state = remember { SliderState(value) }
    state.value = value
    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        // Line and dot are drawn together, so the dot sits exactly on the line.
        thumb = { Spacer(Modifier.size(dotSize)) },
        track = {
            Canvas(Modifier.fillMaxWidth().height(dotSize)) {
                val dot = Offset(size.width * value, center.y)
                val lineWidth = 3.dp.toPx()
                val lineStart = Offset(lineWidth / 2, center.y)
                drawLine(if (ringed) scheme.secondaryContainer else scheme.outline, lineStart, Offset(size.width - lineWidth / 2, center.y), lineWidth, StrokeCap.Round)
                drawLine(scheme.primary, lineStart, dot, lineWidth, StrokeCap.Round)
                val radius = dotSize.toPx() / 2
                if (ringed) drawCircle(Palette.White, radius, dot)
                drawCircle(scheme.primary, if (ringed) radius * 0.72f else radius, dot)
            }
        },
    )
}
