package com.jaqscanner.app.feature.documents

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.common.count
import com.jaqscanner.app.core.common.formatDateTime
import com.jaqscanner.app.core.common.formatShortDateTime
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.PageSheet
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.SelectionBox
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.ToolIcons
import com.jaqscanner.app.domain.model.Document
import com.jaqscanner.app.domain.model.Folder

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DocumentRow(doc: Document, selected: Boolean, onClick: () -> Unit, onSelect: () -> Unit, enabled: Boolean = true) {
    DocumentLine(
        doc,
        Modifier.background(if (selected) Palette.RowMark else Color.Transparent).alpha(if (enabled) 1f else 0.5f).semantics { this.selected = selected }
            .combinedClickable(enabled, onLongClickLabel = "Select", onLongClick = onSelect, onClick = onClick),
    ) {
        Box(
            Modifier.width(48.dp).fillMaxHeight().toggleable(selected, enabled, Role.Checkbox) { onSelect() }
                .semantics { contentDescription = "Select ${doc.title}" },
            contentAlignment = Alignment.Center,
        ) { SelectionBox(selected, Modifier.padding(end = Space.xs)) }
    }
}

@Composable
internal fun DocumentLine(
    doc: Document,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleSmall,
    end: @Composable () -> Unit,
) {
    Row(modifier.fillMaxWidth().height(80.dp).padding(start = Space.l)) {
        PageSheet(doc.coverPath, null, Modifier.padding(top = Space.s).size(64.dp))
        Column(Modifier.weight(1f).padding(start = Space.m, top = Space.s, end = Space.m)) {
            Text(doc.title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            DocumentDetails(doc, Modifier.padding(top = Space.xs))
        }
        end()
    }
}

@Composable
private fun DocumentDetails(doc: Document, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(formatDateTime(doc.updatedAt), color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        Box(Modifier.padding(horizontal = 6.dp).size(1.dp, 8.dp).background(MaterialTheme.colorScheme.secondaryContainer))
        Icon(AppIcons.Pages, null, Modifier.size(12.dp), tint = muted)
        Text(
            doc.pageCount.toString(),
            Modifier.padding(start = 2.dp).semantics { contentDescription = count(doc.pageCount, "page") },
            color = muted, style = MaterialTheme.typography.bodySmall,
        )
        if (doc.tags.isNotEmpty()) {
            Text(
                doc.tags.joinToString("  ") { "#$it" }, Modifier.padding(start = Space.s),
                color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DocumentCard(doc: Document, selected: Boolean, onClick: () -> Unit, onSelect: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    CardFrame(
        Modifier.semantics { this.selected = selected }
            .combinedClickable(onLongClickLabel = "Select", onLongClick = onSelect, onClick = onClick),
        picture = { PageSheet(doc.coverPath, null, Modifier.fillMaxSize()) },
        title = doc.title,
    ) {
        Text(formatShortDateTime(doc.updatedAt), Modifier.padding(top = 3.dp), color = muted, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Pages, null, Modifier.size(10.dp), tint = muted)
            Text(
                doc.pageCount.toString(),
                Modifier.weight(1f).padding(start = 2.dp).semantics { contentDescription = count(doc.pageCount, "page") },
                color = muted, style = MaterialTheme.typography.labelSmall,
            )
            SelectionBox(
                selected,
                Modifier.toggleable(selected, role = Role.Checkbox) { onSelect() }.semantics { contentDescription = "Select ${doc.title}" },
            )
        }
    }
}

@Composable
internal fun FolderCard(folder: Folder, onOpen: () -> Unit) {
    CardFrame(
        Modifier.clickable(role = Role.Button, onClick = onOpen),
        picture = {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                Icon(ToolIcons.FolderLarge, null, Modifier.size(40.dp), tint = Color.Unspecified)
            }
        },
        title = folder.name,
    ) {}
}

@Composable
private fun CardFrame(modifier: Modifier, picture: @Composable () -> Unit, title: String, details: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.small
    Column(
        Modifier.fillMaxWidth().height(134.dp).clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.secondaryContainer, shape).then(modifier),
    ) {
        Box(Modifier.fillMaxWidth().height(72.dp).padding(1.dp)) { picture() }
        Column(Modifier.padding(horizontal = Space.xs).padding(top = 6.dp)) {
            Text(title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            details()
        }
    }
}

@Composable
internal fun FolderItem(folder: Folder, enabled: Boolean = true, onOpen: () -> Unit) {
    Row(
        Modifier.alpha(if (enabled) 1f else 0.5f).padding(horizontal = Space.l).padding(top = Space.s, bottom = Space.m).fillMaxWidth().height(60.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)
            .clickable(enabled, role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = "${folder.name}, ${count(folder.documentCount, "document")}" }
            .padding(horizontal = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ToolIcons.FolderLarge, null, Modifier.size(44.dp), tint = Color.Unspecified)
        Text(
            folder.name, Modifier.weight(1f).padding(horizontal = Space.s),
            style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
