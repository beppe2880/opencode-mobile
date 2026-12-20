package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

/** Lives in Caches: the system may purge it, and history is then fetched from the server again. */
internal fun cacheDatabase(): CacheDatabaseHolder {
    val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
    val path = "$caches/${CacheDatabase.FILE_NAME}"
    return CacheDatabaseHolder(path) {
        Room.databaseBuilder<CacheDatabase>(name = path)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
    }
}

internal actual fun cacheMigrations(): Array<Migration> = arrayOf(
    object : Migration(3, 4) {
        override fun migrate(connection: SQLiteConnection) = connection.execSQL(CREATE_MEDIA_FILE_TABLE)
    },
    object : Migration(4, 5) {
        override fun migrate(connection: SQLiteConnection) = connection.execSQL(ADD_SESSION_SYNC_UPDATED_AT)
    },
    object : Migration(5, 6) {
        override fun migrate(connection: SQLiteConnection) = CREATE_SESSION_TABLES.forEach { connection.execSQL(it) }
    },
    object : Migration(6, 7) {
        override fun migrate(connection: SQLiteConnection) = connection.execSQL(CREATE_FOLDER_LISTING_TABLE)
    },
)
