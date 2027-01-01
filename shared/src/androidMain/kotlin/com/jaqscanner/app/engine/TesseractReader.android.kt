package com.jaqscanner.app.engine

import android.os.LocaleList
import com.jaqscanner.app.domain.engine.ScanEngineException
import com.jaqscanner.app.engine.nativelib.NativeScanCore

internal actual fun readTextNatively(imagePath: String, dataFolder: String, languages: String, progress: ReadingProgress): String = try {
    NativeScanCore.readText(imagePath, dataFolder, languages, progress).decodeToString()
} catch (e: RuntimeException) {
    throw ScanEngineException(e.message ?: "The text could not be read")
}

internal actual fun phoneLanguageTags(): List<String> = LocaleList.getDefault().toLanguageTags().split(',')
