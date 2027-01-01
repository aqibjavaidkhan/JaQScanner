package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.model.ExportedFile
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.PageText
import com.jaqscanner.app.domain.repository.ImageStore
import com.jaqscanner.app.domain.repository.SettingsRepository
import com.jaqscanner.app.domain.word.wordPage
import com.jaqscanner.app.domain.word.writeWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext

enum class TextFormat(val extension: String, val mimeType: String) {
    Txt("txt", "text/plain"),
    Word("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
}

class ExportText(private val images: ImageStore, private val settings: SettingsRepository) {
    suspend operator fun invoke(title: String, pages: List<Pair<Page, PageText>>, format: TextFormat): ExportedFile = withContext(Dispatchers.IO) {
        val content = when (format) {
            TextFormat.Txt -> pages.joinToString("\n\n") { (_, text) -> text.text }.encodeToByteArray()
            TextFormat.Word -> writeWord(pages.map { (page, text) -> wordPage(page, text, settings.settings.value.pageSize) })
        }
        images.clearExports()
        val path = images.exportPath("${safeFileName(title)}.${format.extension}")
        images.write(path, content)
        ExportedFile(path, format.mimeType, images.size(path))
    }
}
