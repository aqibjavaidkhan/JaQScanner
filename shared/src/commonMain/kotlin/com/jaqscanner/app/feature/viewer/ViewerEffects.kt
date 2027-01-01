package com.jaqscanner.app.feature.viewer

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

@Composable
internal fun ViewerEffects(
    viewModel: ViewerViewModel,
    snackbar: SnackbarHostState,
    onDocumentGone: () -> Unit,
) {
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ViewerEffect.DocumentGone -> onDocumentGone()
                is ViewerEffect.Message -> snackbar.showSnackbar(effect.text)
            }
        }
    }
}
