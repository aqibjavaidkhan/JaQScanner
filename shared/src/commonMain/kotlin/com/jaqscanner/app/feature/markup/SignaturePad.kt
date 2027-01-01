package com.jaqscanner.app.feature.markup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.AppButton
import com.jaqscanner.app.core.ui.AppIconButton
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.BackAction
import com.jaqscanner.app.core.ui.ButtonSize
import com.jaqscanner.app.core.ui.ColorChoice
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.ThinSlider
import com.jaqscanner.app.core.ui.drawSignature
import com.jaqscanner.app.domain.model.InkLine
import com.jaqscanner.app.domain.model.MarkPoint
import com.jaqscanner.app.domain.model.Signature

private val PenColors = listOf(Palette.Black, Palette.BrandSoft, Palette.InkOrange, Palette.Remove).map { it.toArgb() }
private const val THICKEST_PEN = 0.025f

/** Lies on its side, as a signature is wide and a phone is not. */
@Composable
internal fun SignaturePad(onDone: (Signature) -> Unit, onCancel: () -> Unit) {
    var lines by remember { mutableStateOf(emptyList<InkLine>()) }
    var undone by remember { mutableStateOf(emptyList<InkLine>()) }
    var color by remember { mutableIntStateOf(PenColors.first()) }
    var thickness by remember { mutableFloatStateOf(0.24f) }
    var choosingPen by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    BackAction(onBack = onCancel)
    Surface(Modifier.fillMaxSize(), color = scheme.background) {
        Column(Modifier.safeDrawingPadding().sideways().padding(horizontal = Space.l)) {
            Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                TextButton(onCancel, Modifier.align(Alignment.CenterStart)) {
                    Text("Cancel", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
                Text("Create a Signature", style = MaterialTheme.typography.titleMedium)
                AppButton("Done", { lines.trimmed()?.let(onDone) }, Modifier.align(Alignment.CenterEnd), enabled = lines.isNotEmpty(), size = ButtonSize.Bar)
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                SigningArea(lines, color, thickness * THICKEST_PEN) { lines += it; undone = emptyList(); choosingPen = false }
                if (choosingPen) PenChoice(color, { color = it }, thickness, { thickness = it }, Modifier.align(Alignment.BottomStart))
            }
            Row(Modifier.fillMaxWidth().height(57.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(AppIcons.Brush, "Pen", { choosingPen = !choosingPen })
                Text(
                    "Please sign your name clearly", Modifier.weight(1f).padding(horizontal = Space.m),
                    color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
                AppIconButton(AppIcons.Undo, "Undo", { undone += lines.last(); lines = lines.dropLast(1) }, enabled = lines.isNotEmpty())
                AppIconButton(AppIcons.Redo, "Redo", { lines += undone.last(); undone = undone.dropLast(1) }, enabled = undone.isNotEmpty())
                AppIconButton(AppIcons.Trash, "Clear", { lines = emptyList(); undone = emptyList() }, enabled = lines.isNotEmpty())
            }
        }
    }
}

@Composable
private fun SigningArea(lines: List<InkLine>, color: Int, width: Float, onLine: (InkLine) -> Unit) {
    var line by remember { mutableStateOf<InkLine?>(null) }
    val addLine by rememberUpdatedState(onLine)
    Box(Modifier.fillMaxSize().background(Palette.White), contentAlignment = Alignment.Center) {
        if (lines.isEmpty() && line == null) Text("Sign here", color = Palette.Grey3, style = MaterialTheme.typography.headlineMedium)
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(color, width) {
                    detectTapGestures { addLine(InkLine(listOf(MarkPoint(it.x / size.width, it.y / size.width)), width, color)) }
                }
                .pointerInput(color, width) {
                    detectDragGestures(
                        onDragStart = { line = InkLine(listOf(MarkPoint(it.x / size.width, it.y / size.width)), width, color) },
                        onDragEnd = { line?.let(addLine); line = null },
                        onDragCancel = { line = null },
                    ) { change, _ ->
                        change.consume()
                        line = line?.let { it.copy(points = it.points + MarkPoint(change.position.x / size.width, change.position.y / size.width)) }
                    }
                },
        ) { drawSignature(Signature(lines + listOfNotNull(line), 1f), size.width) }
    }
}

@Composable
private fun PenChoice(color: Int, onColor: (Int) -> Unit, thickness: Float, onThickness: (Float) -> Unit, modifier: Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.width(192.dp).padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            ThinSlider(thickness, { onThickness(it.coerceAtLeast(0.05f)) }, Modifier.fillMaxWidth())
            ColorChoice(PenColors, color, onColor)
        }
    }
}

/** Cuts the empty space around the lines; null when nothing was drawn. */
internal fun List<InkLine>.trimmed(): Signature? {
    if (isEmpty()) return null
    val margin = maxOf { it.width } / 2
    val points = flatMap { it.points }
    val left = points.minOf { it.x } - margin
    val top = points.minOf { it.y } - margin
    val width = points.maxOf { it.x } + margin - left
    val height = points.maxOf { it.y } + margin - top
    return Signature(
        map { line -> line.copy(points = line.points.map { MarkPoint((it.x - left) / width, (it.y - top) / width) }, width = line.width / width) },
        aspectRatio = width / height,
    )
}

/** Turns the content a quarter to the right and lets it use the height as its width. */
private fun Modifier.sideways() = layout { measurable, constraints ->
    val content = measurable.measure(Constraints.fixed(constraints.maxHeight, constraints.maxWidth))
    layout(content.height, content.width) {
        content.placeWithLayer((content.height - content.width) / 2, (content.width - content.height) / 2) { rotationZ = 90f }
    }
}
