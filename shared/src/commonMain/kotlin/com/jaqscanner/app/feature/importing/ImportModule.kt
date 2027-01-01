package com.jaqscanner.app.feature.importing

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val importModule = module {
    viewModel { SelectPhotoViewModel(get()) }
}
