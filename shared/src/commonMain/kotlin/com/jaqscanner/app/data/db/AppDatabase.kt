package com.jaqscanner.app.data.db

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher

const val DATABASE_FILE = "scanner.db"

@Database(
    entities = [
        FolderEntity::class, DocumentEntity::class, DocumentTagEntity::class, PageEntity::class, SettingEntity::class,
    ],
    version = 1,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun folderDao(): FolderDao
    abstract fun settingDao(): SettingDao
}

// Room generates the actual objects.
@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** Ships its own SQLite, so Android and iOS run the same version. */
fun RoomDatabase.Builder<AppDatabase>.open(io: CoroutineDispatcher): AppDatabase =
    setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(io).build()
