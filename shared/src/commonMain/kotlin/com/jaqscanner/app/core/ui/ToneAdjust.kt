package com.jaqscanner.app.core.ui

import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

/** Live version of the engine's brightness/contrast step. Must stay identical to adjustTone in scan_core.cpp. */
fun toneFilter(brightness: Int, contrast: Int): ColorFilter? {
    if (brightness == 0 && contrast == 0) return null
    val c = 1f + contrast.coerceIn(-100, 100) / (if (contrast > 0) 100f else 200f)
    val shift = 128f - 128f * c + brightness.coerceIn(-100, 100) * 0.9f
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, shift,
                0f, c, 0f, 0f, shift,
                0f, 0f, c, 0f, shift,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}
