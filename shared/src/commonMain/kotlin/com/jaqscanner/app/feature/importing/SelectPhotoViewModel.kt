package com.jaqscanner.app.feature.importing

import androidx.lifecycle.viewModelScope
import com.jaqscanner.app.core.common.MviViewModel
import com.jaqscanner.app.domain.repository.PhotoAlbum
import com.jaqscanner.app.domain.repository.PhotoLibrary
import kotlinx.coroutines.launch

data class SelectPhotoState(
    val loaded: Boolean = false,
    val albums: List<PhotoAlbum> = emptyList(),
    val albumId: String? = null,
    val selection: List<String> = emptyList(),
) {
    val album: PhotoAlbum? get() = albums.firstOrNull { it.id == albumId } ?: albums.firstOrNull()
}

sealed interface SelectPhotoEvent {
    data object Refresh : SelectPhotoEvent
    data class AlbumsLoaded(val albums: List<PhotoAlbum>) : SelectPhotoEvent
    data class AlbumChosen(val id: String) : SelectPhotoEvent
    data class PhotoToggled(val photo: String) : SelectPhotoEvent
    data class PhotosSwept(val photos: List<String>, val selected: Boolean) : SelectPhotoEvent
}

internal fun reduceSelectPhoto(state: SelectPhotoState, event: SelectPhotoEvent): SelectPhotoState = when (event) {
    SelectPhotoEvent.Refresh -> state
    is SelectPhotoEvent.AlbumsLoaded -> {
        val available = event.albums.firstOrNull()?.photos.orEmpty().toSet()
        state.copy(loaded = true, albums = event.albums, selection = state.selection.filter { it in available })
    }
    is SelectPhotoEvent.AlbumChosen -> state.copy(albumId = event.id)
    is SelectPhotoEvent.PhotoToggled ->
        state.copy(selection = if (event.photo in state.selection) state.selection - event.photo else state.selection + event.photo)
    is SelectPhotoEvent.PhotosSwept -> state.copy(
        selection = if (event.selected) (state.selection + event.photos).distinct() else state.selection - event.photos.toSet(),
    )
}

class SelectPhotoViewModel(private val library: PhotoLibrary) :
    MviViewModel<SelectPhotoState, SelectPhotoEvent, Nothing>(SelectPhotoState(), ::reduceSelectPhoto) {

    override fun handle(event: SelectPhotoEvent) {
        if (event == SelectPhotoEvent.Refresh) viewModelScope.launch { send(SelectPhotoEvent.AlbumsLoaded(library.albums())) }
    }
}
