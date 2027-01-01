package com.jaqscanner.app.data

import com.jaqscanner.app.data.db.SettingDao
import com.jaqscanner.app.data.db.SettingEntity
import com.jaqscanner.app.domain.model.Signature
import com.jaqscanner.app.domain.repository.SignatureRepository

private const val SIGNATURES = "signatures"

class RoomSignatureRepository(private val dao: SettingDao) : SignatureRepository {
    override suspend fun all(): List<Signature> = dao.all().firstOrNull { it.key == SIGNATURES }?.let { decodeOrNull<List<Signature>>(it.value) }.orEmpty()

    override suspend fun store(signatures: List<Signature>) = dao.put(listOf(SettingEntity(SIGNATURES, marksJson.encodeToString(signatures))))
}
