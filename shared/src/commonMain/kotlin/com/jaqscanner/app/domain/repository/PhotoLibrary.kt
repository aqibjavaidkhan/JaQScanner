package com.jaqscanner.app.domain.repository

/** [photos] are addresses that both the image loader and [ImageImporter] can read, newest first. */
data class PhotoAlbum(val id: String, val name: String, val photos: List<String>)

interface PhotoLibrary {
    /** The first album holds every photo. */
    suspend fun albums(): List<PhotoAlbum>
}

const val ALL_PHOTOS = "All Photos"
