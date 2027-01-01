package com.jaqscanner.app.feature.markup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.AppButton
import com.jaqscanner.app.core.ui.AppIconButton
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.AppTopBar
import com.jaqscanner.app.core.ui.BackAction
import com.jaqscanner.app.core.ui.ButtonSize
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.ReadingOverlay
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.fits
import com.jaqscanner.app.core.ui.plainTextClip
import com.jaqscanner.app.domain.model.PrintedLine
import com.jaqscanner.app.domain.model.contains
import com.jaqscanner.app.domain.model.rewordedFrom
import com.jaqscanner.app.domain.model.wordingOf
import kotlinx.coroutines.launch

private val MenuWidth = 126.dp
private val MenuRowHeight = 31.dp
private const val FINGER_ROOM = 0.01f

/** The line that was touched, or with it all lines of its page. */
private data class LineSelection(val pageId: String, val index: Int, val wholePage: Boolean = false)

@Composable
internal fun RewordTool(state: MarkupState, send: (MarkupEvent) -> Unit, onLeave: () -> Unit, onSave: () -> Unit) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val texts = rememberTextMeasurer()
    var selection by remember { mutableStateOf<LineSelection?>(null) }
    var rewording by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        AppTopBar("", onLeave, backIcon = AppIcons.Close) {
            AppButton("Save", onSave, Modifier.padding(horizontal = Space.m), enabled = state.changed, size = ButtonSize.Bar)
        }
        RewordingBar(state, send) { selection = null }
        if (state.pages.isNotEmpty()) LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), rememberLazyListState(state.startIndex), verticalArrangement = Arrangement.spacedBy(Space.s),
        ) {
            items(state.pages, key = { it.page.id }) { marked ->
                val lines = marked.lines.orEmpty()
                val here = selection?.takeIf { it.pageId == marked.page.id }
                BoxWithConstraints {
                    MarkupPage(
                        marked, state.tool, Modifier.fillMaxWidth(),
                        onTap = { at, _ ->
                            val touched = lines.indexOfFirst { line -> at in line.frame.run { copy(width = width + FINGER_ROOM, height = height + FINGER_ROOM) } }
                            selection = if (touched >= 0) LineSelection(marked.page.id, touched) else null
                        },
                    )
                    if (here != null) {
                        val chosen = if (here.wholePage) lines else listOf(lines[here.index])
                        SelectedLines(chosen, Modifier.matchParentSize())
                        LineMenu(
                            lines[here.index], maxWidth.value, maxWidth.value / marked.page.aspectRatio, here.wholePage,
                            onCopy = {
                                scope.launch { clipboard.setClipEntry(plainTextClip(chosen.joinToString("\n") { marked.marks.wordingOf(it) })) }
                                selection = null
                            },
                            onDelete = {
                                send(MarkupEvent.Reworded(marked.page.id, chosen.associateWith { "" }))
                                selection = null
                            },
                            onSelectAll = { selection = here.copy(wholePage = !here.wholePage) },
                            onReword = { rewording = true },
                        )
                    }
                }
            }
        }
    }
    val chosen = selection
    if (chosen != null && !rewording) BackAction { selection = null }
    val page = chosen?.let { state.page(it.pageId) }
    if (rewording && chosen != null && page != null) {
        val lines = page.lines.orEmpty()
        val line = lines[chosen.index]
        TextEntry(
            page.marks.wordingOf(line).ifEmpty { line.text }, "Enter text", state.tool.title,
            onConfirm = { text ->
                send(MarkupEvent.Reworded(page.page.id, lines.rewordedFrom(chosen.index, text, page.marks::wordingOf, texts::fits)))
                rewording = false
                selection = null
            },
            onCancel = { rewording = false },
            selectsAll = false,
        )
    }
    state.readingPercent?.let { ReadingOverlay(it, onCancel = onLeave) }
}

@Composable
private fun RewordingBar(state: MarkupState, send: (MarkupEvent) -> Unit, onChange: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(32.dp).padding(end = Space.l), verticalAlignment = Alignment.CenterVertically) {
        if (state.rewordings.isEmpty() && state.undoneRewordings.isEmpty()) {
            Text("Tap text to edit.", Modifier.padding(start = Space.s), color = Palette.InkOrange, style = MaterialTheme.typography.bodyMedium)
        } else {
            AppIconButton(AppIcons.Undo, "Undo", { onChange(); send(MarkupEvent.RewordingUndone) }, Modifier.size(44.dp, 32.dp), state.rewordings.isNotEmpty())
            AppIconButton(AppIcons.Redo, "Redo", { onChange(); send(MarkupEvent.RewordingRedone) }, Modifier.size(44.dp, 32.dp), state.undoneRewordings.isNotEmpty())
        }
        Spacer(Modifier.weight(1f))
        Text("${state.characters} characters", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SelectedLines(lines: List<PrintedLine>, modifier: Modifier) {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    Canvas(modifier) {
        for (frame in lines.map { it.frame }) {
            val center = Offset(frame.center.x, frame.center.y) * size.width
            val area = Size(frame.width, frame.height) * size.width
            rotate(frame.degrees, center) { drawRect(color, center - Offset(area.width, area.height) / 2f, area) }
        }
    }
}

/** Lies below the [line], or as far down as the page reaches. */
@Composable
private fun LineMenu(
    line: PrintedLine,
    pageWidth: Float,
    pageHeight: Float,
    wholePage: Boolean,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onSelectAll: () -> Unit,
    onReword: () -> Unit,
) {
    val rows = if (wholePage) 3 else 4
    val height = MenuRowHeight * rows + Space.s * 2
    val left = (line.frame.center.x * pageWidth).dp - MenuWidth / 2
    val top = ((line.frame.center.y + line.frame.height / 2) * pageWidth).dp + Space.l
    Column(
        Modifier
            .offset(left.coerceIn(0.dp, pageWidth.dp - MenuWidth), top.coerceAtMost(pageHeight.dp - height).coerceAtLeast(0.dp))
            .width(MenuWidth)
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(vertical = Space.s),
    ) {
        MenuRow(AppIcons.Copy, "Copy", onCopy)
        MenuRow(AppIcons.Trash, "Delete", onDelete)
        MenuRow(AppIcons.AddText, if (wholePage) "Deselect All" else "Select All", onSelectAll)
        if (!wholePage) MenuRow(AppIcons.TextScan, "Edit Text", onReword)
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(MenuRowHeight).clickable(role = Role.Button, onClick = onClick).padding(horizontal = Space.m),
        Arrangement.spacedBy(Space.m), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
