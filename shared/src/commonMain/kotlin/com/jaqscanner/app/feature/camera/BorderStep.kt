package com.jaqscanner.app.feature.camera

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.AppButton
import com.jaqscanner.app.core.ui.AppRadio
import com.jaqscanner.app.core.ui.ButtonSize
import com.jaqscanner.app.core.ui.CropToolText
import com.jaqscanner.app.core.ui.DialogCard
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.stepHint
import com.jaqscanner.app.domain.model.BorderHabit

/** Takes the place of the shutter while the outline on the photo is corrected. */
@Composable
internal fun BorderPanel(autoCrop: Boolean, onAutoCrop: (Boolean) -> Unit, onRetake: () -> Unit, onContinue: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = Space.l)) {
        CropToolText(
            "Drag the handles to adjust the borders. You can also do this later using the {crop} tool.",
            Modifier.padding(top = Space.s), MaterialTheme.typography.stepHint,
        )
        Row(Modifier.fillMaxWidth().padding(top = 26.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.toggleable(autoCrop, role = Role.Checkbox, onValueChange = onAutoCrop).height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                AppRadio(autoCrop)
                Text("Auto Crop", Modifier.padding(start = Space.xs), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onRetake) { Text("Retake", style = MaterialTheme.typography.bodyMedium) }
            AppButton("Continue", onContinue, Modifier.padding(start = Space.s).width(111.dp), size = ButtonSize.Step)
        }
    }
}

/** Asked once, after the first outline was accepted. */
@Composable
internal fun BorderHabitDialog(onChosen: (BorderHabit) -> Unit, onDismiss: () -> Unit) {
    var habit by remember { mutableStateOf(BorderHabit.Later) }
    DialogCard("Adjust Borders", onDismiss) {
        Spacer(Modifier.height(Space.m))
        HabitRow("Adjust after each scan", habit == BorderHabit.EachScan) { habit = BorderHabit.EachScan }
        HabitRow("Adjust later using the {crop} tool", habit == BorderHabit.Later) { habit = BorderHabit.Later }
        Text(
            "You can always change this in the settings.", Modifier.padding(top = Space.m, bottom = Space.l),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
        )
        AppButton("OK", { onChosen(habit) }, Modifier.fillMaxWidth(), size = ButtonSize.Large)
    }
}

@Composable
private fun HabitRow(text: String, on: Boolean, onSelect: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp).selectable(on, role = Role.RadioButton, onClick = onSelect), verticalAlignment = Alignment.CenterVertically) {
        AppRadio(on)
        val place = Modifier.padding(start = Space.m)
        if ("{crop}" in text) CropToolText(text, place) else Text(text, place, style = MaterialTheme.typography.bodyMedium)
    }
}
