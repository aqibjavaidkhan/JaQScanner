package com.jaqscanner.app.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** In marks, positions and lengths are fractions of the page width, so they fit every size a page is drawn in. */
@Serializable
data class MarkPoint(val x: Float, val y: Float)

@Serializable
data class InkLine(val points: List<MarkPoint>, val width: Float, val color: Int = 0, val erases: Boolean = false)

/** [degrees] turn the frame clockwise around its center. */
@Serializable
data class MarkFrame(val center: MarkPoint, val width: Float, val height: Float, val degrees: Float = 0f)

operator fun MarkFrame.contains(point: MarkPoint): Boolean {
    val inside = MarkPoint(point.x - center.x, point.y - center.y).turned(-degrees)
    return abs(inside.x) <= width / 2 && abs(inside.y) <= height / 2
}

/** Turned clockwise around the origin. */
fun MarkPoint.turned(degrees: Float): MarkPoint {
    val angle = degrees * PI.toFloat() / 180
    return MarkPoint(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))
}

@Serializable
sealed interface Mark

/** A mark that is put on the page as one piece and can be moved. */
@Serializable
sealed interface PlacedMark : Mark {
    val frame: MarkFrame
    fun placed(frame: MarkFrame): PlacedMark
}

@Serializable
@SerialName("brush")
data class BrushMark(val lines: List<InkLine>) : Mark

@Serializable
@SerialName("mosaic")
data class MosaicMark(val lines: List<InkLine>) : Mark

/** Shows bare paper where it was drawn. */
@Serializable
@SerialName("erase")
data class EraseMark(val lines: List<InkLine>) : Mark

/** [signature] is drawn in fractions of the frame width, [boldness] times as thick as it was signed. */
@Serializable
@SerialName("signature")
data class SignatureMark(
    val signature: Signature,
    override val frame: MarkFrame,
    /** Replaces the colours it was signed in. */
    val color: Int? = null,
    val boldness: Float = 1f,
) : PlacedMark {
    override fun placed(frame: MarkFrame) = copy(frame = frame)
}

@Serializable
@SerialName("text")
data class TextMark(
    val text: String,
    val color: Int,
    override val frame: MarkFrame,
    val isWatermark: Boolean = false,
) : PlacedMark {
    override fun placed(frame: MarkFrame) = copy(frame = frame)
}

/** A line of text printed on the page. Its letters stand on [baseline], measured from the top of the frame, and may run on for [room]. */
@Serializable
data class PrintedLine(
    val text: String,
    val frame: MarkFrame,
    val letterSize: Float,
    val baseline: Float,
    val room: Float,
    val color: Int,
    /** Colours from left to right behind light letters, which paper cannot cover. */
    val behind: List<Int> = emptyList(),
    /** Width of its letters against those of the font. */
    val stretch: Float = 1f,
    val serif: Boolean = false,
    val bold: Boolean = false,
    val startsParagraph: Boolean = true,
)

/** Bare paper over the [line], with [text] written on it in the same letters. */
@Serializable
@SerialName("reworded")
data class RewordedMark(val line: PrintedLine, val text: String) : Mark

@Serializable
data class Signature(val lines: List<InkLine>, val aspectRatio: Float)

/** Marks as they lie on the page after [quarterTurns]. */
@Serializable
data class PageMarks(val items: List<Mark> = emptyList(), val quarterTurns: Int = 0) {
    /** [aspectRatio] is that of the page after [turns]. */
    fun turnedTo(turns: Int, aspectRatio: Float): PageMarks {
        val steps = (turns - quarterTurns).mod(4)
        val turned = (steps - 1 downTo 0).fold(items) { marks, stepsLeft ->
            val ratio = if (stepsLeft % 2 == 0) aspectRatio else 1 / aspectRatio
            marks.map { it.turnedRight(ratio) }
        }
        return PageMarks(turned, turns.mod(4))
    }
}

/** [ratio] is width over height of the page after this turn, which is its height in widths before it. */
private fun Mark.turnedRight(ratio: Float): Mark = when (this) {
    is BrushMark -> copy(lines = lines.map { it.turnedRight(ratio) })
    is MosaicMark -> copy(lines = lines.map { it.turnedRight(ratio) })
    is EraseMark -> copy(lines = lines.map { it.turnedRight(ratio) })
    is RewordedMark -> copy(
        line = line.copy(
            frame = line.frame.turnedRight(ratio), letterSize = line.letterSize / ratio, baseline = line.baseline / ratio, room = line.room / ratio,
        ),
    )
    is PlacedMark -> placed(frame.turnedRight(ratio))
}

private fun MarkFrame.turnedRight(ratio: Float) = MarkFrame(center.turnedRight(ratio), width / ratio, height / ratio, (degrees + 90).mod(360f))

private fun InkLine.turnedRight(ratio: Float) = copy(points = points.map { it.turnedRight(ratio) }, width = width / ratio)

private fun MarkPoint.turnedRight(ratio: Float) = MarkPoint(1 - y / ratio, x / ratio)
