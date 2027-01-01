package com.jaqscanner.app.domain.engine

import com.jaqscanner.app.domain.model.TextLanguage
import com.jaqscanner.app.domain.model.TextLine

/** Reads the text in an image, on the device. */
interface TextReader {
    suspend fun read(imagePath: String, languages: Set<TextLanguage>, onProgress: (percent: Int) -> Unit): List<TextLine>
}
