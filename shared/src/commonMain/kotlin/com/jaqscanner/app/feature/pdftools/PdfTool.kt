package com.jaqscanner.app.feature.pdftools

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.Palette
import kotlinx.serialization.Serializable

@Serializable
enum class PdfTool(val label: String, internal val icon: ImageVector, internal val accent: Color, internal val converts: Boolean = false) {
    ToImages("PDF to Images", AppIcons.ImportImages, Palette.ToolTeal, converts = true),
    ToLongImage("PDF to Long Image", AppIcons.PageList, Palette.ToolBlue, converts = true),
    Sign("Sign", AppIcons.Sign, Palette.ToolTeal),
    Watermark("Add Watermark", AppIcons.Watermark, Palette.ToolBlue),
    Compress("Compress PDF", AppIcons.Compress, Palette.ToolBlue),
    Merge("Merge Files", AppIcons.Collage, Palette.ToolTeal),
    Extract("PDF Extract", AppIcons.Pages, Palette.ToolBlue),
    Reorder("Reorder Pages", AppIcons.Grid, Palette.ToolBlue),
}
