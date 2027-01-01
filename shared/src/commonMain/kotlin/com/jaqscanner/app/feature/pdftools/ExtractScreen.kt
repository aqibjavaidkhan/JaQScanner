package com.jaqscanner.app.feature.pdftools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jaqscanner.app.core.common.count
import com.jaqscanner.app.core.ui.AppButton
import com.jaqscanner.app.core.ui.AppTopBar
import com.jaqscanner.app.core.ui.BusyOverlay
import com.jaqscanner.app.core.ui.ButtonSize
import com.jaqscanner.app.core.ui.SelectablePageTile
import com.jaqscanner.app.core.ui.Space

@Composable
fun ExtractScreen(viewModel: ExtractViewModel, onExtracted: (documentId: String) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ExtractEffect.Extracted -> onExtracted(effect.documentId)
                is ExtractEffect.Message -> snackbar.showSnackbar(effect.text)
            }
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { AppTopBar("Select Pages", onBack) },
        bottomBar = {
            Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainer).navigationBarsPadding().padding(Space.l)) {
                AppButton(
                    if (state.chosen.isEmpty()) "Extract" else "Extract ${count(state.chosen.size, "page")}",
                    { viewModel.send(ExtractEvent.Extract) }, Modifier.fillMaxWidth(), enabled = state.chosen.isNotEmpty(), size = ButtonSize.Tall,
                )
            }
        },
    ) { padding ->
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(Space.l),
            horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.l),
        ) {
            itemsIndexed(state.pages, key = { _, page -> page.id }) { index, page ->
                Box(Modifier.clickable { viewModel.send(ExtractEvent.PageToggled(page.id)) }) {
                    SelectablePageTile(page, index, selected = page.id in state.chosen, ContentScale.Crop)
                }
            }
        }
    }
    if (state.working) BusyOverlay("Copying pages…", delayMillis = 300)
}
