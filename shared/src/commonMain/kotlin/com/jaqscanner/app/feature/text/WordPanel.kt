package com.jaqscanner.app.feature.text

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.common.count
import com.jaqscanner.app.core.ui.ActionSheet
import com.jaqscanner.app.core.ui.AppButton
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.AppTopBar
import com.jaqscanner.app.core.ui.BackAction
import com.jaqscanner.app.core.ui.ButtonSize
import com.jaqscanner.app.core.ui.PageChip
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.SheetAction
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.ToolSheet
import com.jaqscanner.app.core.ui.wordText
import com.jaqscanner.app.domain.model.Destination
import com.jaqscanner.app.domain.model.PageText
import com.jaqscanner.app.domain.usecase.TextFormat
import com.jaqscanner.app.domain.word.WORD_MARGIN_PT
import com.jaqscanner.app.domain.word.WordPage
import com.jaqscanner.app.domain.word.wordPage

/** Shows the text as the Word file will have it. Every page can be edited in place. */
@Composable
internal fun WordPanel(
    state: TextState,
    fields: Map<String, TextFieldState>,
    snackbar: SnackbarHostState,
    send: (TextEvent) -> Unit,
    onClose: () -> Unit,
) {
    val list = rememberLazyListState()
    val shown by remember { derivedStateOf { list.firstVisibleItemIndex } }
    var exporting by remember { mutableStateOf(false) }
    BackAction(onBack = onClose)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.imePadding()) {
            AppTopBar(if (state.title.startsWith("To Word")) state.title else "To Word_${state.title}", onClose)
            Text(
                count(state.texts.values.sumOf { it.text.length }, "character"), Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
            )
            Box(Modifier.weight(1f)) {
                LazyColumn(Modifier.fillMaxSize(), list, verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    itemsIndexed(state.pages, key = { _, page -> page.id }) { index, page ->
                        val text = state.texts[page.id] ?: PageText("")
                        fields[page.id]?.let { WordSheet(remember(page, text, state.paper) { wordPage(page, text, state.paper) }, it, "Page ${index + 1}") }
                    }
                }
                if (state.pages.isNotEmpty()) {
                    PageChip(Modifier.padding(start = 20.dp, top = 10.dp)) {
                        Text("${shown + 1}/${state.pages.size}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            ToolSheet {
                AppButton(
                    "Export Document", { exporting = true }, Modifier.align(Alignment.End).padding(horizontal = Space.l, vertical = Space.s).width(157.dp),
                    enabled = state.texts.isNotEmpty(), size = ButtonSize.Step, color = Palette.WordBlue,
                )
            }
        }
    }
    if (exporting) {
        fun export(destination: Destination) = send(TextEvent.Export(TextFormat.Word, destination))
        ActionSheet(
            "Export Document",
            listOf(
                SheetAction(AppIcons.Share, "Share") { export(Destination.Share) },
                SheetAction(AppIcons.Save, "Save to this device") { export(Destination.Save) },
            ),
        ) { exporting = false }
    }
}

@Composable
private fun WordSheet(page: WordPage, field: TextFieldState, label: String) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val scale = maxWidth / page.widthPt
    val density = LocalDensity.current
    val sizes = OutputTransformation {
        // The text may be a moment ahead of the page that was made from it.
        page.paragraphs.filter { it.end <= length && it.start < it.end }.forEach { paragraph ->
            addStyle(SpanStyle(fontSize = with(density) { (scale * paragraph.sizePt).toSp() }), paragraph.start, paragraph.end)
        }
    }
    BasicTextField(
        field,
        Modifier.fillMaxWidth().heightIn(min = scale * page.heightPt).background(Palette.White)
            .drawBehind { drawMarginMarks() }.padding(scale * WORD_MARGIN_PT).semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.wordText, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), outputTransformation = sizes,
    )
}

private fun DrawScope.drawMarginMarks() {
    val corner = 20.dp.toPx()
    val arm = 12.dp.toPx()
    for ((x, outX) in listOf(corner to -arm, size.width - corner to arm)) {
        for ((y, outY) in listOf(corner to -arm, size.height - corner to arm)) {
            drawLine(Palette.Grey3, Offset(x, y), Offset(x + outX, y), 1.dp.toPx())
            drawLine(Palette.Grey3, Offset(x, y), Offset(x, y + outY), 1.dp.toPx())
        }
    }
}
