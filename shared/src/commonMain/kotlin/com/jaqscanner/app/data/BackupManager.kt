package com.jaqscanner.app.data

import com.jaqscanner.app.core.common.APP_NAME
import com.jaqscanner.app.data.db.AppDatabase
import com.jaqscanner.app.data.db.DocumentEntity
import com.jaqscanner.app.data.db.DocumentTagEntity
import com.jaqscanner.app.data.db.FolderEntity
import com.jaqscanner.app.data.db.PageEntity
import com.jaqscanner.app.data.db.SettingEntity
import com.jaqscanner.app.domain.repository.AppClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import kotlin.time.Instant

@Serializable
data class BackupFolder(val id: String, val name: String, val createdAt: Long)

@Serializable
data class BackupDocument(
    val id: String,
    val title: String,
    val folderId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupTag(val documentId: String, val tag: String)

@Serializable
data class BackupPage(
    val id: String,
    val documentId: String,
    val position: Int,
    val originalFile: String,
    val processedFile: String,
    val thumbnailFile: String,
    val width: Int,
    val height: Int,
    val quad: String,
    val quarterTurns: Int,
    val filter: String,
    val brightness: Int,
    val contrast: Int,
    val marks: String = "",
    val title: String = "",
    val note: String = "",
    val details: Int = 0,
    val text: String = "",
)

@Serializable
data class BackupSetting(val key: String, val value: String)

@Serializable
data class BackupSnapshot(
    val formatVersion: Int = 1,
    val app: String = APP_NAME,
    val createdAt: Long,
    val folders: List<BackupFolder> = emptyList(),
    val documents: List<BackupDocument> = emptyList(),
    val tags: List<BackupTag> = emptyList(),
    val pages: List<BackupPage> = emptyList(),
    val settings: List<BackupSetting> = emptyList(),
)

data class BackupResult(
    val zipPath: String,
    val fileName: String,
    val documents: Int,
    val pages: Int,
    val folders: Int,
)

data class RestoreResult(
    val documents: Int,
    val pages: Int,
    val folders: Int,
)

private const val BACKUP_JSON_ENTRY = "backup.json"
private const val LIBRARY_PREFIX = "library/"

private val backupJson = Json { ignoreUnknownKeys = true }

internal expect suspend fun writeBackupZip(
    outputPath: String,
    jsonBytes: ByteArray,
    libraryFiles: List<Pair<String, String>>,
)

internal expect suspend fun extractBackupZip(
    zipPath: String,
    libraryRoot: String,
): ByteArray?

class BackupManager(
    private val db: AppDatabase,
    private val roots: StorageRoots,
    private val fs: FileSystem,
    private val clock: AppClock,
    private val io: CoroutineDispatcher,
) {
    suspend fun createBackup(): BackupResult = withContext(io) {
        val docDao = db.documentDao()
        val folderDao = db.folderDao()
        val settingDao = db.settingDao()

        val folders = folderDao.allFolders()
        val docs = docDao.allDocuments()
        val tags = docDao.allTags()
        val pages = docDao.allPages()
        val settings = settingDao.all()

        val now = clock.now()
        val snapshot = BackupSnapshot(
            createdAt = now,
            folders = folders.map { BackupFolder(it.id, it.name, it.createdAt) },
            documents = docs.map { BackupDocument(it.id, it.title, it.folderId, it.createdAt, it.updatedAt) },
            tags = tags.map { BackupTag(it.documentId, it.tag) },
            pages = pages.map {
                BackupPage(
                    id = it.id,
                    documentId = it.documentId,
                    position = it.position,
                    originalFile = it.originalFile,
                    processedFile = it.processedFile,
                    thumbnailFile = it.thumbnailFile,
                    width = it.width,
                    height = it.height,
                    quad = it.quad,
                    quarterTurns = it.quarterTurns,
                    filter = it.filter,
                    brightness = it.brightness,
                    contrast = it.contrast,
                    marks = it.marks,
                    title = it.title,
                    note = it.note,
                    details = it.details,
                    text = it.text,
                )
            },
            settings = settings.map { BackupSetting(it.key, it.value) },
        )

        val libraryDir = roots.files.toPath() / "library"
        val filesToPack = mutableListOf<Pair<String, String>>()
        if (fs.exists(libraryDir)) {
            collectFiles(libraryDir, libraryDir, filesToPack)
        }

        val exportDir = roots.cache.toPath() / "exports"
        fs.createDirectories(exportDir)
        val dt = Instant.fromEpochMilliseconds(now).toLocalDateTime(TimeZoneContext.System.currentTimeZone())
        val stamp = "${dt.year}-${dt.month.number.toString().padStart(2, '0')}-${dt.day.toString().padStart(2, '0')}"
        val fileName = "$APP_NAME-Backup-$stamp.zip"
        val zipPath = exportDir / fileName

        val jsonBytes = backupJson.encodeToString(BackupSnapshot.serializer(), snapshot).encodeToByteArray()
        writeBackupZip(zipPath.toString(), jsonBytes, filesToPack)

        BackupResult(
            zipPath = zipPath.toString(),
            fileName = fileName,
            documents = docs.size,
            pages = pages.size,
            folders = folders.size,
        )
    }

    suspend fun restoreBackup(zipPath: String): RestoreResult = withContext(io) {
        val libraryDir = roots.files.toPath() / "library"
        fs.createDirectories(libraryDir)

        val jsonBytes = extractBackupZip(zipPath, libraryDir.toString())
            ?: throw IllegalStateException("This file is not a valid $APP_NAME backup.")
        val snapshot = backupJson.decodeFromString(BackupSnapshot.serializer(), jsonBytes.decodeToString())

        val docDao = db.documentDao()
        val folderDao = db.folderDao()
        val settingDao = db.settingDao()

        if (snapshot.folders.isNotEmpty()) {
            folderDao.upsertFolders(snapshot.folders.map { FolderEntity(it.id, it.name, it.createdAt) })
        }
        if (snapshot.documents.isNotEmpty()) {
            docDao.upsertDocuments(snapshot.documents.map { DocumentEntity(it.id, it.title, it.folderId, it.createdAt, it.updatedAt) })
        }
        if (snapshot.tags.isNotEmpty()) {
            docDao.upsertTags(snapshot.tags.map { DocumentTagEntity(it.documentId, it.tag) })
        }
        if (snapshot.pages.isNotEmpty()) {
            docDao.upsertPages(
                snapshot.pages.map {
                    PageEntity(
                        id = it.id,
                        documentId = it.documentId,
                        position = it.position,
                        originalFile = it.originalFile,
                        processedFile = it.processedFile,
                        thumbnailFile = it.thumbnailFile,
                        width = it.width,
                        height = it.height,
                        quad = it.quad,
                        quarterTurns = it.quarterTurns,
                        filter = it.filter,
                        brightness = it.brightness,
                        contrast = it.contrast,
                        marks = it.marks,
                        title = it.title,
                        note = it.note,
                        details = it.details,
                        text = it.text,
                    )
                },
            )
        }
        if (snapshot.settings.isNotEmpty()) {
            settingDao.put(snapshot.settings.map { SettingEntity(it.key, it.value) })
        }

        RestoreResult(
            documents = snapshot.documents.size,
            pages = snapshot.pages.size,
            folders = snapshot.folders.size,
        )
    }

    private fun collectFiles(root: Path, dir: Path, out: MutableList<Pair<String, String>>) {
        for (child in fs.list(dir)) {
            val meta = fs.metadata(child)
            if (meta.isDirectory) {
                collectFiles(root, child, out)
            } else if (meta.isRegularFile) {
                val rel = child.toString().removePrefix(root.toString()).trimStart('/', '\\').replace('\\', '/')
                out += ("$LIBRARY_PREFIX$rel" to child.toString())
            }
        }
    }
}

internal const val BACKUP_JSON_NAME = BACKUP_JSON_ENTRY
internal const val BACKUP_LIB_PREFIX = LIBRARY_PREFIX
