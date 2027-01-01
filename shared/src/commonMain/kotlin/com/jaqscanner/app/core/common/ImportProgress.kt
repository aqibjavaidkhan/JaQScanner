package com.jaqscanner.app.core.common

data class ImportProgress(val done: Int, val total: Int) {
    val finished: Boolean get() = done == total
}

internal fun importFailure(failed: Int, total: Int): String = when {
    total == 1 -> "That file could not be read"
    failed == total -> "None of the pages could be read"
    else -> "$failed of $total pages could not be read"
}
