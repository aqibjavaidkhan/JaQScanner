package com.jaqscanner.app.domain.word

import kotlin.math.roundToInt

private const val XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
private const val MAIN = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
private const val RELATIONS = "http://schemas.openxmlformats.org/package/2006/relationships"
private const val DOCUMENT_RELATIONS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val WORD_TYPES = "application/vnd.openxmlformats-officedocument.wordprocessingml"

private const val CONTENT_TYPES = XML + """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
    """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
    """<Default Extension="xml" ContentType="application/xml"/>""" +
    """<Override PartName="/word/document.xml" ContentType="$WORD_TYPES.document.main+xml"/>""" +
    """<Override PartName="/word/styles.xml" ContentType="$WORD_TYPES.styles+xml"/></Types>"""

private const val PACKAGE_RELATIONS = XML + """<Relationships xmlns="$RELATIONS">""" +
    """<Relationship Id="rId1" Type="$DOCUMENT_RELATIONS/officeDocument" Target="word/document.xml"/></Relationships>"""

private const val STYLE_RELATIONS = XML + """<Relationships xmlns="$RELATIONS">""" +
    """<Relationship Id="rId1" Type="$DOCUMENT_RELATIONS/styles" Target="styles.xml"/></Relationships>"""

private val RightToLeftLetters = '\u0590'..'\u08FF'

/** Word takes the "cs" font, size and language for Bangla, and the others for English. */
private const val STYLES = XML + """<w:styles xmlns:w="$MAIN"><w:docDefaults>""" +
    """<w:rPrDefault><w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:eastAsia="Calibri" w:cs="Nirmala UI"/>""" +
    """<w:sz w:val="22"/><w:szCs w:val="22"/><w:lang w:val="en-US" w:bidi="bn-BD"/></w:rPr></w:rPrDefault>""" +
    """<w:pPrDefault><w:pPr><w:spacing w:after="160" w:line="259" w:lineRule="auto"/></w:pPr></w:pPrDefault></w:docDefaults>""" +
    """<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style></w:styles>"""

/** A .docx file with every scanned page on a page of its own. */
fun writeWord(pages: List<WordPage>): ByteArray {
    require(pages.isNotEmpty()) { "A document needs a page" }
    val body = pages.withIndex().joinToString("") { (index, page) ->
        val layout = page.layout()
        // The layout of the last page belongs to the document, that of any other to its last paragraph.
        if (index == pages.lastIndex) page.paragraphs(closing = "") + layout else page.paragraphs(closing = layout)
    }
    return ZipWriter().apply {
        add("[Content_Types].xml", CONTENT_TYPES.encodeToByteArray())
        add("_rels/.rels", PACKAGE_RELATIONS.encodeToByteArray())
        add("word/_rels/document.xml.rels", STYLE_RELATIONS.encodeToByteArray())
        add("word/styles.xml", STYLES.encodeToByteArray())
        add("word/document.xml", """$XML<w:document xmlns:w="$MAIN"><w:body>$body</w:body></w:document>""".encodeToByteArray())
    }.finish()
}

private fun WordPage.paragraphs(closing: String) = paragraphs.withIndex().joinToString("") { (index, paragraph) ->
    val halfPoints = paragraph.sizePt * 2
    val words = text.substring(paragraph.start, paragraph.end)
    val rightToLeft = words.firstOrNull(Char::isLetter)?.let { it in RightToLeftLetters } == true
    val settings = (if (rightToLeft) "<w:bidi/>" else "") + if (index == paragraphs.lastIndex) closing else ""
    val properties = if (settings.isEmpty()) "" else "<w:pPr>$settings</w:pPr>"
    val content = escaped(words)
    val run = """<w:r><w:rPr><w:sz w:val="$halfPoints"/><w:szCs w:val="$halfPoints"/>${if (rightToLeft) "<w:rtl/>" else ""}</w:rPr><w:t xml:space="preserve">$content</w:t></w:r>"""
    "<w:p>$properties${if (content.isEmpty()) "" else run}</w:p>"
}

private fun WordPage.layout(): String {
    val orientation = if (widthPt > heightPt) """ w:orient="landscape"""" else ""
    val margin = twips(WORD_MARGIN_PT)
    return """<w:sectPr><w:pgSz w:w="${twips(widthPt)}" w:h="${twips(heightPt)}"$orientation/>""" +
        """<w:pgMar w:top="$margin" w:right="$margin" w:bottom="$margin" w:left="$margin" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr>"""
}

private fun twips(points: Float) = (points * 20).roundToInt()

private fun escaped(text: String) = buildString {
    text.forEach { char ->
        when {
            char == '&' -> append("&amp;")
            char == '<' -> append("&lt;")
            char == '>' -> append("&gt;")
            char < ' ' && char != '\t' -> Unit
            else -> append(char)
        }
    }
}
