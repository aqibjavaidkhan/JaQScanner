package com.jaqscanner.app.core.common

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun local(epochMillis: Long): LocalDateTime =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZoneContext.System.currentTimeZone())

private fun Int.two() = toString().padStart(2, '0')

/** For example "31 Dec 2026". */
fun formatDate(epochMillis: Long): String = local(epochMillis).run { "$day ${months[month.number - 1]} $year" }

/** For example "JaQScanner 12-31-2026 14.05"; contains nothing a file system rejects. */
fun formatNewDocumentTitle(epochMillis: Long, name: String): String =
    local(epochMillis).run { "$name ${month.number.two()}-${day.two()}-$year ${hour.two()}.${minute.two()}" }

/** For example "12/31/2026 14:05". */
fun formatDateTime(epochMillis: Long): String =
    local(epochMillis).run { "${month.number.two()}/${day.two()}/$year ${hour.two()}:${minute.two()}" }

/** For example "12/31/2026". */
fun formatNumericDate(epochMillis: Long): String = local(epochMillis).run { "${month.number.two()}/${day.two()}/$year" }

/** For narrow places, with a two-digit year. */
fun formatShortDateTime(epochMillis: Long): String =
    local(epochMillis).run { "${month.number.two()}/${day.two()}/${(year % 100).two()} ${hour.two()}:${minute.two()}" }

fun formatSize(bytes: Long): String = when {
    bytes < 1024 * 1024 -> "${(bytes / 1024).coerceAtLeast(1)} KB"
    else -> {
        val tenths = bytes * 10 / (1024 * 1024)
        "${tenths / 10}.${tenths % 10} MB"
    }
}
