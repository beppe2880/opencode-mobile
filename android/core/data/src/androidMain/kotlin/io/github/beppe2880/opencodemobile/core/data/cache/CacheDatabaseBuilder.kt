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
)
