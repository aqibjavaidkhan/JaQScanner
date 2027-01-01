package com.jaqscanner.app.feature.text

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val textModule = module {
    viewModel { p -> TextViewModel(p.get(), p.get(), get(), get(), get(), get(), get()) }
}
