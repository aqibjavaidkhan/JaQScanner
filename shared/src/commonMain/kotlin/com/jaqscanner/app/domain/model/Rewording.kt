package com.jaqscanner.app.domain.model

fun List<Mark>.wordingOf(line: PrintedLine): String = filterIsInstance<RewordedMark>().firstOrNull { it.line == line }?.text ?: line.text

/** Rewordings lie below all other marks, so that signatures and drawings stay in sight. */
fun List<Mark>.reworded(wordings: Map<PrintedLine, String>): List<Mark> {
    val (rewordings, others) = partition { it is RewordedMark }
    val kept = rewordings.filterNot { (it as RewordedMark).line in wordings }
    return kept + wordings.filter { (line, text) -> text != line.text }.map { (line, text) -> RewordedMark(line, text) } + others
}

/** Words that no longer fit into the line at [index] move on to the next lines of its paragraph. */
fun List<PrintedLine>.rewordedFrom(
    index: Int,
    text: String,
    wordingOf: (PrintedLine) -> String,
    fits: (PrintedLine, String) -> Boolean,
): Map<PrintedLine, String> {
    val wordings = mutableMapOf<PrintedLine, String>()
    var words = text.words()
    for (position in index..lastIndex) {
        val line = this[position]
        val next = getOrNull(position + 1)?.takeIf { !it.startsParagraph }
        val fitting = if (next == null) words.size
        else (words.size downTo 2).firstOrNull { fits(line, words.take(it).joinToString(" ")) } ?: words.size.coerceAtMost(1)
        wordings[line] = words.take(fitting).joinToString(" ")
        if (next == null || fitting == words.size) break
        words = words.drop(fitting) + wordingOf(next).words()
    }
    return wordings
}

private fun String.words() = split(' ', '\n').filter { it.isNotEmpty() }

/** Takes over what was reworded between two states of the marks on a page of this [aspectRatio]. */
fun PageText.reworded(before: List<Mark>, after: List<Mark>, aspectRatio: Float): PageText {
    val lines = (before + after).filterIsInstance<RewordedMark>().map { it.line }.distinct()
    return lines.filter { before.wordingOf(it) != after.wordingOf(it) }.fold(this) { text, line ->
        val center = NormPoint(line.frame.center.x, line.frame.center.y * aspectRatio)
        val spot = text.spots.firstOrNull { center in it.area } ?: return@fold text
        text.edited(text.text.replaceRange(spot.start, spot.end, after.wordingOf(line)))
    }
}
