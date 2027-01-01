package com.jaqscanner.app.core.ui

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.jaqscanner.app.core.common.formatSize
import com.jaqscanner.app.domain.model.Destination
import com.jaqscanner.app.domain.model.ExportedFile
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.usecase.pictureName
import kotlinx.coroutines.launch

fun picturesOf(title: String, pages: List<Page>): List<Picture> =
    pages.mapIndexed { index, page -> Picture(page.processedPath, pictureName(title, index, pages.size)) }

/** Hands finished files to the share sheet or to a folder the user picks, and says how that went. */
@Composable
fun rememberFileDelivery(snackbar: SnackbarHostState, onShare: ((List<ExportedFile>) -> Unit)? = null): (files: List<ExportedFile>, destination: Destination) -> Unit {
    val scope = rememberCoroutineScope()
    val share = rememberFileSharer()
    val save = rememberFileSaver { saved ->
        if (saved != null) scope.launch { snackbar.showSnackbar(if (saved) "Saved" else "The file could not be saved there") }
    }
    return { files, destination ->
        val paths = files.map { it.path }
        val type = files.first().mimeType
        when {
            destination == Destination.Save -> save(paths, type)
            onShare != null -> onShare(files)
            else -> share(paths, type)
        }
        scope.launch { snackbar.showSnackbar("Ready, ${formatSize(files.sumOf { it.sizeBytes })}") }
    }
}
