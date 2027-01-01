package com.jaqscanner.app.feature.pdftools

import androidx.lifecycle.viewModelScope
import com.jaqscanner.app.core.common.MviViewModel
import com.jaqscanner.app.core.common.attempt
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.usecase.CopyPages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExtractState(val pages: List<Page> = emptyList(), val chosen: Set<String> = emptySet(), val working: Boolean = false)

sealed interface ExtractEvent {
    data class PagesLoaded(val pages: List<Page>) : ExtractEvent
    data class PageToggled(val pageId: String) : ExtractEvent
    data object Extract : ExtractEvent
    data object ExtractFailed : ExtractEvent
}

sealed interface ExtractEffect {
    data class Extracted(val documentId: String) : ExtractEffect
    data class Message(val text: String) : ExtractEffect
}

internal fun reduceExtract(state: ExtractState, event: ExtractEvent): ExtractState = when (event) {
    is ExtractEvent.PagesLoaded -> state.copy(pages = event.pages)
    is ExtractEvent.PageToggled -> state.copy(chosen = if (event.pageId in state.chosen) state.chosen - event.pageId else state.chosen + event.pageId)
    ExtractEvent.Extract -> state.copy(working = true)
    ExtractEvent.ExtractFailed -> state.copy(working = false)
}

class ExtractViewModel(
    private val documentId: String,
    private val documents: DocumentRepository,
    private val copyPages: CopyPages,
) : MviViewModel<ExtractState, ExtractEvent, ExtractEffect>(ExtractState(), ::reduceExtract) {
    init {
        viewModelScope.launch { send(ExtractEvent.PagesLoaded(documents.pages(documentId))) }
    }

    override fun handle(event: ExtractEvent) {
        if (event !is ExtractEvent.Extract) return
        val pages = current.run { pages.filter { it.id in chosen } }
        viewModelScope.launch {
            attempt({
                val folderId = documents.document(documentId)?.folderId
                emit(ExtractEffect.Extracted(withContext(Dispatchers.Default) { copyPages(pages, folderId) }))
            }) {
                send(ExtractEvent.ExtractFailed)
                emit(ExtractEffect.Message("The pages could not be copied. Check free storage and try again."))
            }
        }
    }
}
