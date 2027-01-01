package com.jaqscanner.app.feature.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.jaqscanner.app.core.ui.BackAction
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.TextEntry

@Composable
internal fun PageTitleSheet(title: String, note: String, onSave: (title: String, note: String) -> Unit, onClose: () -> Unit) {
    val titleText = rememberTextFieldState(title)
    val noteText = rememberTextFieldState(note)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackAction(onBack = onClose)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding().imePadding().padding(horizontal = Space.l), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                TextButton(onClose, Modifier.align(Alignment.CenterStart)) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                }
                Text("Page Title", style = MaterialTheme.typography.titleMedium)
                TextButton({ onSave(titleText.text.trim().toString(), noteText.text.trim().toString()) }, Modifier.align(Alignment.CenterEnd)) {
                    Text("Save", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                }
            }
            TextEntry(titleText, "Add Title", Modifier.height(52.dp).focusRequester(focus), TextFieldLineLimits.SingleLine)
            Text("Note", style = MaterialTheme.typography.titleSmall)
            TextEntry(noteText, "Add your notes here", Modifier.weight(1f, fill = false).height(356.dp), TextFieldLineLimits.Default)
        }
    }
}
