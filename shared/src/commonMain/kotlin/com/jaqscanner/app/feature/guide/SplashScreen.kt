package com.jaqscanner.app.feature.guide

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jaqscanner.app.core.common.APP_NAME
import com.jaqscanner.app.core.ui.AppIcons
import com.jaqscanner.app.core.ui.AppLogo
import com.jaqscanner.app.core.ui.Palette
import com.jaqscanner.app.core.ui.Space
import com.jaqscanner.app.core.ui.brandName
import kotlinx.coroutines.delay

private const val FADE_IN_MILLIS = 260
private const val SHOWN_MILLIS = 450L

/** A little above the middle. */
private val LogoPlace = BiasAlignment(0f, -0.18f)
private const val LOGO_CORNER_PERCENT = 24

@Composable
internal fun SplashScreen(onShown: () -> Unit) {
    val end by rememberUpdatedState(onShown)
    val presence = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        presence.animateTo(1f, tween(FADE_IN_MILLIS, easing = FastOutSlowInEasing))
        delay(SHOWN_MILLIS)
        end()
    }
    val scale = 0.93f + (0.07f * presence.value)
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .graphicsLayer { alpha = presence.value },
    ) {
        IconPattern(Modifier.align(LogoPlace))
        Box(
            Modifier
                .align(LogoPlace)
                .size(220.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Palette.BrandSoft.copy(alpha = 0.16f), Color.Transparent),
                    ),
                    CircleShape,
                ),
        )
        Column(
            Modifier
                .align(LogoPlace)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                AppLogo,
                null,
                Modifier
                    .size(100.dp)
                    .shadow(16.dp, RoundedCornerShape(LOGO_CORNER_PERCENT), clip = false)
                    .clip(RoundedCornerShape(LOGO_CORNER_PERCENT)),
            )
            Text(
                APP_NAME,
                color = MaterialTheme.colorScheme.onBackground,
                style = MaterialTheme.typography.brandName.copy(letterSpacing = (-0.5).sp),
                maxLines = 1,
            )
            Text(
                "SCAN  •  ENHANCE  •  SHARE",
                color = Palette.Brand,
                style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = 1.8.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = Space.xxl),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                "On-Device Privacy  •  No Ads",
                modifier = Modifier.padding(horizontal = Space.l, vertical = Space.s),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

private val PatternSize = 400.dp
private val PatternStep = 32.dp
private val PatternIcon = 24.dp
private const val PATTERN_ALPHA = 0.08f

/** Faint icons in staggered rows, which vanish towards the rim of a circle. */
@Composable
private fun IconPattern(modifier: Modifier) {
    val icons = with(AppIcons) { listOf(Edit, Crop, TextScan, Sign, Brush, Pages, Eraser, AddText, Filter, ToWord, Merge, Collage) }
        .map { rememberVectorPainter(it) }
    val tint = ColorFilter.tint(MaterialTheme.colorScheme.primary)
    Canvas(modifier.size(PatternSize)) {
        val step = PatternStep.toPx()
        val iconSize = PatternIcon.toPx()
        val reach = (size.width / 2 / step).toInt()
        for (row in -reach..reach) for (column in -reach..reach) {
            val fromCenter = Offset(column * step, row * step)
            val nearness = 1f - (fromCenter.getDistance() / (size.width / 2)).let { it * it }
            if (nearness <= 0f) continue
            val at = center + fromCenter
            if ((row + column) % 2 == 0) {
                val icon = icons[(row * 5 + column).mod(icons.size)]
                translate(at.x - iconSize / 2, at.y - iconSize / 2) {
                    with(icon) { draw(Size(iconSize, iconSize), PATTERN_ALPHA * nearness, tint) }
                }
            }
        }
    }
}
