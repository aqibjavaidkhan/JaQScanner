package com.jaqscanner.app.domain.usecase

import com.jaqscanner.app.domain.repository.DocumentRepository

/** Copies the pages of several documents into a new one, in the given order. */
class MergeDocuments(private val documents: DocumentRepository, private val copyPages: CopyPages) {
    suspend operator fun invoke(documentIds: List<String>, folderId: String?, keepOriginals: Boolean): String {
        val sources = documentIds.mapNotNull { documents.document(it) }
        val merged = copyPages(sources.flatMap { documents.pages(it.id) }, folderId, sources.flatMap { it.tags })
        if (!keepOriginals) documents.delete(sources.mapTo(mutableSetOf()) { it.id })
        return merged
    }
}
