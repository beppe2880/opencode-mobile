package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.room.migration.Migration
import io.github.beppe2880.opencodemobile.core.data.nowMillis

/** A cached transcript entry; [seq] orders entries within a session (oldest first, may be negative). */
@Entity(
    tableName = "message",
    primaryKeys = ["serverId", "sessionId", "seq"],
    indices = [Index("serverId", "sessionId", "messageId")],
)
internal data class MessageEntity(
    val serverId: String,
    val sessionId: String,
    val seq: Long,
    val messageId: String,
    val json: String,
)

/** Sync state of a session: when it was last synced and the cursor to its older history. */
@Entity(tableName = "session_sync", primaryKeys = ["serverId", "sessionId"])
internal data class SessionSyncEntity(
    val serverId: String,
    val sessionId: String,
    val syncedAt: Long,
    val olderCursor: String?,
    /** The session's `time.updated` when this transcript was fetched; null when unknown. */
    val updatedAt: Double?,
)

/**
 * What a write left: [asExpected] when it built on the entries its caller named (false when
 * they were gone, so the session now holds only what was written), and the sessions it
 * [evicted].
 */
internal class StoredChange(val asExpected: Boolean, val evicted: List<String>)

@Dao
internal abstract class MessageCacheDao {

    @Query("SELECT * FROM message WHERE serverId = :serverId AND sessionId = :sessionId ORDER BY seq")
    abstract suspend fun messages(serverId: String, sessionId: String): List<MessageEntity>

    // Keep an oversized row as a boundary, not a hole that could show an older answer as the latest.
    @Query(
        "SELECT messageId AS id, CASE WHEN length(CAST(json AS BLOB)) <= 131072 THEN json ELSE '' END AS json " +
            "FROM message WHERE serverId = :serverId AND sessionId = :sessionId " +
            "AND EXISTS (SELECT 1 FROM session_sync WHERE serverId = :serverId AND sessionId = :sessionId AND updatedAt = :updatedAt) " +
            "ORDER BY seq DESC LIMIT :limit",
    )
    abstract suspend fun newest(serverId: String, sessionId: String, updatedAt: Long, limit: Int): List<CachedEntry>

    @Query("SELECT COALESCE(SUM(length(json)), 0) FROM message WHERE serverId = :serverId AND sessionId = :sessionId")
    abstract suspend fun weight(serverId: String, sessionId: String): Long

    @Query("SELECT * FROM session_sync WHERE serverId = :serverId AND sessionId = :sessionId")
    abstract suspend fun sync(serverId: String, sessionId: String): SessionSyncEntity?

    @Query("SELECT seq FROM message WHERE serverId = :serverId AND sessionId = :sessionId AND messageId = :messageId LIMIT 1")
    abstract suspend fun seqOf(serverId: String, sessionId: String, messageId: String): Long?

    @Query("SELECT MIN(seq) FROM message WHERE serverId = :serverId AND sessionId = :sessionId")
    abstract suspend fun minSeq(serverId: String, sessionId: String): Long?

    @Query("SELECT COUNT(*) FROM message WHERE serverId = :serverId AND sessionId = :sessionId")
    abstract suspend fun count(serverId: String, sessionId: String): Int

    @Query("DELETE FROM message WHERE serverId = :serverId AND sessionId = :sessionId AND seq > :after")
    abstract suspend fun deleteAfter(serverId: String, sessionId: String, after: Long)

    @Query("DELETE FROM message WHERE serverId = :serverId AND sessionId = :sessionId")
    abstract suspend fun deleteSession(serverId: String, sessionId: String)

    /** Keeps the newest [max] entries; returns how many were dropped. */
    @Query(
        "DELETE FROM message WHERE serverId = :serverId AND sessionId = :sessionId AND seq NOT IN " +
            "(SELECT seq FROM message WHERE serverId = :serverId AND sessionId = :sessionId ORDER BY seq DESC LIMIT :max)",
    )
    abstract suspend fun trim(serverId: String, sessionId: String, max: Int): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insert(rows: List<MessageEntity>)

    @Upsert
    abstract suspend fun upsertSync(sync: SessionSyncEntity)

    @Query("SELECT sessionId FROM session_sync WHERE serverId = :serverId ORDER BY syncedAt DESC LIMIT -1 OFFSET :keep")
    abstract suspend fun staleSessions(serverId: String, keep: Int): List<String>

    @Query("DELETE FROM message WHERE serverId = :serverId AND sessionId IN (:sessionIds)")
    abstract suspend fun deleteMessages(serverId: String, sessionIds: List<String>)

    @Query("DELETE FROM session_sync WHERE serverId = :serverId AND sessionId IN (:sessionIds)")
    abstract suspend fun deleteSyncs(serverId: String, sessionIds: List<String>)

    @Query("DELETE FROM message WHERE serverId = :serverId")
    abstract suspend fun clearMessages(serverId: String)

    @Query("DELETE FROM session_sync WHERE serverId = :serverId")
    abstract suspend fun clearSyncs(serverId: String)

    @Transaction
    open suspend fun read(serverId: String, sessionId: String): CachedTranscript {
        val sync = sync(serverId, sessionId)
        return CachedTranscript(
            entries = messages(serverId, sessionId).map { CachedEntry(it.messageId, it.json) },
            olderCursor = sync?.olderCursor,
            updatedAt = sync?.updatedAt,
        )
    }

    @Transaction
    open suspend fun replaceTail(
        serverId: String,
        sessionId: String,
        keepThrough: String?,
        newer: List<CachedEntry>,
        olderCursor: String?,
        max: Int,
        updatedAt: Double? = null,
        now: Long,
        keepSessions: Int,
    ): StoredChange {
        val anchor = keepThrough?.let { seqOf(serverId, sessionId, it) }
        if (anchor == null) deleteSession(serverId, sessionId) else deleteAfter(serverId, sessionId, anchor)
        val first = (anchor ?: -1L) + 1
        insert(newer.mapIndexed { i, e -> MessageEntity(serverId, sessionId, first + i, e.id, e.json) })
        val trimmed = trim(serverId, sessionId, max) > 0
        val evicted = finish(serverId, sessionId, olderCursor.takeUnless { trimmed }, updatedAt, now, keepSessions)
        return StoredChange(asExpected = keepThrough == null || anchor != null, evicted)
    }

    @Transaction
    open suspend fun prepend(
        serverId: String,
        sessionId: String,
        older: List<CachedEntry>,
        olderCursor: String?,
        max: Int,
        now: Long,
        keepSessions: Int,
    ): StoredChange {
        val kept = older.takeLast((max - count(serverId, sessionId)).coerceAtLeast(0))
        val first = (minSeq(serverId, sessionId) ?: 0L) - kept.size
        insert(kept.mapIndexed { i, e -> MessageEntity(serverId, sessionId, first + i, e.id, e.json) })
        // Paging older history does not change the session, so its sync stamp is kept.
        val sync = sync(serverId, sessionId)
        val evicted = finish(serverId, sessionId, olderCursor.takeIf { kept.size == older.size }, sync?.updatedAt, now, keepSessions)
        // Every stored session has its sync state: without it the session was dropped meanwhile.
        return StoredChange(asExpected = sync != null, evicted)
    }

    /** The sessions dropped to keep only the [keepSessions] most recently synced ones. */
    private suspend fun finish(
        serverId: String,
        sessionId: String,
        olderCursor: String?,
        updatedAt: Double?,
        now: Long,
        keepSessions: Int,
    ): List<String> {
        upsertSync(SessionSyncEntity(serverId, sessionId, now, olderCursor, updatedAt))
        val stale = staleSessions(serverId, keepSessions)
        if (stale.isNotEmpty()) {
            deleteMessages(serverId, stale)
            deleteSyncs(serverId, stale)
        }
        return stale
    }

    @Transaction
    open suspend fun clear(serverId: String) {
        clearMessages(serverId)
        clearSyncs(serverId)
    }
}

@Database(
    entities = [
        MessageEntity::class,
        SessionSyncEntity::class,
        ListCacheEntity::class,
        MediaFileEntity::class,
        SessionEntity::class,
        SessionListEntity::class,
        SessionListEntryEntity::class,
        FolderListingEntity::class,
    ],
    version = 7,
    exportSchema = true,
)
@ConstructedBy(CacheDatabaseConstructor::class)
internal abstract class CacheDatabase : RoomDatabase() {
    abstract fun messages(): MessageCacheDao
    abstract fun lists(): ListCacheDao
    abstract fun media(): MediaFileDao
    abstract fun sessions(): SessionStoreDao
    abstract fun folders(): FolderListingDao

    companion object {
        const val FILE_NAME = "message-cache.db"

        /**
         * Known versions are migrated, so updates keep the cached history. Any other version
         * (older, or newer after a downgrade) is a disposable cache: it is dropped and history
         * is fetched again. Files that cannot be opened at all are handled by [CacheDatabaseHolder].
         *
         * `fallbackToDestructiveMigrationOnDowngrade` must not be added: it turns required
         * migrations back on, so versions without a migration path would fail to open.
         */
        fun build(builder: RoomDatabase.Builder<CacheDatabase>): CacheDatabase = builder
            .addMigrations(*cacheMigrations())
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
}

/** Version 4 added the media index (`media_file`); transcripts, sync state and lists are kept. */
internal const val CREATE_MEDIA_FILE_TABLE =
    "CREATE TABLE IF NOT EXISTS `media_file` (`name` TEXT NOT NULL, `bytes` INTEGER NOT NULL, `usedAt` INTEGER NOT NULL, PRIMARY KEY(`name`))"

/** Version 5 added the session's last fetched `time.updated`; a session that has not moved skips its fetch. */
internal const val ADD_SESSION_SYNC_UPDATED_AT = "ALTER TABLE `session_sync` ADD COLUMN `updatedAt` REAL"

/** Version 7 added the file browser's saved folder listings (`folder_listing`); everything else is kept. */
internal const val CREATE_FOLDER_LISTING_TABLE =
    "CREATE TABLE IF NOT EXISTS `folder_listing` (`serverId` TEXT NOT NULL, `directory` TEXT NOT NULL, `folder` TEXT NOT NULL, " +
        "`json` TEXT NOT NULL, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `directory`, `folder`))"

/** The migrations of the cache database, implemented for the platform's SQLite access. */
internal expect fun cacheMigrations(): Array<Migration>

/** Implemented by the Room compiler for each platform. */
@Suppress("KotlinNoActualForExpect")
internal expect object CacheDatabaseConstructor : RoomDatabaseConstructor<CacheDatabase> {
    override fun initialize(): CacheDatabase
}

/**
 * [MessageCache] backed by Room. Keeps the [keepSessions] most recently synced sessions per
 * server. Every change of the stored transcripts goes through here, so [revisions] knows when
 * a session's rows are still the ones a caller read.
 */
internal class RoomMessageCache(
    private val dao: suspend () -> MessageCacheDao,
    private val keepSessions: Int = 50,
    private val clock: () -> Long = ::nowMillis,
) : MessageCache {

    private val revisions = CacheRevisions()

    override fun revision(serverId: String, sessionId: String): Long? = revisions.current(serverId, sessionId)

    override suspend fun preview(serverId: String, sessionId: String, updatedAt: Long, limit: Int): List<CachedEntry> =
        cacheOperation("Reading a chat preview", { emptyList() }) {
            dao().newest(serverId, sessionId, updatedAt, limit).takeWhile { it.json.isNotEmpty() }.reversed()
        }

    override suspend fun weight(serverId: String, sessionId: String): Long =
        cacheOperation("Measuring a cached session", { Long.MAX_VALUE }) { dao().weight(serverId, sessionId) }

    /**
     * An unreadable session (e.g. a row too big for the cursor window) is dropped and synced
     * again rather than failing the chat forever; the other sessions stay cached.
     */
    override suspend fun read(serverId: String, sessionId: String): CachedTranscript {
        val began = revisions.beginRead()
        val stored = cacheOperation<CachedTranscript?>("Reading a cached session", fallback = { null }) { dao().read(serverId, sessionId) }
        if (stored == null) {
            change(serverId, sessionId) { forget(serverId, sessionId) }
            return CachedTranscript()
        }
        return stored.copy(revision = revisions.endRead(serverId, sessionId, began))
    }

    /** A failed write leaves no partial session: it is dropped and synced again next time. */
    override suspend fun write(
        serverId: String,
        sessionId: String,
        keepThrough: String?,
        newer: List<CachedEntry>,
        olderCursor: String?,
        max: Int,
        updatedAt: Double?,
    ): Long? = change(serverId, sessionId) {
        cacheOperation<StoredChange?>("Caching a session", { forget(serverId, sessionId) }) {
            dao().replaceTail(serverId, sessionId, keepThrough, newer, olderCursor, max, updatedAt, clock(), keepSessions)
        }
    }

    override suspend fun prepend(serverId: String, sessionId: String, older: List<CachedEntry>, olderCursor: String?, max: Int): Long? =
        change(serverId, sessionId) {
            cacheOperation<StoredChange?>("Caching older messages", { forget(serverId, sessionId) }) {
                dao().prepend(serverId, sessionId, older, olderCursor, max, clock(), keepSessions)
            }
        }

    override suspend fun clearServer(serverId: String) {
        change(serverId, sessionId = null) {
            cacheOperation("Clearing a server cache", {}) { dao().clear(serverId) }
            null
        }
    }

    /**
     * Runs a change of [sessionId] (of every session of [serverId] when null), keeping
     * [revisions] right also when it fails or is cancelled. [store] returns what it stored,
     * null when the session was dropped instead. Returns the session's new revision, if known.
     */
    private suspend inline fun change(serverId: String, sessionId: String?, store: () -> StoredChange?): Long? {
        val began = revisions.beginChange(serverId, sessionId)
        var completed = false
        var stored: StoredChange? = null
        try {
            stored = store()
            completed = true
        } finally {
            // Cancelled or failed half way: which sessions it touched is not known.
            if (!completed) revisions.endChange(serverId, sessionId = null, began, asExpected = false, evicted = emptyList())
        }
        return revisions.endChange(serverId, sessionId, began, asExpected = stored?.asExpected == true, evicted = stored?.evicted.orEmpty())
    }

    /** Drops the session; null, as nothing of it is stored then. */
    private suspend fun forget(serverId: String, sessionId: String): StoredChange? {
        cacheOperation("Dropping a cached session", {}) {
            val dao = dao()
            dao.deleteSession(serverId, sessionId)
            dao.deleteSyncs(serverId, listOf(sessionId))
        }
        return null
    }
}
