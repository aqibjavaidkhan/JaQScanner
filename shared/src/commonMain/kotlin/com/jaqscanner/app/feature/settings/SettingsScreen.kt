package com.jaqscanner.app.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jaqscanner.app.core.common.APP_NAME
import com.jaqscanner.app.core.common.LICENSE_URL
import com.jaqscanner.app.core.common.MviViewModel
import com.jaqscanner.app.core.common.RELEASES_URL
import com.jaqscanner.app.core.common.REPO_URL
import com.jaqscanner.app.core.common.UpdateCheckResult
import com.jaqscanner.app.core.common.checkForAppUpdate
import com.jaqscanner.app.core.common.preferredDownloadUrl
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.AppLogo
import com.jaqscanner.app.core.ui.AppMenu
import com.jaqscanner.app.core.ui.AppSwitch
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.choice
import com.jaqscanner.app.core.ui.rememberAppVersion
import com.jaqscanner.app.core.ui.rememberBackupPicker
import com.jaqscanner.app.core.ui.rememberFileSaver
import com.jaqscanner.app.data.BackupManager
import com.jaqscanner.app.data.BackupResult
import com.jaqscanner.app.domain.model.AppSettings
import com.jaqscanner.app.domain.model.BorderHabit
import com.jaqscanner.app.domain.model.ExportQuality
import com.jaqscanner.app.domain.model.PageSize
import com.jaqscanner.app.domain.model.ScanFilter
import com.jaqscanner.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

sealed interface SettingsEvent {
    data class Loaded(val settings: AppSettings) : SettingsEvent
    data class AutoCropChanged(val on: Boolean) : SettingsEvent
    data class BorderHabitChosen(val habit: BorderHabit) : SettingsEvent
    data class FilterChosen(val filter: ScanFilter) : SettingsEvent
    data class PageSizeChosen(val size: PageSize) : SettingsEvent
    data class QualityChosen(val quality: ExportQuality) : SettingsEvent
}

internal fun reduceSettings(state: AppSettings, event: SettingsEvent): AppSettings = when (event) {
    is SettingsEvent.Loaded -> event.settings
    is SettingsEvent.AutoCropChanged -> state.copy(autoCrop = event.on)
    is SettingsEvent.BorderHabitChosen -> state.copy(borderHabit = event.habit)
    is SettingsEvent.FilterChosen -> state.copy(defaultFilter = event.filter)
    is SettingsEvent.PageSizeChosen -> state.copy(pageSize = event.size)
    is SettingsEvent.QualityChosen -> state.copy(quality = event.quality)
}

class SettingsViewModel(private val repository: SettingsRepository) :
    MviViewModel<AppSettings, SettingsEvent, Nothing>(repository.settings.value, ::reduceSettings) {
    init {
        repository.settings.onEach { send(SettingsEvent.Loaded(it)) }.launchIn(viewModelScope)
    }

    override fun handle(event: SettingsEvent) {
        if (event !is SettingsEvent.Loaded) repository.update { reduceSettings(it, event) }
    }
}

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val send = viewModel::send
    val version = rememberAppVersion()
    val scope = rememberCoroutineScope()
    val browser = LocalUriHandler.current
    val backupManager = koinInject<BackupManager>()
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var backupBusy by remember { mutableStateOf(false) }
    var backupBusyLabel by remember { mutableStateOf("") }
    var pendingBackup by remember { mutableStateOf<BackupResult?>(null) }
    var noticeDialog by remember { mutableStateOf<Pair<String, String>?>(null) }

    val saveBackupFile = rememberFileSaver { saved ->
        val created = pendingBackup
        pendingBackup = null
        if (saved == true && created != null) {
            noticeDialog = "Backup saved" to "Saved ${created.documents} documents, ${created.pages} pages, and ${created.folders} folders to ${created.fileName}."
        } else if (saved == false) {
            noticeDialog = "Backup failed" to "Couldn't save the backup file to the selected location."
        }
    }

    val pickBackupToRestore = rememberBackupPicker { localPath ->
        if (localPath == null) return@rememberBackupPicker
        backupBusy = true
        backupBusyLabel = "Restoring backup..."
        scope.launch {
            try {
                val restored = backupManager.restoreBackup(localPath)
                noticeDialog = "Backup restored" to "Restored ${restored.documents} documents, ${restored.pages} pages, and ${restored.folders} folders."
            } catch (e: Throwable) {
                noticeDialog = "Restore failed" to (e.message ?: "Couldn't restore this backup file.")
            } finally {
                backupBusy = false
            }
        }
    }

    Scaffold(modifier) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.l, vertical = Space.m),
            verticalArrangement = Arrangement.spacedBy(Space.m),
        ) {
            BrandHeroCard(version)

            SettingsCard("New scans") {
                SettingRow(
                    AppIcons.Crop, "Find page edges",
                    Modifier.toggleable(state.autoCrop, role = Role.Switch) { send(SettingsEvent.AutoCropChanged(it)) },
                ) { AppSwitch(state.autoCrop) }
                Picker(AppIcons.AutoCrop, "Adjust borders", BorderHabit.entries, state.borderHabit, { it.label }) { send(SettingsEvent.BorderHabitChosen(it)) }
                Picker(AppIcons.Filter, "Filter", ScanFilter.entries, state.defaultFilter, { it.choice().label }) { send(SettingsEvent.FilterChosen(it)) }
            }

            SettingsCard("Export") {
                Picker(AppIcons.Page, "Page size", PageSize.entries, state.pageSize, { it.name }) { send(SettingsEvent.PageSizeChosen(it)) }
                Picker(AppIcons.Images, "Quality", ExportQuality.entries, state.quality, { it.name }) { send(SettingsEvent.QualityChosen(it)) }
            }

            SettingsCard("Backup & Restore") {
                SettingRow(
                    AppIcons.Folder,
                    if (backupBusy) backupBusyLabel else "Back up to Local / Drive",
                    Modifier.clickable(enabled = !backupBusy, role = Role.Button) {
                        backupBusy = true
                        backupBusyLabel = "Preparing backup..."
                        scope.launch {
                            try {
                                val created = backupManager.createBackup()
                                pendingBackup = created
                                saveBackupFile(listOf(created.zipPath), "application/zip")
                            } catch (e: Throwable) {
                                noticeDialog = "Backup failed" to (e.message ?: "Couldn't create backup archive.")
                            } finally {
                                backupBusy = false
                            }
                        }
                    },
                ) {
                    if (backupBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Palette.Brand)
                    } else {
                        Value(".zip")
                        Icon(AppIcons.ChevronRight, null, Modifier.padding(start = Space.xs).size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SettingRow(
                    AppIcons.Save,
                    "Restore from backup",
                    Modifier.clickable(enabled = !backupBusy, role = Role.Button) { pickBackupToRestore() },
                ) {
                    Value("Local / Drive")
                    Icon(AppIcons.ChevronRight, null, Modifier.padding(start = Space.xs).size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "Save or restore your scans, folders, tags, and settings via local storage, Google Drive, or Files.",
                    Modifier.padding(horizontal = Space.l, vertical = Space.s),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            SettingsCard("Updates") {
                SettingRow(
                    AppIcons.Save,
                    if (checkingUpdate) "Checking for updates..." else "Check for updates",
                    Modifier.clickable(enabled = !checkingUpdate, role = Role.Button) {
                        checkingUpdate = true
                        scope.launch {
                            updateResult = checkForAppUpdate(version)
                            checkingUpdate = false
                        }
                    },
                ) {
                    if (checkingUpdate) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Palette.Brand,
                        )
                    } else {
                        Value("v$version")
                        Icon(AppIcons.ChevronRight, null, Modifier.padding(start = Space.xs).size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                LinkRow(AppIcons.Globe, "All releases", "GitHub", RELEASES_URL)
            }

            SettingsCard("About") {
                SettingRow(AppIcons.Info, "Version", Modifier) { Value(version) }
                LinkRow(AppIcons.Code, "Source code", "GitHub", REPO_URL)
                LinkRow(AppIcons.Shield, "License", "GPL-3.0", LICENSE_URL)
                Text(
                    "Scans stay 100% on this device — no account, no ads, no tracking. Internet is used only when you check for app updates.",
                    Modifier.padding(horizontal = Space.l, vertical = Space.s),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(Space.s))
        }
    }

    noticeDialog?.let { (title, message) ->
        AlertDialog(
            onDismissRequest = { noticeDialog = null },
            icon = { Icon(AppIcons.Info, null, tint = Palette.Brand) },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                Button(
                    onClick = { noticeDialog = null },
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.Brand, contentColor = Color.White),
                ) { Text("OK") }
            },
        )
    }

    updateResult?.let { result ->
        UpdateResultDialog(
            result = result,
            currentVersion = version,
            onDownload = { url ->
                updateResult = null
                browser.openUri(url)
            },
            onDismiss = { updateResult = null },
        )
    }
}

@Composable
private fun BrandHeroCard(version: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, Palette.BrandSoft.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF071F18), Color(0xFF0D3327)),
                    ),
                )
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Image(
                AppLogo,
                null,
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp)),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        APP_NAME,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Surface(
                        shape = CircleShape,
                        color = Palette.BrandSoft.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, Palette.BrandSoft.copy(alpha = 0.45f)),
                    ) {
                        Text(
                            "v$version",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            color = Color(0xFF6EE7B7),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
                Text(
                    "Scan  •  Enhance  •  Share  •  No Ads",
                    color = Color(0xFFB7DDD0),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun UpdateResultDialog(
    result: UpdateCheckResult,
    currentVersion: String,
    onDownload: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    when (result) {
        is UpdateCheckResult.UpdateAvailable -> {
            val release = result.release
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(AppIcons.Save, null, tint = Palette.Brand) },
                title = { Text("Update available") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        Text(
                            "v$currentVersion  →  v${release.version}",
                            color = Palette.Brand,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        if (release.notes.isNotBlank()) {
                            Text(
                                release.notes.take(400),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            Text(
                                "A new version of $APP_NAME is ready to download.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onDownload(release.preferredDownloadUrl()) },
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Brand, contentColor = Color.White),
                    ) { Text("Download") }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Later") }
                },
            )
        }
        is UpdateCheckResult.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(AppIcons.Check, null, tint = Palette.Brand) },
                title = { Text("You're up to date") },
                text = { Text("$APP_NAME v${result.currentVersion} is the latest version available.") },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Brand, contentColor = Color.White),
                    ) { Text("OK") }
                },
            )
        }
        is UpdateCheckResult.Failed -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(AppIcons.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                title = { Text("Couldn't check updates") },
                text = { Text(result.message) },
                confirmButton = {
                    Button(
                        onClick = { onDownload(RELEASES_URL) },
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.Brand, contentColor = Color.White),
                    ) { Text("Open GitHub") }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Close") }
                },
            )
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(vertical = Space.s)) {
            Text(
                title,
                Modifier.padding(horizontal = Space.l, vertical = Space.s),
                color = Palette.Brand,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            content()
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, modifier: Modifier, trailing: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(50.dp).padding(start = 20.dp, end = Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface)
        Text(title, Modifier.weight(1f).padding(start = 20.dp), style = MaterialTheme.typography.bodyLarge)
        trailing()
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, place: String, address: String) {
    val browser = LocalUriHandler.current
    SettingRow(icon, title, Modifier.clickable(role = Role.Button) { browser.openUri(address) }) {
        Value(place)
        Icon(AppIcons.ChevronRight, null, Modifier.padding(start = Space.xs).size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Value(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun <T> Picker(icon: ImageVector, title: String, options: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        SettingRow(icon, title, Modifier.clickable { open = true }) {
            Value(name(selected))
        }
        Box(Modifier.align(Alignment.BottomEnd)) {
            AppMenu(open, { open = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(name(option)) },
                        onClick = { open = false; onSelect(option) },
                        trailingIcon = { if (option == selected) Icon(AppIcons.Check, "Selected") },
                    )
                }
            }
        }
    }
}
