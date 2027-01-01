package com.jaqscanner.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.domain.model.ScanFilter

/**
 * The filters in the order they are offered.
 * The zero-width spaces mark where a word too wide for its tile may break.
 */
internal enum class FilterChoice(val label: String, val icon: ImageVector, val filter: ScanFilter) {
    Original("Original", ToolIcons.FilterOriginal, ScanFilter.Original),
    Lighten("Lighten", ToolIcons.FilterLighten, ScanFilter.Lighten),
    Enhance("Enhance", ToolIcons.FilterEnhance, ScanFilter.Magic),
    MagicPro("Magic Pro", ToolIcons.FilterMagicPro, ScanFilter.MagicPro),
    NoWatermark("No Water\u200Bmark", ToolIcons.FilterNoWatermark, ScanFilter.NoWatermark),
    NoShadow("No Shadow", ToolIcons.FilterNoShadow, ScanFilter.NoShadow),
    NoHandwriting("No Hand\u200Bwriting", ToolIcons.FilterNoHandwriting, ScanFilter.NoHandwriting),
    BlackWhite("B&W", ToolIcons.FilterBlackWhite, ScanFilter.BlackWhite),
    Eco("Eco", ToolIcons.FilterEco, ScanFilter.Eco),
    Grayscale("Grayscale", ToolIcons.FilterGrayscale, ScanFilter.Grayscale),
    Invert("Invert", ToolIcons.FilterInvert, ScanFilter.Invert),
}

internal fun ScanFilter.choice(): FilterChoice = FilterChoice.entries.first { it.filter == this }

@Composable
internal fun FilterIconTile(choice: FilterChoice, chosen: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    Column(
        Modifier.width(56.dp).selectable(chosen, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            Modifier.size(48.dp).background(if (chosen) scheme.primary.copy(alpha = 0.3f).compositeOver(Palette.Night4) else Palette.Night4, shape)
                .then(if (chosen) Modifier.border(1.5.dp, scheme.primary, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Icon(choice.icon, null, tint = Color.Unspecified) }
        Text(
            choice.label, color = if (chosen) scheme.primary else Palette.White,
            style = MaterialTheme.typography.toolLabel, textAlign = TextAlign.Center, maxLines = 2,
        )
    }
}
