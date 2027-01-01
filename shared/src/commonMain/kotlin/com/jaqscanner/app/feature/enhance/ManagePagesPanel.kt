package com.jaqscanner.app.feature.enhance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.common.moved
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.BackAction
import com.jaqscanner.app.core.ui.DeletePagesDialog
import com.jaqscanner.app.core.ui.ReorderHint
import com.jaqscanner.app.core.ui.ReorderablePage
import com.jaqscanner.app.core.ui.SelectablePageTile
import com.jaqscanner.app.core.ui.SheetTitleBar
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.ToolButton
import com.jaqscanner.app.core.ui.ToolSheet

/** Turning and deleting take effect at once; a new order is only kept when it is accepted. */
@Composable
internal fun ManagePagesPanel(state: EnhanceState, send: (EnhanceEvent) -> Unit, onClose: () -> Unit) {
    val pagesById = state.items.associate { it.page.id to it.page }
    var draggedOrder by remember { mutableStateOf(state.items.map { it.page.id }) }
    val order = draggedOrder.filter { it in pagesById }
    var chosen by remember { mutableStateOf(setOfNotNull(state.item?.page?.id)) }
    val selection = chosen.filterTo(mutableSetOf()) { it in pagesById }
    var confirmingDelete by remember { mutableStateOf(false) }

    BackAction(onBack = onClose)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            SelectionTitle(selection.size, allSelected = selection.size == order.size) { selectAll ->
                chosen = if (selectAll) order.toSet() else emptySet()
            }
            ReorderHint()
            val grid = rememberLazyGridState()
            LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.weight(1f).fillMaxWidth(), grid,
                contentPadding = PaddingValues(start = Space.l, end = Space.l, bottom = Space.l),
                horizontalArrangement = Arrangement.spacedBy(Space.s),
                verticalArrangement = Arrangement.spacedBy(Space.l),
            ) {
                itemsIndexed(order, key = { _, id -> id }) { index, id ->
                    val selected = id in selection
                    ReorderablePage(
                        index, order, grid,
                        onMove = { moved, onto -> draggedOrder = order.moved(moved, onto) },
                        onDropped = {},
                        clickLabel = if (selected) "Deselect page" else "Select page",
                        onClick = { chosen = if (selected) selection - id else selection + id },
                    ) {
                        SelectablePageTile(pagesById.getValue(id), index, selected, ContentScale.Crop)
                    }
                }
            }
            ToolSheet {
                Row(Modifier.fillMaxWidth().padding(vertical = Space.m)) {
                    val slot = Modifier.weight(1f)
                    val anySelected = selection.isNotEmpty()
                    ToolButton(AppIcons.RotateLeft, "Left", { send(EnhanceEvent.TurnPages(selection, quarterTurns = -1)) }, slot, anySelected)
                    ToolButton(AppIcons.RotateRight, "Right", { send(EnhanceEvent.TurnPages(selection, quarterTurns = 1)) }, slot, anySelected)
                    ToolButton(AppIcons.Trash, "Delete", { confirmingDelete = true }, slot, anySelected)
                }
                SheetTitleBar("Manage Pages", onClose, { send(EnhanceEvent.PagesReordered(order)); onClose() }, acceptEnabled = true)
            }
        }
    }
    if (confirmingDelete) {
        DeletePagesDialog(selection.size, state.documentPageCount, { send(EnhanceEvent.DeletePages(selection)) }, { confirmingDelete = false })
    }
}

@Composable
private fun SelectionTitle(selectedCount: Int, allSelected: Boolean, onSelectAll: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().background(scheme.surfaceContainer).statusBarsPadding().height(56.dp)) {
        Text("$selectedCount selected", Modifier.align(Alignment.Center), style = MaterialTheme.typography.titleLarge)
        TextButton({ onSelectAll(!allSelected) }, Modifier.align(Alignment.CenterEnd)) {
            Text(if (allSelected) "Deselect All" else "Select All", color = scheme.primary, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
