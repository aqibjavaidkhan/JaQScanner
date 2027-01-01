package com.jaqscanner.app.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun ColorChoice(colors: List<Int>, selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, dot: Dp = 24.dp, gap: Dp = 16.dp) {
    val primary = MaterialTheme.colorScheme.primary
    val edge = MaterialTheme.colorScheme.outline
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(gap)) {
        colors.forEach { color ->
            Canvas(
                Modifier.size(dot).selectable(color == selected, role = Role.RadioButton) { onSelect(color) }
                    .semantics { contentDescription = "Colour ${colors.indexOf(color) + 1}" },
            ) {
                val radius = size.minDimension / 2
                val line = 1.5.dp.toPx()
                if (color == selected) {
                    drawCircle(primary, radius - line / 2, style = Stroke(line))
                    drawCircle(Color(color), radius - line * 2.5f)
                } else {
                    drawCircle(Color(color), radius - line)
                    drawCircle(edge, radius - line / 2, style = Stroke(line / 2))
                }
            }
        }
    }
}

/** A thick bar whose filled part ends in a white knob. [value] runs from 0 to 1. */
@Composable
fun BarSlider(value: Float, onValueChange: (Float) -> Unit, label: String, modifier: Modifier = Modifier, fill: Brush = SolidColor(MaterialTheme.colorScheme.outline)) {
    val change by rememberUpdatedState(onValueChange)
    val track = MaterialTheme.colorScheme.outlineVariant
    Canvas(
        modifier.fillMaxWidth().height(24.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { change(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                fun report(x: Float) = change(((x - size.height / 2f) / (size.width - size.height)).coerceIn(0f, 1f))
                awaitEachGesture {
                    val down = awaitFirstDown()
                    report(down.position.x)
                    horizontalDrag(down.id) { report(it.position.x); it.consume() }
                }
            },
    ) {
        val round = CornerRadius(size.height / 2)
        val knob = Offset(size.height / 2 + (size.width - size.height) * value, center.y)
        drawRoundRect(track, cornerRadius = round)
        drawRoundRect(fill, size = Size(knob.x + size.height / 2, size.height), cornerRadius = round)
        drawCircle(Palette.White, size.height / 2 - 1.dp.toPx(), knob)
    }
}
