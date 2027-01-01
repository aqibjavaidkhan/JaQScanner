package com.jaqscanner.app.engine

import com.jaqscanner.app.data.StorageRoots
import com.jaqscanner.app.domain.engine.ScanEngineException
import com.jaqscanner.app.domain.engine.TextReader
import com.jaqscanner.app.domain.model.TextArea
import com.jaqscanner.app.domain.model.TextLanguage
import com.jaqscanner.app.domain.model.TextLine
import com.jaqscanner.app.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath

/** Returning false stops the reading. */
fun interface ReadingProgress {
    fun report(percent: Int): Boolean
}

/** Blocks, and throws [ScanEngineException] on failure. The result is described in text_reader.h. */
internal expect fun readTextNatively(imagePath: String, dataFolder: String, languages: String, progress: ReadingProgress): String

/** Like "bn-BD", the preferred one first. */
internal expect fun phoneLanguageTags(): List<String>

internal class TesseractReader(private val data: LanguageData) : TextReader {
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)

    override suspend fun read(imagePath: String, languages: Set<TextLanguage>, onProgress: (percent: Int) -> Unit): List<TextLine> =
        withContext(dispatcher) {
            val folder = data.folderWith(languages)
            try {
                readTextNatively(imagePath, folder, languages.joinToString("+") { it.code }) { percent ->
                    onProgress(percent)
                    isActive
                }.lines().mapNotNull(::parseTextLine)
            } catch (e: ScanEngineException) {
                ensureActive()
                throw e
            }
        }
}

internal fun parseTextLine(line: String): TextLine? {
    val fields = line.split('\t', limit = 6)
    if (fields.size < 6) return null
    val (left, top, right, bottom) = fields.map { it.toFloatOrNull() ?: 0f }
    return TextLine(fields[5], TextArea(left, top, right, bottom), startsParagraph = fields[4] == "1")
}

/** Tesseract reads its data from files, so what is packed in the app is copied out once. */
internal class LanguageData(roots: StorageRoots, private val fs: FileSystem) {
    private val folder = roots.cache.toPath() / "tessdata"

    suspend fun folderWith(languages: Set<TextLanguage>): String {
        fs.createDirectories(folder)
        languages.forEach { language ->
            val name = "${language.code}.traineddata"
            if (fs.exists(folder / name)) return@forEach
            val unfinished = folder / "$name.part"
            val bytes = Res.readBytes("files/tessdata/$name")
            fs.write(unfinished) { write(bytes) }
            fs.atomicMove(unfinished, folder / name)
        }
        return folder.toString()
    }
}
