package com.jaqscanner.app.data

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal val marksJson = Json { ignoreUnknownKeys = true }

internal inline fun <reified T> decodeOrNull(text: String): T? = try {
    marksJson.decodeFromString<T>(text)
} catch (_: SerializationException) {
    null
}
