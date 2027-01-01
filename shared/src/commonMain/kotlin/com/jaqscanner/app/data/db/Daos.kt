package com.jaqscanner.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

private const val DOCUMENTS = """
    SELECT d.id, d.title, d.folder_id, d.created_at, d.updated_at,
        (SELECT COUNT(*) FROM page p WHERE p.document_id = d.id) AS page_count,
        (SELECT p.thumbnail_file FROM page p WHERE p.document_id = d.id ORDER BY p.position LIMIT 1) AS cover_file,
        (SELECT GROUP_CONCAT(t.tag, char(31)) FROM document_tag t WHERE t.document_id = d.id) AS tags
    FROM document d
"""

@Dao
interface DocumentDao {
    @Query(DOCUMENTS)
    fun observeDocuments(): Flow<List<DocumentSummary>>

    @Query("$DOCUMENTS WHERE d.id = :id")
    fun observeDocument(id: String): Flow<DocumentSummary?>

    @Query("$DOCUMENTS WHERE d.id = :id")
    suspend fun document(id: String): DocumentSummary?

    @Insert
    suspend fun insertDocument(document: DocumentEntity)

    @Query("UPDATE document SET title = :title, updated_at = :now WHERE id = :id")
    suspend fun rename(id: String, title: String, now: Long)

    @Query("UPDATE document SET folder_id = :folderId WHERE id IN (:ids)")
    suspend fun move(ids: List<String>, folderId: String?)

    @Query("UPDATE document SET updated_at = :now WHERE id = :id")
    suspend fun touch(id: String, now: Long)

    @Query("DELETE FROM document WHERE id = :id")
    suspend fun deleteDocumentRow(id: String)

    @Query("DELETE FROM document_tag WHERE document_id = :documentId")
    suspend fun deleteTags(documentId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<DocumentTagEntity>)

    @Query("SELECT * FROM page WHERE document_id = :documentId ORDER BY position")
    fun observePages(documentId: String): Flow<List<PageEntity>>

    @Query("SELECT * FROM page WHERE document_id = :documentId ORDER BY position")
    suspend fun pages(documentId: String): List<PageEntity>

    @Query("SELECT * FROM page WHERE id = :id")
    suspend fun page(id: String): PageEntity?

    @Query("SELECT * FROM page WHERE processed_file = original_file")
    suspend fun drafts(): List<PageEntity>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM page WHERE document_id = :documentId")
    suspend fun nextPosition(documentId: String): Int

    @Insert
    suspend fun insertPage(page: PageEntity)

    @Update
    suspend fun updatePageRow(page: PageEntity)

    @Query("UPDATE page SET position = :position WHERE id = :id")
    suspend fun setPosition(id: String, position: Int)

    @Query("DELETE FROM page WHERE id = :id")
    suspend fun deletePageRow(id: String)

    @Query("SELECT * FROM document")
    suspend fun allDocuments(): List<DocumentEntity>

    @Query("SELECT * FROM document_tag")
    suspend fun allTags(): List<DocumentTagEntity>

    @Query("SELECT * FROM page")
    suspend fun allPages(): List<PageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDocuments(documents: List<DocumentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTags(tags: List<DocumentTagEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPages(pages: List<PageEntity>)

    @Query("DELETE FROM page WHERE document_id = :documentId")
    suspend fun deletePagesOf(documentId: String)

    @Transaction
    suspend fun replaceTags(documentId: String, tags: List<String>) {
        deleteTags(documentId)
        insertTags(tags.map { DocumentTagEntity(documentId, it) })
    }

    @Transaction
    suspend fun deleteDocuments(ids: Set<String>) {
        ids.forEach {
            deletePagesOf(it)
            deleteTags(it)
            deleteDocumentRow(it)
        }
    }

    /** Adds the page after the last one, whatever position it carries. */
    @Transaction
    suspend fun appendPage(page: PageEntity, now: Long) {
        insertPage(page.copy(position = nextPosition(page.documentId)))
        touch(page.documentId, now)
    }

    /** Stores a new rendering and edits. Position and original never change here. Returns the row it replaced. */
    @Transaction
    suspend fun updatePage(page: PageEntity, now: Long): PageEntity? {
        val old = page(page.id) ?: return null
        updatePageRow(page.copy(documentId = old.documentId, position = old.position, originalFile = old.originalFile))
        touch(old.documentId, now)
        return old
    }

    @Transaction
    suspend fun reorderPages(documentId: String, orderedIds: List<String>, now: Long) {
        orderedIds.forEachIndexed { i, id -> setPosition(id, i) }
        touch(documentId, now)
    }

    /** Returns the removed row, so that its files can go too. */
    @Transaction
    suspend fun deletePage(id: String, now: Long): PageEntity? {
        val old = page(id) ?: return null
        deletePageRow(id)
        touch(old.documentId, now)
        return old
    }
}

@Dao
interface FolderDao {
    @Query(
        """
        SELECT f.id, f.name, f.created_at,
            (SELECT COUNT(*) FROM document d WHERE d.folder_id = f.id) AS document_count
        FROM folder f ORDER BY f.name COLLATE NOCASE
        """,
    )
    fun observeFolders(): Flow<List<FolderSummary>>

    @Query("SELECT * FROM folder")
    suspend fun allFolders(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<FolderEntity>)

    @Insert
    suspend fun insert(folder: FolderEntity)

    @Query("UPDATE folder SET name = :name WHERE id = :id")
    suspend fun rename(id: String, name: String)

    @Query("UPDATE document SET folder_id = NULL WHERE folder_id = :id")
    suspend fun releaseDocuments(id: String)

    @Query("DELETE FROM folder WHERE id = :id")
    suspend fun deleteRow(id: String)

    @Transaction
    suspend fun delete(id: String) {
        releaseDocuments(id)
        deleteRow(id)
    }
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM setting")
    suspend fun all(): List<SettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(settings: List<SettingEntity>)
}
