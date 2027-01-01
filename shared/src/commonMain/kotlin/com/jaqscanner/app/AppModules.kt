package com.jaqscanner.app

import com.jaqscanner.app.data.dataModule
import com.jaqscanner.app.domain.domainModule
import com.jaqscanner.app.domain.repository.ImageStore
import com.jaqscanner.app.engine.engineModule
import com.jaqscanner.app.feature.camera.cameraModule
import com.jaqscanner.app.feature.collage.collageModule
import com.jaqscanner.app.feature.crop.cropModule
import com.jaqscanner.app.feature.documents.documentsModule
import com.jaqscanner.app.feature.enhance.enhanceModule
import com.jaqscanner.app.feature.export.exportModule
import com.jaqscanner.app.feature.importing.importModule
import com.jaqscanner.app.feature.markup.markupModule
import com.jaqscanner.app.feature.pdftools.pdfToolsModule
import com.jaqscanner.app.feature.settings.settingsModule
import com.jaqscanner.app.feature.text.textModule
import com.jaqscanner.app.feature.viewer.viewerModule
import kotlinx.coroutines.CoroutineDispatcher
import com.jaqscanner.app.domain.usecase.FinishDrafts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration

/** Starts dependency injection once per process and drops previews and exports left by the last run. */
fun startApp(platform: KoinAppDeclaration = {}) {
    val koin = startKoin {
        platform()
        modules(
            domainModule, dataModule, engineModule,
            documentsModule, cameraModule, cropModule, enhanceModule, viewerModule, markupModule, textModule, collageModule, pdfToolsModule, exportModule, settingsModule, importModule,
        )
    }.koin
    val images = koin.get<ImageStore>()
    CoroutineScope(koin.get<CoroutineDispatcher>()).launch {
        images.clearPreviews()
        images.clearExports()
        koin.get<FinishDrafts>().inBackground()
    }
}
