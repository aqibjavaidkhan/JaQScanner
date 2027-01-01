package com.jaqscanner.app.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

val AppLogo: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder(defaultWidth = 96.dp, defaultHeight = 96.dp, viewportWidth = 512f, viewportHeight = 512f)
        .addPath(
            addPathNodes("M-128,-128H640V640H-128Z"),
            fill = SolidColor(Color(0xFF071F18)),
        )
        .addPath(
            addPathNodes("M-128,407H640V640H-128Z"),
            fill = SolidColor(Color(0xFF10B981)),
        )
        .addPath(
            addPathNodes("M156,104H206V236C206,292 175,322 128,322C98,322 76,311 66,293L94,254C103,267 113,275 127,275C147,275 156,261 156,232Z"),
            fill = SolidColor(Color(0xFFFFFFFF)),
        )
        .addPath(
            addPathNodes("M242,213C242,149 282,104 340,104C398,104 438,149 438,213C438,277 398,322 340,322C282,322 242,277 242,213ZM292,213C292,251 311,277 340,277C369,277 388,251 388,213C388,175 369,149 340,149C311,149 292,175 292,213Z"),
            fill = SolidColor(Color(0xFFFFFFFF)), pathFillType = PathFillType.EvenOdd,
        )
        .addPath(
            addPathNodes("M342,262L374,234L448,308L416,336Z"),
            fill = SolidColor(Color(0xFFFFFFFF)),
        )
        .build()
}
