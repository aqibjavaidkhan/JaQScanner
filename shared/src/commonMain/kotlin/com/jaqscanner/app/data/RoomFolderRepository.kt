package com.jaqscanner.app.data

import com.jaqscanner.app.data.db.FolderDao
import com.jaqscanner.app.data.db.FolderEntity
import com.jaqscanner.app.domain.model.Folder
import com.jaqscanner.app.domain.repository.AppClock
import com.jaqscanner.app.domain.repository.FolderRepository
import com.jaqscanner.app.domain.repository.IdGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomFolderRepository(
    private val dao: FolderDao,
    private val ids: IdGenerator,
    private val clock: AppClock,
) : FolderRepository {
    override fun observeFolders(): Flow<List<Folder>> = dao.observeFolders().map { rows ->
        rows.map { Folder(it.id, it.name, it.createdAt, it.documentCount) }
    }

    override suspend fun create(name: String): String =
        ids.newId().also { dao.insert(FolderEntity(it, name, clock.now())) }

    override suspend fun rename(id: String, name: String) = dao.rename(id, name)

    override suspend fun delete(id: String) = dao.delete(id)
}
