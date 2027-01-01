package com.jaqscanner.app.domain.model

import kotlinx.serialization.Serializable

/** Languages text can be read in. [code] names the file of its data. */
enum class TextLanguage(val code: String, val tag: String, val label: String) {
    English("eng", "en", "English"),
    Bangla("ben", "bn", "Bangla"),
    Arabic("ara", "ar", "Arabic"),
    Chinese("chi_sim", "zh", "Chinese (Simplified)"),
    French("fra", "fr", "French"),
    German("deu", "de", "German"),
    Hindi("hin", "hi", "Hindi"),
    Indonesian("ind", "id", "Indonesian"),
    Italian("ita", "it", "Italian"),
    Japanese("jpn", "ja", "Japanese"),
    Korean("kor", "ko", "Korean"),
    Marathi("mar", "mr", "Marathi"),
    Persian("fas", "fa", "Persian"),
    Portuguese("por", "pt", "Portuguese"),
    Russian("rus", "ru", "Russian"),
    Spanish("spa", "es", "Spanish"),
    Tamil("tam", "ta", "Tamil"),
    Telugu("tel", "te", "Telugu"),
    Thai("tha", "th", "Thai"),
    Turkish("tur", "tr", "Turkish"),
    Urdu("urd", "ur", "Urdu"),
    Vietnamese("vie", "vi", "Vietnamese");

    companion object {
        /** Reading in every language at once would be slow and mix up letters, so it goes by what the phone is set to. */
        fun automatic(phoneLanguageTags: List<String>): Set<TextLanguage> {
            val ofPhone = phoneLanguageTags.mapNotNull { tag -> entries.find { it.tag == tag.substringBefore('-') } }
            val languages = ofPhone.toSet() + English
            return if (languages.size > 1) languages else setOf(English, Bangla)
        }
    }
}

/** A rectangle in normalised image space. */
@Serializable
data class TextArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    /** Where the area is after its image was turned clockwise. */
    fun turned(quarterTurns: Int): TextArea {
        var area = this
        repeat(quarterTurns.mod(4)) { area = area.run { TextArea(1f - bottom, left, 1f - top, right) } }
        return area
    }

    /** The same area with room around it, for a finger. */
    fun grown(byX: Float, byY: Float) = TextArea(left - byX, top - byY, right + byX, bottom + byY)

    fun distanceTo(y: Float): Float = maxOf(top - y, y - bottom, 0f)

    operator fun contains(point: NormPoint) = point.x in left..right && point.y in top..bottom
}

data class TextLine(val text: String, val area: TextArea, val startsParagraph: Boolean)

/** Where on the page the characters from [start] until [end] were read. */
@Serializable
data class TextSpot(val start: Int, val end: Int, val area: TextArea)

@Serializable
data class PageText(val text: String, val spots: List<TextSpot> = emptyList()) {
    fun spotAt(position: Int): TextSpot? = spots.firstOrNull { position in it.start..it.end }

    fun turned(quarterTurns: Int) = copy(spots = spots.map { it.copy(area = it.area.turned(quarterTurns)) })

    /** Takes over changed text and moves the spots along with what is left of theirs. */
    fun edited(newText: String): PageText {
        val same = text.commonPrefixWith(newText).length
        val changedUntil = text.length - text.substring(same).commonSuffixWith(newText.substring(same)).length
        fun moved(position: Int) = when {
            position <= same -> position
            position >= changedUntil -> position + newText.length - text.length
            else -> same
        }
        return PageText(newText, spots.map { it.copy(start = moved(it.start), end = moved(it.end)) }.filter { it.start < it.end })
    }

    companion object {
        /** Lines of one paragraph run on; each paragraph starts on a line of its own. */
        fun of(lines: List<TextLine>): PageText {
            val text = StringBuilder()
            val spots = lines.map { line ->
                if (text.isNotEmpty()) {
                    if (line.startsParagraph) text.append('\n')
                    else if (!(text.last().isWrittenWithoutSpaces() && line.text.first().isWrittenWithoutSpaces())) text.append(' ')
                }
                val start = text.length
                text.append(line.text)
                TextSpot(start, text.length, line.area)
            }
            return PageText(text.toString(), spots)
        }
    }
}

/** Thai, Chinese and Japanese, where a line can end in the middle of a word. */
private fun Char.isWrittenWithoutSpaces() = this in '\u0E00'..'\u0E7F' || this in '\u3000'..'\u30FF' || this in '\u4E00'..'\u9FFF' || this in '\uFF00'..'\uFFEF'
