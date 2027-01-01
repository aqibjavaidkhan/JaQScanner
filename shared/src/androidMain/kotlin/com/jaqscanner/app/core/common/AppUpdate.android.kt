package com.jaqscanner.app.core.common

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

internal actual suspend fun fetchLatestReleaseJson(url: String): String? = withContext(Dispatchers.IO) {
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10_000
        readTimeout = 10_000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "$APP_NAME-Android")
    }
    try {
        if (conn.responseCode in 200..299) {
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } else {
            null
        }
    } finally {
        conn.disconnect()
    }
}

actual fun ReleaseInfo.preferredDownloadUrl(): String = apkUrl ?: htmlUrl
