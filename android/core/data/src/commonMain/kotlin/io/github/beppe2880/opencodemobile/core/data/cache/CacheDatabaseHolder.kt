package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.RoomDatabase
import androidx.room.useWriterConnection
import io.github.beppe2880.opencodemobile.core.network.logWarning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/**
 * Opens the cache database on first use. A file that cannot be opened, migrated or validated
 * (corrupt, half migrated, written by an unknown schema) is deleted with its journal files and an
 * empty cache is created: history is then fetched from the server again.
 *
 * [path] is the database file, null for an in-memory database; [builder] returns a new builder
 * for it each time.
 */
internal class CacheDatabaseHolder(
    private val path: String?,
    private val builder: () -> RoomDatabase.Builder<CacheDatabase>,
) {
    private val lock = Mutex()
    private var database: CacheDatabase? = null

    // Opening may migrate or rebuild the file: never on the caller's (possibly main) thread.
    suspend fun get(): CacheDatabase = lock.withLock { database ?: withContext(Dispatchers.IO) { open() }.also { database = it } }

    private suspend fun open(): CacheDatabase {
        val existing = CacheDatabase.build(builder())
        try {
            existing.check()
            return existing
        } catch (e: CancellationException) {
            existing.close()
            throw e
        } catch (e: Exception) {
            logWarning(TAG, "Cache database unusable, starting over: ${e::class.simpleName}")
            runCatching { existing.close() }
        }
        path?.let(::deleteDatabaseFiles)
        return CacheDatabase.build(builder()).also { fresh ->
            try {
                fresh.check()
            } catch (e: Exception) {
                runCatching { fresh.close() }
                throw e
            }
        }
    }

    /** Opening the first connection creates, migrates and validates the schema. */
    private suspend fun CacheDatabase.check() = useWriterConnection { connection ->
        connection.usePrepared("SELECT COUNT(*) FROM session_sync") { it.step() }
    }

    private companion object {
        const val TAG = "CacheDatabase"
    }
}

/**
 * Runs a cache operation. The cache is disposable, so a failure (an unreadable row, a full
 * disk, a database that cannot be opened) is logged without contents and [fallback] is used.
 */
internal suspend inline fun <T> cacheOperation(what: String, fallback: () -> T, block: () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    logWarning("CacheDatabase", "$what failed: ${e::class.simpleName}")
    fallback()
}

/** Deletes a SQLite database file and its rollback journal and WAL files. */
internal fun deleteDatabaseFiles(path: String) {
    for (suffix in listOf("", "-journal", "-wal", "-shm")) {
        runCatching { SystemFileSystem.delete(Path(path + suffix), mustExist = false) }
    }
}
