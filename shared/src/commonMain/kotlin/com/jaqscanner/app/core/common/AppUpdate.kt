package com.jaqscanner.app.core.common

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ReleaseInfo(
    val version: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String?,
    val ipaUrl: String?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

internal expect suspend fun fetchLatestReleaseJson(url: String): String?

/** Returns the direct installer URL for the current platform, or the release page URL. */
expect fun ReleaseInfo.preferredDownloadUrl(): String

private val releaseJson = Json { ignoreUnknownKeys = true }

/** Checks GitHub Releases API for a newer version than [currentVersion]. */
suspend fun checkForAppUpdate(currentVersion: String): UpdateCheckResult {
    if (GITHUB_REPO.startsWith("OWNER/")) {
        return UpdateCheckResult.Failed("Repository link will activate once published on GitHub.")
    }
    val raw = try {
        fetchLatestReleaseJson(RELEASES_API_URL)
    } catch (_: Throwable) {
        null
    } ?: return UpdateCheckResult.Failed("Couldn't reach GitHub. Check your internet connection and try again.")

    return try {
        val obj = releaseJson.parseToJsonElement(raw).jsonObject
        val tag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty().removePrefix("v").trim()
        val htmlUrl = obj["html_url"]?.jsonPrimitive?.content ?: RELEASES_URL
        val notes = obj["body"]?.jsonPrimitive?.content.orEmpty().trim()
        val assets = obj["assets"]?.jsonArray.orEmpty()
        var apkUrl: String? = null
        var ipaUrl: String? = null
        for (item in assets) {
            val asset = item.jsonObject
            val name = asset["name"]?.jsonPrimitive?.content.orEmpty().lowercase()
            val url = asset["browser_download_url"]?.jsonPrimitive?.content ?: continue
            if (name.endsWith(".apk") && apkUrl == null) apkUrl = url
            if (name.endsWith(".ipa") && ipaUrl == null) ipaUrl = url
        }
        if (tag.isNotBlank() && isNewerVersion(latest = tag, current = currentVersion)) {
            UpdateCheckResult.UpdateAvailable(ReleaseInfo(tag, notes, htmlUrl, apkUrl, ipaUrl))
        } else {
            UpdateCheckResult.UpToDate(currentVersion)
        }
    } catch (_: Throwable) {
        UpdateCheckResult.Failed("Couldn't read update details. Try opening GitHub Releases directly.")
    }
}

/** Returns true when dotted numeric [latest] is strictly greater than [current]. */
internal fun isNewerVersion(latest: String, current: String): Boolean {
    val l = latest.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    val c = current.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    val count = maxOf(l.size, c.size)
    for (i in 0 until count) {
        val lv = l.getOrElse(i) { 0 }
        val cv = c.getOrElse(i) { 0 }
        if (lv != cv) return lv > cv
    }
    return false
}
