package com.jaqscanner.app.data

import androidx.room3.RoomDatabase
import com.jaqscanner.app.core.common.formatNewDocumentTitle
import com.jaqscanner.app.core.ui.MakeMarkFills
import com.jaqscanner.app.core.ui.MatchLetters
import com.jaqscanner.app.data.db.AppDatabase
import com.jaqscanner.app.data.db.open
import com.jaqscanner.app.domain.engine.MarkPainter
import com.jaqscanner.app.domain.engine.SheetPainter
import com.jaqscanner.app.domain.repository.AppClock
import com.jaqscanner.app.domain.repository.DocumentRepository
import com.jaqscanner.app.domain.repository.FolderRepository
import com.jaqscanner.app.domain.repository.IdGenerator
import com.jaqscanner.app.domain.repository.ImageStore
import com.jaqscanner.app.domain.repository.SettingsRepository
import com.jaqscanner.app.domain.repository.SignatureRepository
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import okio.FileSystem
import okio.SYSTEM
import org.koin.core.module.Module
import org.koin.dsl.module

expect val platformDataModule: Module

@OptIn(ExperimentalUuidApi::class)
internal object UuidGenerator : IdGenerator {
    override fun newId(): String = Uuid.random().toHexString()
}

internal object SystemClock : AppClock {
    override fun now(): Long = Clock.System.now().toEpochMilliseconds()
    override fun newDocumentTitle(name: String): String = formatNewDocumentTitle(now(), name)
}

val dataModule = module {
    includes(platformDataModule)
    single<CoroutineDispatcher> { Dispatchers.IO }
    single<IdGenerator> { UuidGenerator }
    single<AppClock> { SystemClock }
    single { get<RoomDatabase.Builder<AppDatabase>>().open(get()) }
    single { get<AppDatabase>().documentDao() }
    single { get<AppDatabase>().folderDao() }
    single { get<AppDatabase>().settingDao() }
    single { FileImageStore(get(), FileSystem.SYSTEM, get()) }
    single<ImageStore> { get<FileImageStore>() }
    single<DocumentRepository> { RoomDocumentRepository(get(), get(), get(), get(), get()) }
    single<FolderRepository> { RoomFolderRepository(get(), get(), get()) }
    single<SignatureRepository> { RoomSignatureRepository(get()) }
    single<MarkPainter> { ComposeMarkPainter(get(), get(), get(), get()) }
    single { MakeMarkFills(get(), get()) }
    single { MatchLetters(get(), get()) }
    single<SheetPainter> { ComposeSheetPainter(get(), get()) }
    single<SettingsRepository> { RoomSettingsRepository(get()) }
    single { BackupManager(get(), get(), FileSystem.SYSTEM, get(), get()) }
}
