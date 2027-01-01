package com.jaqscanner.app.feature.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaqscanner.app.core.ui.AppButton
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.AppTopBar
import com.jaqscanner.app.core.ui.BusyOverlay
import com.jaqscanner.app.core.ui.PageSheet
import com.jaqscanner.app.core.ui.SegmentedChoice
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.rememberFileDelivery
import com.jaqscanner.app.domain.model.Destination
import com.jaqscanner.app.domain.model.ExportFormat
import com.jaqscanner.app.domain.model.ExportQuality
import com.jaqscanner.app.domain.model.ExportedFile
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.PageSize

@Composable
fun ExportScreen(viewModel: ExportViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val snackbar = remember { SnackbarHostState() }
    var sharing by remember { mutableStateOf(emptyList<ExportedFile>()) }
    val deliver = rememberFileDelivery(snackbar, onShare = { sharing = it })

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ExportEffect.Deliver -> deliver(effect.files, effect.destination)
                is ExportEffect.SavedAsNew -> Unit
                is ExportEffect.Message -> snackbar.showSnackbar(effect.text)
            }
        }
    }

    Scaffold(
        topBar = { AppTopBar("Share", onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Space.l, vertical = Space.m),
                    horizontalArrangement = Arrangement.spacedBy(Space.m),
                ) {
                    val ready = state.document != null && !state.working
                    AppButton("Save", { send(ExportEvent.Export(Destination.Save)) }, Modifier.weight(1f), AppIcons.Save, outlined = true, enabled = ready)
                    AppButton("Share", { send(ExportEvent.Export(Destination.Share)) }, Modifier.weight(1f), AppIcons.Share, accent = true, enabled = ready)
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.xl),
        ) {
            state.document?.let { doc ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.l), verticalAlignment = Alignment.CenterVertically) {
                    PageSheet(doc.coverPath, null, Modifier.width(72.dp).height(94.dp))
                    Column {
                        Text(doc.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (doc.pageCount == 1) "1 page" else "${doc.pageCount} pages",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            Choice("Format") {
                SegmentedChoice(
                    listOf(ExportFormat.Pdf to "PDF", ExportFormat.Jpeg to "Images", ExportFormat.LongImage to "Long image"), state.format,
                    { send(ExportEvent.FormatChosen(it)) },
                )
            }
            if (state.format == ExportFormat.Pdf) {
                Choice("Page size", if (state.pageSize == PageSize.Auto) "Each page keeps the shape of its scan." else null) {
                    SegmentedChoice(PageSize.entries.map { it to it.name }, state.pageSize, { send(ExportEvent.PageSizeChosen(it)) })
                }
            }
            if (state.format != ExportFormat.LongImage) Choice("Quality", state.quality.note()) {
                SegmentedChoice(ExportQuality.entries.map { it to it.name }, state.quality, { send(ExportEvent.QualityChosen(it)) })
            }
        }
    }
    if (state.working) BusyOverlay(state.progressText())
    if (sharing.isNotEmpty()) ShareViaSheet(sharing, state.recentApps, { send(ExportEvent.SharedTo(it)) }) { sharing = emptyList() }
}

internal fun ExportQuality.note() = when (this) {
    ExportQuality.High -> "Full resolution, best for printing."
    ExportQuality.Medium -> "Sharp on screen, smaller file."
    ExportQuality.Small -> "Smallest file, good for sending."
}

@Composable
private fun Choice(title: String, note: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        content()
        if (note != null) Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
