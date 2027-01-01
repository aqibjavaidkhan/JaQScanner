package com.jaqscanner.app.domain.word

import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.PageSize
import com.jaqscanner.app.domain.model.PageText
import com.jaqscanner.app.domain.model.TextSpot
import kotlin.math.abs
import kotlin.math.roundToInt

const val WORD_MARGIN_PT = 72f
private const val USUAL_SIZE_PT = 11
private val PossibleSizes = 8..40

/** Lines within this share of the usual size are the same size, measured unevenly. */
private const val SAME_SIZE = 0.2f

/** How much wider than usual the letters of a font can be. */
private const val WIDEST_LETTERS = 1.5f

/** Characters [start] until [end] of the text. */
data class WordParagraph(val start: Int, val end: Int, val sizePt: Int)

/** One scanned page as Word shows it. */
class WordPage(val text: String, val paragraphs: List<WordParagraph>, val widthPt: Float, val heightPt: Float)

/** Letters get about the size they have on paper of [paper]'s size. */
fun wordPage(page: Page, pageText: PageText, paper: PageSize): WordPage {
    val sheet = if (paper == PageSize.Auto) PageSize.A4 else paper
    val wide = page.aspectRatio > 1f
    val width = if (wide) sheet.heightPt else sheet.widthPt
    val photoHeight = width / page.aspectRatio

    val sizes = pageText.spots.associateWith { it.letterSize(pageText.text, width, photoHeight) }
    val bodySize = median(pageText.spots.flatMap { spot -> List(spot.end - spot.start) { sizes.getValue(spot) } }) ?: USUAL_SIZE_PT.toFloat()

    var start = 0
    val paragraphs = pageText.text.split('\n').map { line ->
        val end = start + line.length
        val measured = median(pageText.spots.filter { it.start < end && it.end > start }.map(sizes::getValue)) ?: bodySize
        val size = if (abs(measured - bodySize) <= bodySize * SAME_SIZE) bodySize else measured
        WordParagraph(start, end, size.roundToInt().coerceIn(PossibleSizes)).also { start = end + 1 }
    }
    return WordPage(pageText.text, paragraphs, width, if (wide) sheet.widthPt else sheet.heightPt)
}

private fun median(values: List<Float>): Float? = values.sorted().let { it.getOrNull(it.size / 2) }

/** A line's box only reaches as far as its letters do, so its height is not the size of the font itself. */
private fun TextSpot.letterSize(text: String, pageWidthPt: Float, pageHeightPt: Float): Float {
    val letters = text.substring(start, end)
    val shareOfSize = when {
        letters.any { it > '\u02FF' } -> 1f
        letters.any { it in "gjpqy,;()[]{}Q" } -> 0.93f
        else -> 0.72f
    }
    val byHeight = (area.bottom - area.top) * pageHeightPt / shareOfSize
    // A pen stroke through the line makes its box higher, but hardly wider.
    val usualAdvance = if (letters.any { it > '\u02FF' }) 0.4f else 0.5f
    val byWidth = (area.right - area.left) * pageWidthPt / (letters.length.coerceAtLeast(1) * usualAdvance)
    return if (byHeight > byWidth * WIDEST_LETTERS) byWidth else byHeight
}
