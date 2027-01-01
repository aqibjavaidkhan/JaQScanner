package com.jaqscanner.app.feature.enhance

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.AppIconButton
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.BackAction
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.ThinSlider
import com.jaqscanner.app.core.ui.ToolButton
import kotlin.math.roundToInt

private enum class ToneControl(
    val label: String,
    val icon: ImageVector,
    val level: (Look) -> Int,
    val change: (Int) -> EnhanceEvent,
) {
    Contrast("Contrast", AppIcons.Contrast, Look::contrast, EnhanceEvent::ContrastChanged),
    Brightness("Brightness", AppIcons.Brightness, Look::brightness, EnhanceEvent::BrightnessChanged),
    Details("Details", AppIcons.Details, Look::details, EnhanceEvent::DetailsChanged),
}

// Levels run from -100 to 100 inside the app; the slider shows them as 0 to 100 with 50 as neutral.
private fun levelToPercent(level: Int) = (level + 100) / 2

private fun percentToLevel(percent: Int) = percent * 2 - 100

/** Changes show at once; discarding brings back the tone the panel was opened with. */
@Composable
internal fun TonePanel(
    look: Look,
    send: (EnhanceEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialLook = remember { look }
    var selected by remember { mutableStateOf(ToneControl.Contrast) }
    val percent = levelToPercent(selected.level(look))
    val scheme = MaterialTheme.colorScheme
    val discard = {
        ToneControl.entries.forEach { send(it.change(it.level(initialLook))) }
        onClose()
    }

    BackAction(onBack = discard)
    Column(modifier.fillMaxWidth().background(Palette.Black).navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(65.dp).padding(start = 50.dp, end = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            ThinSlider(
                percent / 100f,
                { send(selected.change(percentToLevel((it * 100).roundToInt()))) },
                Modifier.weight(1f).padding(end = 10.dp).semantics { contentDescription = selected.label },
            )
            Text(percent.toString(), Modifier.width(40.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Row(Modifier.fillMaxWidth().height(69.dp).padding(top = 2.dp)) {
            AppIconButton(AppIcons.Close, "Discard", discard, Modifier.size(60.dp, 56.dp))
            Row(Modifier.weight(1f).padding(start = Space.m, end = Space.s)) {
                val slot = Modifier.weight(1f)
                ToneControl.entries.forEach { control ->
                    ToolButton(
                        control.icon, control.label, { selected = control }, slot,
                        tint = if (control == selected) scheme.primary else scheme.onSurface,
                    )
                }
            }
            AppIconButton(AppIcons.Check, "Accept", onClose, Modifier.size(64.dp, 56.dp))
        }
    }
}

/** All levels at once. They are kept or discarded together with the filter, on the bar below. */
@Composable
internal fun ToneCard(look: Look, send: (EnhanceEvent) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraLarge
    BackAction(onBack = onClose)
    Column(
        modifier.fillMaxWidth().background(scheme.surfaceContainer, shape).border(1.dp, scheme.outlineVariant, shape)
            // The slider keeps room for half its dot, so its line starts level with the texts.
            .padding(horizontal = 6.dp, vertical = Space.l),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ToneControl.entries.forEach { control ->
            val percent = levelToPercent(control.level(look))
            Column {
                Row(Modifier.padding(horizontal = 10.dp)) {
                    Text(control.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(percent.toString(), style = MaterialTheme.typography.bodySmall)
                }
                ThinSlider(
                    percent / 100f, { send(control.change(percentToLevel((it * 100).roundToInt()))) },
                    Modifier.fillMaxWidth().height(32.dp).semantics { contentDescription = control.label }, ringed = true,
                )
            }
        }
    }
}
