package com.jaqscanner.app.feature.documents

import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val documentsModule = module {
    viewModel { p -> DocumentsViewModel(p.getOrNull(), get(), get(), get(), get()) }
    viewModel { p -> MergeViewModel(p[0], p.getOrNull(), get(), get()) }
}
