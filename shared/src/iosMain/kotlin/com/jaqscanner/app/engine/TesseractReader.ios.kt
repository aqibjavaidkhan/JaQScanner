package com.jaqscanner.app.engine

import com.jaqscanner.app.domain.engine.ScanEngineException
import com.jaqscanner.app.engine.core.scanner_free_text
import com.jaqscanner.app.engine.core.scanner_read_text
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages

@OptIn(ExperimentalForeignApi::class)
internal actual fun readTextNatively(imagePath: String, dataFolder: String, languages: String, progress: ReadingProgress): String = memScoped {
    val error = allocArray<ByteVar>(ERROR_SIZE)
    val text = alloc<CPointerVar<ByteVar>>()
    text.value = null
    val context = StableRef.create(progress)
    try {
        val report = staticCFunction { self: COpaquePointer?, percent: Int ->
            if (self!!.asStableRef<ReadingProgress>().get().report(percent)) 1 else 0
        }
        if (scanner_read_text(imagePath, dataFolder, languages, report, context.asCPointer(), text.ptr, error, ERROR_SIZE) == 0) {
            throw ScanEngineException(error.toKString())
        }
        text.value?.toKString().orEmpty()
    } finally {
        scanner_free_text(text.value)
        context.dispose()
    }
}

internal actual fun phoneLanguageTags(): List<String> = NSLocale.preferredLanguages.filterIsInstance<String>()
