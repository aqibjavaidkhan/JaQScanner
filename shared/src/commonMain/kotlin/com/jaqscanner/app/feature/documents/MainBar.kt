package com.jaqscanner.app.feature.documents

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.ToolIcons

enum class MainTab(val label: String) { Home("Home"), Files("Files"), Tools("Tools"), Settings("Settings") }

private fun MainTab.icon(): ImageVector = when (this) {
    MainTab.Home -> ToolIcons.Home
    MainTab.Files -> ToolIcons.Files
    MainTab.Tools -> ToolIcons.Tools
    MainTab.Settings -> ToolIcons.Settings
}

@Composable
internal fun MainBar(selected: MainTab, onSelect: (MainTab) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.background(scheme.surfaceContainer).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
        Row(Modifier.fillMaxWidth().height(48.dp)) {
            MainTab.entries.forEach { tab ->
                val on = tab == selected
                Column(
                    Modifier.weight(1f).height(48.dp).selectable(on, role = Role.Tab) { onSelect(tab) }.padding(top = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tab.icon(), null, Modifier.size(24.dp), tint = if (on) scheme.primary else Palette.Grey4)
                    Text(
                        tab.label, Modifier.padding(top = 6.dp),
                        color = if (on) scheme.primary else scheme.onSurfaceVariant,
                        style = with(MaterialTheme.typography) { if (on) labelMedium else bodySmall },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ScanButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(ToolIcons.Camera, "Scan", Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onPrimary) }
}
