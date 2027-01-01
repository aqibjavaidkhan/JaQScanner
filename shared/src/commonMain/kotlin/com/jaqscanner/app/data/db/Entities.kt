package com.jaqscanner.app.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(tableName = "folder")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "document", indices = [Index("folder_id", name = "document_folder")])
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    @ColumnInfo(name = "folder_id") val folderId: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "document_tag", primaryKeys = ["document_id", "tag"])
data class DocumentTagEntity(
    @ColumnInfo(name = "document_id") val documentId: String,
    val tag: String,
)

/** File columns hold paths relative to the storage root: iOS moves the app container between updates. */
@Entity(tableName = "page", indices = [Index("document_id", "position", name = "page_document")])
data class PageEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "document_id") val documentId: String,
    val position: Int,
    @ColumnInfo(name = "original_file") val originalFile: String,
    @ColumnInfo(name = "processed_file") val processedFile: String,
    @ColumnInfo(name = "thumbnail_file") val thumbnailFile: String,
    val width: Int,
    val height: Int,
    val quad: String,
    @ColumnInfo(name = "quarter_turns") val quarterTurns: Int,
    val filter: String,
    val brightness: Int,
    val contrast: Int,
    @ColumnInfo(defaultValue = "") val marks: String = "",
    @ColumnInfo(defaultValue = "") val title: String = "",
    @ColumnInfo(defaultValue = "") val note: String = "",
    @ColumnInfo(defaultValue = "0") val details: Int = 0,
    @ColumnInfo(defaultValue = "") val text: String = "",
)

@Entity(tableName = "setting")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String,
)

/** A document with what the list shows about it. [tags] are joined with char 31. */
data class DocumentSummary(
    val id: String,
    val title: String,
    @ColumnInfo(name = "folder_id") val folderId: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "page_count") val pageCount: Int,
    @ColumnInfo(name = "cover_file") val coverFile: String?,
    val tags: String?,
)

data class FolderSummary(
    val id: String,
    val name: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "document_count") val documentCount: Int,
)
