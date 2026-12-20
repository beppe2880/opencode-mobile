package io.github.beppe2880.opencodemobile.core.data.cache

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.execSQL

/** Uses the framework SQLite, as before the database code became multiplatform. */
internal fun cacheDatabase(context: Context): CacheDatabaseHolder {
    val path = context.getDatabasePath(CacheDatabase.FILE_NAME).absolutePath
    return CacheDatabaseHolder(path) { Room.databaseBuilder<CacheDatabase>(context, path) }
}

// Without a driver Room migrates through SupportSQLiteDatabase; with one, through the connection.
internal actual fun cacheMigrations(): Array<Migration> = arrayOf(
    object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(CREATE_MEDIA_FILE_TABLE)
        override fun migrate(connection: SQLiteConnection) = connection.execSQL(CREATE_MEDIA_FILE_TABLE)
    },
    object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(ADD_SESSION_SYNC_UPDATED_AT)
        override fun migrate(connection: SQLiteConnection) = connection.execSQL(ADD_SESSION_SYNC_UPDATED_AT)
    },
    object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) = CREATE_SESSION_TABLES.forEach(db::execSQL)
        override fun migrate(connection: SQLiteConnection) = CREATE_SESSION_TABLES.forEach { connection.execSQL(it) }
    },
    object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL(CREATE_FOLDER_LISTING_TABLE)
        override fun migrate(connection: SQLiteConnection) = connection.execSQL(CREATE_FOLDER_LISTING_TABLE)
    },
)
