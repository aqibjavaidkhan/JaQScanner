package com.jaqscanner.app.feature.camera

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val cameraModule = module {
    viewModel { p -> CameraViewModel(p.get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
}
