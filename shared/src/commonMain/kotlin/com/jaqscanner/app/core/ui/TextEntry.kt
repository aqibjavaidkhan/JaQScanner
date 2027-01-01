package com.jaqscanner.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle

/** A text field on a plain card. */
@Composable
fun TextEntry(
    state: TextFieldState,
    hint: String,
    modifier: Modifier = Modifier,
    lines: TextFieldLineLimits = TextFieldLineLimits.Default,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    label: String = hint,
) {
    val scheme = MaterialTheme.colorScheme
    BasicTextField(
        state, modifier.fillMaxWidth().semantics { contentDescription = label }, lineLimits = lines,
        textStyle = style.copy(color = scheme.onSurface), cursorBrush = SolidColor(scheme.primary),
        decorator = { field ->
            Box(Modifier.background(scheme.surfaceContainer, MaterialTheme.shapes.small).padding(Space.l)) {
                if (state.text.isEmpty()) Text(hint, color = scheme.onSurfaceVariant, style = style)
                field()
            }
        },
    )
}
