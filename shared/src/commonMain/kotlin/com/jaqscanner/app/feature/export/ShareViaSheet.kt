package com.jaqscanner.app.feature.export

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.AppSheet
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.rememberFileSharer
import com.jaqscanner.app.core.ui.rememberShareTargets
import com.jaqscanner.app.domain.model.ExportedFile

private const val APPS_PER_ROW = 4

private val USUAL_APPS = listOf("com.google.android.gm", "com.whatsapp", "com.facebook.orca", "org.telegram.messenger")

/** The apps of [recentApps] come first, then the usual ones, then the others as they were. */
internal fun <T> List<T>.inShareOrder(recentApps: List<String>, packageName: (T) -> String): List<T> {
    val first = (recentApps + USUAL_APPS).distinct()
    return sortedBy { first.indexOf(packageName(it)).takeIf { rank -> rank >= 0 } ?: first.size }
}

/** The apps that take [files], or the share sheet of the system where it does not tell which there are. */
@Composable
internal fun ShareViaSheet(files: List<ExportedFile>, recentApps: List<String>, onSent: (app: String) -> Unit, onDismiss: () -> Unit) {
    val mimeType = files.first().mimeType
    val paths = files.map { it.path }
    val targets = rememberShareTargets(mimeType, files.size > 1)?.inShareOrder(recentApps) { it.packageName } ?: return
    if (targets.isEmpty()) {
        val share = rememberFileSharer()
        LaunchedEffect(files) {
            share(paths, mimeType)
            onDismiss()
        }
        return
    }
    AppSheet(
        "Share via", onDismiss, MaterialTheme.typography.bodyLarge, titleInset = Space.xl, opensFully = true, tallest = 0.74f, headerColor = MaterialTheme.colorScheme.background,
    ) { closeThen ->
        Column(Modifier.padding(vertical = Space.m), verticalArrangement = Arrangement.spacedBy(23.dp)) {
            targets.chunked(APPS_PER_ROW).forEach { row ->
                Row {
                    row.forEach { target ->
                        Column(
                            Modifier.weight(1f).clickable(role = Role.Button) { closeThen { onSent(target.packageName); target.send(paths) } },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Image(target.icon, null, Modifier.size(48.dp))
                            Text(
                                target.name, Modifier.padding(horizontal = Space.xs).padding(top = 10.dp),
                                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    repeat(APPS_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
