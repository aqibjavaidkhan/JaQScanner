package com.jaqscanner.app.feature.pdftools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaqscanner.app.core.ui.AppTopBar
import com.jaqscanner.app.core.ui.EmptyState
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.feature.documents.DocumentLine
import com.jaqscanner.app.feature.documents.ToolItem
import com.jaqscanner.app.feature.documents.ToolSections

internal fun pdfToolSections(onOpen: (PdfTool) -> Unit): List<Pair<String, List<ToolItem>>> {
    val (converting, editing) = PdfTool.entries.partition { it.converts }
    fun items(tools: List<PdfTool>) = tools.map { ToolItem(it.icon, it.label, it.accent, tint = it.accent) { onOpen(it) } }
    return listOf("Convert" to items(converting), "Edit" to items(editing))
}

@Composable
fun PdfToolsScreen(onOpen: (PdfTool) -> Unit, onBack: () -> Unit) {
    Scaffold(topBar = { AppTopBar("PDF Tools", onBack) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Space.xl)) {
            ToolSections(pdfToolSections(onOpen))
        }
    }
}

/** Every tool starts with the document it works on. */
@Composable
fun PickDocumentScreen(tool: PdfTool, documents: DocumentRepository, onPicked: (documentId: String) -> Unit, onBack: () -> Unit) {
    val all by remember { documents.observeDocuments() }.collectAsStateWithLifecycle(null)
    val usable = all?.filter { it.pageCount > 0 }?.sortedByDescending { it.updatedAt }
    Scaffold(topBar = { AppTopBar(tool.label, onBack) }) { padding ->
        if (usable?.isEmpty() == true) EmptyState("No documents yet", "Scan or import a document first.", Modifier.padding(padding))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            items(usable.orEmpty(), key = { it.id }) { doc -> DocumentLine(doc, Modifier.clickable { onPicked(doc.id) }) {} }
        }
    }
}
