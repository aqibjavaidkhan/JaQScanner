package com.jaqscanner.app.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.AppSheet
import com.jaqscanner.app.core.ui.PageSheet
import com.jaqscanner.app.core.ui.SheetAction
import com.jaqscanner.app.core.ui.SheetButtons
import com.jaqscanner.app.core.ui.SheetSection
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.dashedUnderline

internal class DocumentActions(
    val onRename: () -> Unit,
    val onTags: () -> Unit,
    val onSaveToGallery: () -> Unit,
    val onToWord: () -> Unit,
    val onExtractText: () -> Unit,
    val onCollage: () -> Unit,
    val onCompress: () -> Unit,
    val onManagePages: () -> Unit,
    val onMerge: () -> Unit,
    val onDelete: () -> Unit,
)

@Composable
internal fun DocumentMoreSheet(title: String, coverPath: String?, hasPages: Boolean, actions: DocumentActions, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    AppSheet("More", onDismiss) { closeThen ->
        Row(Modifier.padding(start = Space.l, end = Space.l, top = 19.dp, bottom = 25.dp), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            PageSheet(coverPath, null, Modifier.size(48.dp))
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(
                    Modifier.clickable(role = Role.Button) { closeThen(actions.onRename) }.dashedUnderline(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                    Icon(AppIcons.Edit, "Rename", Modifier.size(Space.l))
                }
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) { TagsButton { closeThen(actions.onTags) } }
            }
        }
        SheetButtons(listOf(SheetAction(AppIcons.Save, "Save to Gallery") { closeThen(actions.onSaveToGallery) }), scheme.primary, hasPages)
        Spacer(Modifier.padding(top = Space.l).fillMaxWidth().height(4.dp).background(scheme.outlineVariant))
        SheetSection("Convert", listOf(SheetAction(AppIcons.ToWord, "To Word") { closeThen(actions.onToWord) }), hasPages)
        SheetSection(
            "Smart Tools",
            listOf(
                SheetAction(AppIcons.TextScan, "Extract Text") { closeThen(actions.onExtractText) },
                SheetAction(AppIcons.Collage, "Collage") { closeThen(actions.onCollage) },
                SheetAction(AppIcons.Compress, "Compress") { closeThen(actions.onCompress) },
            ),
            hasPages,
        )
        SheetSection(
            "Manage",
            listOf(
                SheetAction(AppIcons.ManagePages, "Manage Pages") { closeThen(actions.onManagePages) },
                SheetAction(AppIcons.Merge, "Merge Files") { closeThen(actions.onMerge) },
            ),
            hasPages,
        )
        Box(
            Modifier.padding(vertical = Space.m).fillMaxWidth().height(48.dp).clickable(role = Role.Button) { closeThen(actions.onDelete) },
            contentAlignment = Alignment.Center,
        ) { Text("Delete", color = scheme.error, style = MaterialTheme.typography.titleSmall) }
    }
}
