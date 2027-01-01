package com.jaqscanner.app.data

import com.jaqscanner.app.data.db.SettingDao
import com.jaqscanner.app.data.db.SettingEntity
import com.jaqscanner.app.domain.model.AppSettings
import com.jaqscanner.app.domain.model.PhotoSize
import com.jaqscanner.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking

/**
 * Blocks for its few rows on purpose: the first frame needs the saved values, and a change must be on disk
 * before the app can be killed.
 */
class RoomSettingsRepository(private val dao: SettingDao) : SettingsRepository {
    private val _settings = MutableStateFlow(load())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        if (next == _settings.value) return
        _settings.value = next
        val rows = mapOf(
            "defaultFilter" to next.defaultFilter.name,
            "pageSize" to next.pageSize.name,
            "quality" to next.quality.name,
            "autoCrop" to next.autoCrop.toString(),
            "gridLayout" to next.gridLayout.toString(),
            "sort" to next.sort.name,
            "autoCapture" to next.autoCapture.toString(),
            "cameraGrid" to next.cameraGrid.toString(),
            "photoSize" to next.photoSize?.toString().orEmpty(),
            "borderHabit" to next.borderHabit.name,
            "textLanguages" to next.textLanguages.asNames(),
            "seenGuides" to next.seenGuides.asNames(),
            "recentShareApps" to next.recentShareApps.joinToString(" "),
        ).map { (key, value) -> SettingEntity(key, value) }
        runBlocking { dao.put(rows) }
    }

    private fun load(): AppSettings {
        val saved = runBlocking { dao.all() }.associate { it.key to it.value }
        val base = AppSettings()
        return AppSettings(
            defaultFilter = saved["defaultFilter"].asEnum(base.defaultFilter),
            pageSize = saved["pageSize"].asEnum(base.pageSize),
            quality = saved["quality"].asEnum(base.quality),
            autoCrop = saved["autoCrop"].asBoolean(base.autoCrop),
            gridLayout = saved["gridLayout"].asBoolean(base.gridLayout),
            sort = saved["sort"].asEnum(base.sort),
            autoCapture = saved["autoCapture"].asBoolean(base.autoCapture),
            cameraGrid = saved["cameraGrid"].asBoolean(base.cameraGrid),
            photoSize = saved["photoSize"]?.let(PhotoSize::parse),
            borderHabit = saved["borderHabit"].asEnum(base.borderHabit),
            textLanguages = saved["textLanguages"].asEnums(),
            seenGuides = saved["seenGuides"].asEnums(),
            recentShareApps = saved["recentShareApps"].orEmpty().split(' ').filter(String::isNotEmpty),
        )
    }
}

private fun String?.asBoolean(default: Boolean): Boolean = this?.toBooleanStrictOrNull() ?: default

private fun Set<Enum<*>>.asNames(): String = joinToString(" ") { it.name }

private inline fun <reified T : Enum<T>> String?.asEnums(): Set<T> {
    val names = orEmpty().split(' ')
    return enumValues<T>().filter { it.name in names }.toSet()
}

private inline fun <reified T : Enum<T>> String?.asEnum(default: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: default
