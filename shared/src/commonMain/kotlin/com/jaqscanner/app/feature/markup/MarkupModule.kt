package com.jaqscanner.app.feature.markup

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val markupModule = module {
    viewModel { p -> MarkupViewModel(p[0], p[2], p[1], get(), get(), get(), get(), get(), get(), get(), get(), get()) }
}
