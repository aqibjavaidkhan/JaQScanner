package com.jaqscanner.app.engine

import com.jaqscanner.app.domain.engine.ScanEngine
import com.jaqscanner.app.domain.engine.TextReader
import okio.FileSystem
import okio.SYSTEM
import org.koin.dsl.module

expect fun createScanEngine(): ScanEngine

val engineModule = module {
    single<ScanEngine> { createScanEngine() }
    single<TextReader> { TesseractReader(LanguageData(get(), FileSystem.SYSTEM)) }
}
