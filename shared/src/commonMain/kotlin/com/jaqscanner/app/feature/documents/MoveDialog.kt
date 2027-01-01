package com.jaqscanner.app.feature.documents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.AppAlertDialog
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.domain.model.Folder
import com.jaqscanner.app.domain.model.Page

@Composable
internal fun MoveDialog(state: DocumentsState, onMove: (String?) -> Unit, onNewFolder: () -> Unit, onDismiss: () -> Unit) {
    AppAlertDialog("Move to", onDismiss) {
        LazyColumn {
            if (state.folderId != null) item { Target(AppIcons.Page, "No folder") { onMove(null) } }
            items(state.folders.filter { it.id != state.folderId }, key = { it.id }) { folder ->
                Target(AppIcons.Folder, folder.name) { onMove(folder.id) }
            }
            item { Target(AppIcons.FolderPlus, "New folder", onNewFolder) }
        }
    }
}

@Composable
private fun Target(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null)
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
