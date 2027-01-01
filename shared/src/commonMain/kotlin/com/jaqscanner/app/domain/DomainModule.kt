package com.jaqscanner.app.domain

import com.jaqscanner.app.domain.usecase.CopyCards
import com.jaqscanner.app.domain.usecase.CopyPages
import com.jaqscanner.app.domain.usecase.EditPage
import com.jaqscanner.app.domain.usecase.ExportDocument
import com.jaqscanner.app.domain.usecase.ExportText
import com.jaqscanner.app.domain.usecase.FinishDrafts
import com.jaqscanner.app.domain.usecase.ImportImages
import com.jaqscanner.app.domain.usecase.MakeCollage
import com.jaqscanner.app.domain.usecase.MergeDocuments
import com.jaqscanner.app.domain.usecase.PageImports
import com.jaqscanner.app.domain.usecase.ReadPageText
import com.jaqscanner.app.domain.usecase.RenderPage
import com.jaqscanner.app.domain.usecase.RenderPreview
import com.jaqscanner.app.domain.usecase.ReplacePage
import com.jaqscanner.app.domain.usecase.SaveLongImage
import com.jaqscanner.app.engine.phoneLanguageTags
import org.koin.dsl.module

val domainModule = module {
    factory { RenderPage(get(), get(), get()) }
    single { EditPage(get(), get()) }
    single { FinishDrafts(get(), get(), get()) }
    factory { ReplacePage(get()) }
    factory { RenderPreview(get(), get(), get()) }
    factory { ReadPageText(get(), get(), ::phoneLanguageTags) }
    factory { ExportText(get(), get()) }
    factory { ExportDocument(get(), get(), get(), get(), get()) }
    factory { SaveLongImage(get(), get(), get(), get()) }
    factory { ImportImages(get(), get(), get(), get(), get(), get(), get(), get()) }
    factory { CopyCards(get(), get(), get(), get(), get()) }
    factory { MakeCollage(get(), get(), get(), get(), get(), get()) }
    factory { CopyPages(get(), get(), get(), get()) }
    factory { MergeDocuments(get(), get()) }
    single { PageImports(get(), get(), get(), get(), get()) }
}
