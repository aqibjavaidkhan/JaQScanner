package com.jaqscanner.app.core.common

import kotlin.coroutines.cancellation.CancellationException

/** Lets a cancellation pass, which a plain catch of every exception would swallow. */
inline fun <T> attempt(work: () -> T, onFailure: () -> T): T = try {
    work()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    onFailure()
}
