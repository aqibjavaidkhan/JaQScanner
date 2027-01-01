package com.jaqscanner.app.feature.importing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.AppTopBar
import com.jaqscanner.app.core.ui.BackAction
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.SelectionBox
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.ZoomableImage
import com.jaqscanner.app.core.ui.importButton
import com.jaqscanner.app.core.ui.importTitle
import kotlinx.coroutines.launch

@Composable
internal fun PhotoPreview(
    photos: List<String>,
    opened: String,
    selection: List<String>,
    onToggle: (String) -> Unit,
    onImport: () -> Unit,
    onBack: () -> Unit,
) {
    val pager = rememberPagerState(photos.indexOf(opened).coerceAtLeast(0)) { photos.size }
    val scope = rememberCoroutineScope()
    var controlsShown by remember { mutableStateOf(true) }
    val scheme = MaterialTheme.colorScheme
    val current = photos.getOrNull(pager.currentPage)
    BackAction(enabled = true, onBack)

    Box(Modifier.fillMaxSize().background(scheme.surfaceContainer).navigationBarsPadding()) {
        HorizontalPager(pager, Modifier.fillMaxSize().background(scheme.background), key = { photos[it] }) { index ->
            ZoomableImage(photos[index], "Photo ${index + 1}", Modifier.fillMaxSize()) { controlsShown = !controlsShown }
        }
        if (controlsShown && current != null) {
            AppTopBar(
                "${pager.currentPage + 1}/${photos.size}", onBack, backIcon = AppIcons.BoldBack, titleOffset = ImportTitleOffset, titleStyle = MaterialTheme.typography.importTitle,
            ) { ImportButton(selection.size, onImport) }
            Column(Modifier.align(Alignment.BottomCenter)) {
                if (selection.isNotEmpty()) {
                    SelectedPhotos(
                        selection,
                        onOpen = { photo -> photos.indexOf(photo).takeIf { it >= 0 }?.let { scope.launch { pager.scrollToPage(it) } } },
                        onRemove = onToggle,
                    )
                }
                SelectBar(current in selection) { onToggle(current) }
            }
        }
    }
}

@Composable
private fun SelectBar(selected: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(59.dp).background(MaterialTheme.colorScheme.surfaceContainer).padding(end = 15.6.dp, bottom = 2.6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.toggleable(selected, role = Role.Checkbox) { onToggle() },
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SelectionBox(selected, size = 18.dp, border = 1.8.dp, mark = AppIcons.BoldCheck)
            Text("Select", color = Palette.BrandSoft, style = MaterialTheme.typography.importButton)
        }
    }
}

@Composable
private fun SelectedPhotos(photos: List<String>, onOpen: (String) -> Unit, onRemove: (String) -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().height(72.dp).background(Palette.Black.copy(alpha = 0.85f)),
        contentPadding = PaddingValues(horizontal = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        items(photos, key = { it }) { photo ->
            Box(Modifier.size(60.dp, 72.dp)) {
                AsyncImage(
                    photo, "Selected photo", Modifier.offset(1.1.dp, 8.4.dp).size(57.5.dp).clickable { onOpen(photo) },
                    contentScale = ContentScale.Crop,
                )
                Box(
                    Modifier.offset(47.dp, 3.3.dp).size(18.dp).background(Palette.White, CircleShape).padding(1.dp)
                        .background(Palette.Remove, CircleShape).clickable(onClickLabel = "Remove", role = Role.Button) { onRemove(photo) },
                    contentAlignment = Alignment.Center,
                ) { Icon(AppIcons.BoldClose, "Remove", Modifier.size(18.dp), tint = Palette.White) }
            }
        }
    }
}
