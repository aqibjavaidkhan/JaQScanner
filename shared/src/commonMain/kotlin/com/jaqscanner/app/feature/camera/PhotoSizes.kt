package com.jaqscanner.app.feature.camera

import com.jaqscanner.app.domain.model.PhotoSize
import kotlin.math.abs
import kotlin.math.roundToInt

private const val QUICK_CHOICES = 4
private const val QUICK_MEGAPIXELS = 8
private const val MIN_WIDTH = 1024
private const val MAX_PIXELS = 32_000_000
private const val FOUR_BY_THREE = 4f / 3
private const val SIXTEEN_BY_NINE = 16f / 9
private const val ASPECT_TOLERANCE = 0.02f

private val PhotoSize.megapixels: Int get() = (pixels / 1_000_000f).roundToInt()
internal val PhotoSize.megapixelLabel: String get() = if (pixels < 1_000_000) "${pixels / 1000}K" else "${megapixels}M"
internal val PhotoSize.isWide: Boolean get() = abs(aspect - SIXTEEN_BY_NINE) < ASPECT_TOLERANCE
private val PhotoSize.isFourByThree: Boolean get() = abs(aspect - FOUR_BY_THREE) < ASPECT_TOLERANCE

/** The sizes worth scanning with, largest first. */
internal fun Iterable<PhotoSize>.usable(): List<PhotoSize> = distinct()
    .filter { it.width >= MIN_WIDTH && it.pixels < MAX_PIXELS && (it.isFourByThree || it.isWide) }
    .sortedWith(compareByDescending(PhotoSize::pixels).thenByDescending(PhotoSize::width))

internal fun List<PhotoSize>.chosen(wanted: PhotoSize?): PhotoSize? = wanted?.takeIf { it in this } ?: firstOrNull { it.isFourByThree } ?: firstOrNull()

/** One of each megapixel count: the largest, then the next ones that are not needlessly large. [selected] is always among them. */
internal fun List<PhotoSize>.quickChoices(selected: PhotoSize): List<PhotoSize> {
    val distinctCounts = groupBy { it.megapixelLabel }.values.map { same ->
        same.find { it == selected } ?: same.find { it.isFourByThree } ?: same.first()
    }
    val quick = (distinctCounts.take(1) + distinctCounts.drop(1).filter { it.megapixels <= QUICK_MEGAPIXELS }).take(QUICK_CHOICES)
    return when {
        selected in quick -> quick
        selected.megapixels > QUICK_MEGAPIXELS -> listOf(selected) + quick.drop(1)
        else -> quick.dropLast(1) + selected
    }
}
