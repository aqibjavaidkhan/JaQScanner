package com.jaqscanner.app.feature.collage

import androidx.lifecycle.viewModelScope
import com.jaqscanner.app.core.common.MviViewModel
import com.jaqscanner.app.core.common.attempt
import com.jaqscanner.app.domain.model.CollageLayout
import com.jaqscanner.app.domain.model.Page
import com.jaqscanner.app.domain.model.PlacedImage
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.usecase.MakeCollage
import kotlinx.coroutines.launch

data class CollageState(
    val pages: List<Page> = emptyList(),
    val layout: CollageLayout = CollageLayout.TwoRows,
    val saving: Boolean = false,
) {
    val sheets: List<List<PlacedImage>> = layout.sheets(pages)
}

sealed interface CollageEvent {
    data class PagesLoaded(val pages: List<Page>) : CollageEvent
    data class LayoutChosen(val layout: CollageLayout) : CollageEvent
    data object Save : CollageEvent
    data object SavingFailed : CollageEvent
}

sealed interface CollageEffect {
    data class Saved(val documentId: String) : CollageEffect
    data class Message(val text: String) : CollageEffect
}

internal fun reduceCollage(state: CollageState, event: CollageEvent): CollageState = when (event) {
    is CollageEvent.PagesLoaded -> state.copy(pages = event.pages)
    is CollageEvent.LayoutChosen -> state.copy(layout = event.layout)
    CollageEvent.Save -> state.copy(saving = true)
    CollageEvent.SavingFailed -> state.copy(saving = false)
}

class CollageViewModel(
    private val documentId: String,
    documents: DocumentRepository,
    private val makeCollage: MakeCollage,
) : MviViewModel<CollageState, CollageEvent, CollageEffect>(CollageState(), ::reduceCollage) {
    init {
        viewModelScope.launch { send(CollageEvent.PagesLoaded(documents.pages(documentId))) }
    }

    override fun handle(event: CollageEvent) {
        if (event !is CollageEvent.Save) return
        viewModelScope.launch {
            val collage = attempt({
                makeCollage(documentId, current.layout)
            }) {
                null
            }
            if (collage != null) {
                emit(CollageEffect.Saved(collage))
            } else {
                send(CollageEvent.SavingFailed)
                emit(CollageEffect.Message("The collage could not be saved. Check free storage and try again."))
            }
        }
    }
}
