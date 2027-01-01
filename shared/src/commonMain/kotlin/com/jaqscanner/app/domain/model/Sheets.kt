package com.jaqscanner.app.domain.model

import kotlin.math.hypot

private const val A4_WIDTH_MM = 210f
private const val A4_HEIGHT_MM = 297f
const val A4_ASPECT = A4_WIDTH_MM / A4_HEIGHT_MM
private const val CARD_GAP_MM = 16f
private const val CARD_CORNER_MM = 3.2f
private const val GUIDE_WIDTH = 0.88f
private const val LARGEST_GUIDE_MISS = 0.12f

/** An image on a sheet of paper. Lengths are fractions of the sheet's width. */
data class PlacedImage(val path: String, val left: Float, val top: Float, val width: Float, val height: Float, val corner: Float = 0f)

/** The photo of one side of a card, and what of it is the card. [found] is the outline before the user changed it. */
data class CardSide(val photo: String, val found: Quad, val quad: Quad = found, val quarterTurns: Int = 0) {
    val stands: Boolean get() = quarterTurns % 2 != 0
}

/** Cards that are copied onto a sheet in their true size. Each of the [sides] is photographed once. */
enum class CardKind(val label: String, val sides: List<String>, private val widthMm: Float, private val heightMm: Float) {
    General("General", listOf("Front", "Back"), 85.6f, 54f),
    DriverLicense("Driver License", listOf("Front", "Back"), 85.6f, 54f),
    IdCard("ID Card", listOf("Front", "Back"), 85.6f, 54f),
    Passport("Passport", listOf("Photo page"), 125f, 88f),
    BankCard("Bank Card", listOf("Front", "Back"), 85.6f, 54f);

    /** Where the card belongs in a photo of the given shape. */
    fun guide(photoAspect: Float): Quad {
        val height = GUIDE_WIDTH * photoAspect * heightMm / widthMm
        val left = (1 - GUIDE_WIDTH) / 2
        val top = (1 - height) / 2
        return Quad(NormPoint(left, top), NormPoint(1 - left, top), NormPoint(1 - left, 1 - top), NormPoint(left, 1 - top))
    }

    /** The [found] outline when it is the card in the guide, and the guide itself for anything else. */
    fun cut(found: Quad?, photoAspect: Float): Quad {
        val guide = guide(photoAspect)
        val fits = found != null && found.corners.zip(guide.corners).all { (a, b) -> hypot(a.x - b.x, a.y - b.y) < LARGEST_GUIDE_MISS }
        return if (fits) found else guide
    }

    /** The cards below each other. Those in [standing] are turned to their narrow side. */
    fun onSheet(paths: List<String>, standing: Set<Int> = emptySet()): List<PlacedImage> {
        val sizes = paths.indices.map { if (it in standing) heightMm to widthMm else widthMm to heightMm }
        var top = (A4_HEIGHT_MM - sizes.sumOf { it.second.toDouble() }.toFloat() - (paths.size - 1) * CARD_GAP_MM) / 2
        return paths.zip(sizes) { path, (width, height) ->
            PlacedImage(
                path, left = (A4_WIDTH_MM - width) / 2 / A4_WIDTH_MM, top = top / A4_WIDTH_MM,
                width = width / A4_WIDTH_MM, height = height / A4_WIDTH_MM, corner = CARD_CORNER_MM / A4_WIDTH_MM,
            ).also { top += height + CARD_GAP_MM }
        }
    }

    fun placed(cards: List<CardSide>): List<PlacedImage> = onSheet(cards.map { it.photo }, cards.indices.filterTo(mutableSetOf()) { cards[it].stands })
}

private const val COLLAGE_MARGIN = 0.03f

enum class CollageLayout(val rows: Int, val columns: Int) {
    TwoRows(2, 1), TwoColumns(1, 2), ThreeColumns(1, 3), ThreeRows(3, 1), Four(2, 2), Six(3, 2);

    /** Every page is as large as its part of the sheet allows, and lies in the middle of it. */
    fun sheets(pages: List<Page>): List<List<PlacedImage>> = pages.chunked(rows * columns).map { onSheet ->
        val cellWidth = 1f / columns
        val cellHeight = 1 / A4_ASPECT / rows
        onSheet.mapIndexed { index, page ->
            val width = minOf(cellWidth - 2 * COLLAGE_MARGIN, (cellHeight - 2 * COLLAGE_MARGIN) * page.aspectRatio)
            val height = width / page.aspectRatio
            PlacedImage(
                page.processedPath,
                left = index % columns * cellWidth + (cellWidth - width) / 2, top = index / columns * cellHeight + (cellHeight - height) / 2,
                width, height,
            )
        }
    }
}

/** All pages below each other in full width. The height comes with it, in widths. */
fun longImage(pages: List<Page>): Pair<List<PlacedImage>, Float> {
    val tops = pages.runningFold(0f) { top, page -> top + 1 / page.aspectRatio }
    return pages.mapIndexed { index, page -> PlacedImage(page.processedPath, 0f, tops[index], 1f, 1 / page.aspectRatio) } to tops.last()
}
