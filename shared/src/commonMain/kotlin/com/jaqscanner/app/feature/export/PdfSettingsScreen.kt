package com.jaqscanner.app.feature.export

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaqscanner.app.core.ui.AppTopBar
import com.jaqscanner.app.core.ui.ChoiceSheet
import com.jaqscanner.app.core.ui.SheetDivider
import com.jaqscanner.app.domain.model.ExportQuality
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.PageSize
import com.jaqscanner.app.feature.settings.SettingsEvent
import com.jaqscanner.app.feature.settings.SettingsViewModel
import kotlin.math.roundToInt

private enum class PdfSetting { Size, Quality }

@Composable
fun PdfSettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf<PdfSetting?>(null) }
    Scaffold(topBar = { AppTopBar("PDF Settings", onBack) }) { padding ->
        Column(Modifier.padding(padding).background(MaterialTheme.colorScheme.surfaceContainer)) {
            SettingRow("PDF Page Size", state.pageSize.description()) { choosing = PdfSetting.Size }
            SheetDivider(20.dp)
            SettingRow("Quality", state.quality.description()) { choosing = PdfSetting.Quality }
        }
    }
    when (choosing) {
        PdfSetting.Size -> ChoiceSheet(
            "PDF Page Size", PageSize.entries, state.pageSize, { it.description() }, { viewModel.send(SettingsEvent.PageSizeChosen(it)) }, { choosing = null },
        )
        PdfSetting.Quality -> ChoiceSheet(
            "Quality", ExportQuality.entries, state.quality, { it.description() }, { viewModel.send(SettingsEvent.QualityChosen(it)) }, { choosing = null },
        )
        null -> Unit
    }
}

private fun ExportQuality.description() = "$name: ${note()}"

private fun PageSize.description() = if (this == PageSize.Auto) "Auto: the shape of each scan" else "$name ${widthPt.inCentimetres()}cm × ${heightPt.inCentimetres()}cm"

private fun Float.inCentimetres() = (this / 72 * 25.4f).roundToInt() / 10f

@Composable
private fun SettingRow(title: String, value: String, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().height(73.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp),
    verticalArrangement = Arrangement.Center,
) {
    Text(title, style = MaterialTheme.typography.bodyLarge)
    Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}
