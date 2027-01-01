package com.jaqscanner.app.feature.crop

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val cropModule = module {
    viewModel { p -> CropViewModel(p[0], get(), get(), get()) }
}
