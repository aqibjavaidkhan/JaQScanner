package com.jaqscanner.app.core.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import com.jaqscanner.app.domain.model.NormPoint

internal fun NormPoint.on(image: Rect) = Offset(image.left + x * image.width, image.top + y * image.height)

internal fun polygon(points: List<Offset>) = Path().apply {
    points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    close()
}
