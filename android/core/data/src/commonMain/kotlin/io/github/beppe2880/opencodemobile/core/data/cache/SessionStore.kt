package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import io.github.beppe2880.opencodemobile.core.data.nowMillis
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * How a list to store was read.
 *
 * [limit] is the page size asked for; 0 for a list that is no page of the server: the rows a
 * screen shows, as events changed them. [complete] when the server has nothing after it. [reach]
 * is `time.updated` of the last row the server sent, when the page is known to be ordered by it:
 * a stored session updated after it that the page does not list is gone. Null when that cannot be
 * said. [lossy] when the server sent rows this client could not decode: sessions missing from the
 * page are then not known to be gone.
 */
internal data class ListPage(
    val limit: Int,
    val complete: Boolean,
    val reach: Long? = null,
    val lossy: Boolean = false,
) {
    companion object {
        /** The rows a screen shows: they replace the stored list, which keeps its page size. */
        val Rows = ListPage(limit = 0, complete = true)

        /**
         * A page as the server sent it. [sessions] are its rows as decoded, in its order, [received]
         * how many it sent, [hasMore] whether it gave a cursor to more.
         *
         * A page is all of the list only when the server sent fewer rows than asked, gave no cursor
         * and every row decoded: a full page without a cursor may come from a server that has none.
         */
        fun of(sessions: List<Session>, limit: Int, received: Int, hasMore: Boolean): ListPage {
            val lossy = received > sessions.size
            // Newest first is what lets a short page say which stored sessions it should have listed.
            val ordered = sessions.zipWithNext().all { (newer, older) -> newer.updatedAt >= older.updatedAt }
            return ListPage(
                limit = limit,
                complete = !lossy && !hasMore && received < limit,
                reach = sessions.lastOrNull()?.updatedAt?.takeIf { ordered && !lossy },
                lossy = lossy,
            )
        }
    }
}

/**
 * Sessions kept on the device so lists show before the server answers. A session is stored once
 * per saved server, whatever lists it is in; a list only stores which sessions it holds and in
 * which order. A rename or a deletion therefore changes one row, and no list can hold an older
 * copy of a session than another.
 */
internal interface SessionStore {
    /**
     * The stored list [key] of [serverId], without archived sessions and without those that are
     * no longer in the folder the list is about; null when never stored.
     */
    suspend fun readList(serverId: String, key: String): List<Session>?

    /**
     * Stores [sessions] as the list [key], read as [page] says. A page that is not all of the list
     * and is shorter than the page the stored list was read with only refreshes its sessions and
     * puts them first: the sessions it does not reach stay, as a widget asking for a few sessions
     * must not shorten the list the app shows. The same when rows of the page did not decode.
     */
    suspend fun writeList(serverId: String, key: String, sessions: List<Session>, page: ListPage)

    /**
     * Applies changes to single sessions in one transaction: [deletes] remove the session and its
     * place in every list, [updates] replace stored rows (a session in no list is not stored). A
     * session that moved leaves the lists of the folders it is no longer in.
     * False when nothing was written.
     */
    suspend fun apply(serverId: String, updates: List<Session>, deletes: List<String>): Boolean

    suspend fun clearServer(serverId: String)

    companion object {
        fun key(directory: String?): String = ListCache.sessionsKey(directory)

        /** The folder list [key] is about; null for the list of every folder. */
        fun directoryOf(key: String): String? = key.removePrefix(SESSIONS_PREFIX).takeIf { it.isNotEmpty() }

        /** Whether a session in [directory] belongs in list [key], as the server's folder filter decides. */
        fun holds(key: String, directory: String): Boolean {
            val folder = directoryOf(key) ?: return true
            return ServerPaths.normalize(folder) == ServerPaths.normalize(directory)
        }

        private const val SESSIONS_PREFIX = "sessions:"

        /** Keeps nothing; for repositories used without a device cache. */
        val None: SessionStore = object : SessionStore {
            override suspend fun readList(serverId: String, key: String): List<Session>? = null
            override suspend fun writeList(serverId: String, key: String, sessions: List<Session>, page: ListPage) = Unit
            override suspend fun apply(serverId: String, updates: List<Session>, deletes: List<String>): Boolean = true
            override suspend fun clearServer(serverId: String) = Unit
        }
    }
}

@Entity(tableName = "session", primaryKeys = ["serverId", "sessionId"])
internal data class SessionEntity(
    val serverId: String,
    val sessionId: String,
    val parentId: String?,
    val projectId: String,
    val title: String,
    val directory: String,
    val agent: String?,
    val modelId: String?,
    val modelProviderId: String?,
    val modelVariant: String?,
    val cost: Double,
    val tokensInput: Long,
    val tokensOutput: Long,
    val tokensReasoning: Long,
    val tokensCacheRead: Long,
    val tokensCacheWrite: Long,
    val outcome: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?,
    val idleAt: Long?,
    val viewedAt: Long?,
    val revertMessageId: String?,
)

/** A stored list: when it was saved and the page size it was read with. */
@Entity(tableName = "session_list", primaryKeys = ["serverId", "listKey"])
internal data class SessionListEntity(
    val serverId: String,
    val listKey: String,
    val savedAt: Long,
    val pageLimit: Int,
)

/** That [sessionId] is in list [listKey], at [position] (first is 0). */
@Entity(
    tableName = "session_list_entry",
    primaryKeys = ["serverId", "listKey", "sessionId"],
    indices = [Index("serverId", "sessionId")],
)
internal data class SessionListEntryEntity(
    val serverId: String,
    val listKey: String,
    val sessionId: String,
    val position: Int,
)

@Dao
internal abstract class SessionStoreDao {

    @Query("SELECT * FROM session_list WHERE serverId = :serverId AND listKey = :key")
    abstract suspend fun list(serverId: String, key: String): SessionListEntity?

    @Query(
        "SELECT s.* FROM session_list_entry e JOIN session s ON s.serverId = e.serverId AND s.sessionId = e.sessionId " +
            "WHERE e.serverId = :serverId AND e.listKey = :key ORDER BY e.position",
    )
    abstract suspend fun sessions(serverId: String, key: String): List<SessionEntity>

    @Query("SELECT sessionId FROM session WHERE serverId = :serverId")
    abstract suspend fun sessionIds(serverId: String): List<String>

    @Query("SELECT * FROM session WHERE serverId = :serverId AND sessionId IN (:sessionIds)")
    abstract suspend fun sessionsById(serverId: String, sessionIds: List<String>): List<SessionEntity>

    @Query("SELECT * FROM session_list_entry WHERE serverId = :serverId AND sessionId IN (:sessionIds)")
    abstract suspend fun entriesOf(serverId: String, sessionIds: List<String>): List<SessionListEntryEntity>

    @Query("DELETE FROM session_list_entry WHERE serverId = :serverId AND listKey = :key AND sessionId = :sessionId")
    abstract suspend fun deleteEntry(serverId: String, key: String, sessionId: String)

    /** Lists stored as one JSON document each by versions before the session tables, oldest first. */
    @Query("SELECT * FROM list_cache WHERE serverId = :serverId AND `key` LIKE 'sessions:%' ORDER BY savedAt, `key`")
    abstract suspend fun legacyLists(serverId: String): List<ListCacheEntity>

    @Query("DELETE FROM list_cache WHERE serverId = :serverId AND `key` LIKE 'sessions:%'")
    abstract suspend fun deleteLegacyLists(serverId: String)

    @Upsert
    abstract suspend fun upsertSessions(sessions: List<SessionEntity>)

    /** Replaces the rows that exist; returns how many did. */
    @Update
    abstract suspend fun updateSessions(sessions: List<SessionEntity>): Int

    @Upsert
    abstract suspend fun upsertList(list: SessionListEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertEntries(entries: List<SessionListEntryEntity>)

    @Query("DELETE FROM session_list_entry WHERE serverId = :serverId AND listKey = :key")
    abstract suspend fun deleteEntries(serverId: String, key: String)

    @Query("DELETE FROM session_list_entry WHERE serverId = :serverId AND sessionId IN (:sessionIds)")
    abstract suspend fun deleteEntriesOf(serverId: String, sessionIds: List<String>)

    @Query("DELETE FROM session WHERE serverId = :serverId AND sessionId IN (:sessionIds)")
    abstract suspend fun deleteSessions(serverId: String, sessionIds: List<String>)

    @Query(
        "SELECT listKey FROM session_list WHERE serverId = :serverId ORDER BY savedAt DESC LIMIT -1 OFFSET :keep",
    )
    abstract suspend fun staleLists(serverId: String, keep: Int): List<String>

    @Query("DELETE FROM session_list WHERE serverId = :serverId AND listKey IN (:keys)")
    abstract suspend fun deleteLists(serverId: String, keys: List<String>)

    @Query("DELETE FROM session_list_entry WHERE serverId = :serverId AND listKey IN (:keys)")
    abstract suspend fun deleteEntriesOfLists(serverId: String, keys: List<String>)

    /** Sessions no list holds any more. */
    @Query(
        "DELETE FROM session WHERE serverId = :serverId AND sessionId NOT IN " +
            "(SELECT sessionId FROM session_list_entry WHERE serverId = :serverId)",
    )
    abstract suspend fun deleteOrphans(serverId: String)

    @Query("DELETE FROM session WHERE serverId = :serverId")
    abstract suspend fun clearSessions(serverId: String)

    @Query("DELETE FROM session_list WHERE serverId = :serverId")
    abstract suspend fun clearLists(serverId: String)

    @Query("DELETE FROM session_list_entry WHERE serverId = :serverId")
    abstract suspend fun clearEntries(serverId: String)

    @Transaction
    open suspend fun read(serverId: String, key: String): List<SessionEntity>? =
        if (list(serverId, key) == null) null else sessions(serverId, key)

    /**
     * Only what changed is written: sessions that differ from their stored row, and the
     * membership when its order does. A row changed by an event is one upsert, not a list.
     */
    @Transaction
    open suspend fun write(serverId: String, key: String, sessions: List<SessionEntity>, page: ListPage, now: Long, keepLists: Int) {
        val stored = list(serverId, key)
        val before = if (stored == null) emptyList() else sessions(serverId, key)
        val known = before.associateBy { it.sessionId }
        val ids = sessions.map { it.sessionId }
        // A short page against a list read with a longer one, or a page with rows that did not
        // decode: its sessions go first, the others stay.
        val merging = !page.complete && stored != null && (page.limit in 1 until stored.pageLimit || page.lossy)
        val order = if (merging) {
            val listed = ids.toHashSet()
            // Both are newest first: a stored session updated after the last one the page reached, and
            // not listed, is gone. One updated at the same moment may be the next of the list.
            val reach = page.reach.takeUnless { page.lossy }
            (ids + before.filter { it.sessionId !in listed && (reach == null || it.updatedAt <= reach) }.map { it.sessionId })
                .take(maxOf(stored!!.pageLimit, ids.size))
        } else {
            ids
        }
        val changed = sessions.filter { known[it.sessionId] != it }
        if (changed.isNotEmpty()) upsertSessions(changed)
        val membershipChanged = order != before.map { it.sessionId }
        if (membershipChanged) {
            deleteEntries(serverId, key)
            insertEntries(order.mapIndexed { position, id -> SessionListEntryEntity(serverId, key, id, position) })
        }
        val limit = if (merging || page.limit <= 0) stored?.pageLimit ?: ids.size else page.limit
        upsertList(SessionListEntity(serverId, key, now, limit))
        val stale = staleLists(serverId, keepLists)
        if (stale.isNotEmpty()) {
            deleteEntriesOfLists(serverId, stale)
            deleteLists(serverId, stale)
        }
        if (membershipChanged || stale.isNotEmpty()) deleteOrphans(serverId)
    }

    @Transaction
    open suspend fun apply(serverId: String, updates: List<SessionEntity>, deletes: List<String>) {
        // Deletions first: nothing may bring a deleted session back, not even a failure half way.
        if (deletes.isNotEmpty()) {
            deleteEntriesOf(serverId, deletes)
            deleteSessions(serverId, deletes)
        }
        if (updates.isEmpty()) return
        val ids = updates.map { it.sessionId }
        val stored = sessionsById(serverId, ids).associateBy { it.sessionId }
        // Only rows that exist are replaced: a session in no list is not stored.
        val changed = updates.filter { update -> stored[update.sessionId].let { it != null && it != update } }
        if (changed.isEmpty()) return
        updateSessions(changed)
        // A session that moved is no longer one of the folder lists it was in.
        val moved = changed.filter { it.directory != stored.getValue(it.sessionId).directory }.associateBy { it.sessionId }
        if (moved.isEmpty()) return
        var left = false
        for (entry in entriesOf(serverId, moved.keys.toList())) {
            if (SessionStore.holds(entry.listKey, moved.getValue(entry.sessionId).directory)) continue
            deleteEntry(serverId, entry.listKey, entry.sessionId)
            left = true
        }
        if (left) deleteOrphans(serverId)
    }

    /**
     * Moves the lists of the old format into the tables, all of them or none. Oldest first, and
     * never over a session or a list the tables already hold: those were written after every
     * document, and of two documents the one saved last has the newer copy of a session.
     * [decode] returns null for a document that cannot be read, which is dropped.
     */
    @Transaction
    open suspend fun importLegacy(serverId: String, decode: (String) -> List<SessionEntity>?, keepLists: Int) {
        val documents = legacyLists(serverId)
        if (documents.isEmpty()) return
        val held = sessionIds(serverId).toHashSet()
        for (document in documents) {
            val sessions = decode(document.json)?.distinctBy { it.sessionId } ?: continue
            if (list(serverId, document.key) != null) continue
            upsertSessions(sessions.filter { it.sessionId !in held })
            insertEntries(sessions.mapIndexed { position, session -> SessionListEntryEntity(serverId, document.key, session.sessionId, position) })
            // Read with a page at least this long; the next list from the server replaces it.
            upsertList(SessionListEntity(serverId, document.key, document.savedAt, sessions.size))
        }
        val stale = staleLists(serverId, keepLists)
        if (stale.isNotEmpty()) {
            deleteEntriesOfLists(serverId, stale)
            deleteLists(serverId, stale)
        }
        deleteOrphans(serverId)
        deleteLegacyLists(serverId)
    }

    @Transaction
    open suspend fun clear(serverId: String) {
        clearEntries(serverId)
        clearLists(serverId)
        clearSessions(serverId)
    }
}

/**
 * [SessionStore] in the Room cache database, keeping the [keepLists] most recently saved lists per
 * server. Lists saved by versions before the session tables (one JSON document per list) are
 * moved over the first time a server is touched ([importLegacy]). Like the other caches it never
 * throws.
 */
internal class RoomSessionStore(
    private val dao: suspend () -> SessionStoreDao,
    private val importLegacy: Boolean = true,
    private val keepLists: Int = 20,
    private val clock: () -> Long = ::nowMillis,
) : SessionStore {

    /** Servers whose lists of the old format were moved (or had none) in this process; failed attempts otherwise. */
    private val imports = HashMap<String, Int>()
    private val importLock = Mutex()

    override suspend fun readList(serverId: String, key: String): List<Session>? {
        moveLegacy(serverId)
        return cacheOperation(
            "Reading stored sessions",
            fallback = {
                // Unreadable rows are dropped: the list is loaded from the server again.
                cacheOperation("Dropping stored sessions", {}) { dao().clear(serverId) }
                null
            },
        ) {
            dao().read(serverId, key)
                // A session archived or moved while its list could not follow is not one of its rows.
                ?.filter { it.archivedAt == null && SessionStore.holds(key, it.directory) }
                ?.map { it.toDomain() }
        }
    }

    override suspend fun writeList(serverId: String, key: String, sessions: List<Session>, page: ListPage) {
        moveLegacy(serverId)
        cacheOperation("Storing sessions", {}) {
            dao().write(serverId, key, sessions.distinctBy { it.id }.map { it.toEntity(serverId) }, page, clock(), keepLists)
        }
    }

    override suspend fun apply(serverId: String, updates: List<Session>, deletes: List<String>): Boolean {
        // A deletion must also reach a list that is still a document: without the move it would come back.
        if (!moveLegacy(serverId) && deletes.isNotEmpty()) return false
        return cacheOperation("Updating stored sessions", { false }) {
            dao().apply(serverId, updates.map { it.toEntity(serverId) }, deletes)
            true
        }
    }

    override suspend fun clearServer(serverId: String) {
        importLock.withLock { imports.remove(serverId) }
        cacheOperation("Clearing stored sessions", {}) {
            val dao = dao()
            dao.clear(serverId)
            dao.deleteLegacyLists(serverId)
        }
    }

    /**
     * Moves the session lists of the old format into the tables, in one transaction. A failure
     * leaves everything as it was and is tried again at the next call; documents that keep
     * failing are dropped, as the lists are a cache the server fills again. False while the
     * documents are still there.
     */
    private suspend fun moveLegacy(serverId: String): Boolean {
        if (!importLegacy) return true
        return importLock.withLock {
            val attempts = imports[serverId] ?: 0
            if (attempts == DONE) return@withLock true
            val moved = cacheOperation("Moving stored session lists", { false }) {
                dao().importLegacy(serverId, { json -> SessionListCodec.decodeSessions(json)?.map { it.toEntity(serverId) } }, keepLists)
                true
            } || (
                attempts + 1 >= MAX_IMPORT_ATTEMPTS &&
                    cacheOperation("Dropping stored session lists", { false }) {
                        dao().deleteLegacyLists(serverId)
                        true
                    }
                )
            // Only a move that happened is remembered: a failed one is tried again.
            imports[serverId] = if (moved) DONE else attempts + 1
            moved
        }
    }

    private companion object {
        const val DONE = -1
        const val MAX_IMPORT_ATTEMPTS = 3
    }
}

internal fun Session.toEntity(serverId: String) = SessionEntity(
    serverId = serverId,
    sessionId = id,
    parentId = parentId,
    projectId = projectId,
    title = title,
    directory = directory,
    agent = agent,
    modelId = model?.id,
    modelProviderId = model?.providerId,
    modelVariant = model?.variant,
    cost = cost,
    tokensInput = tokens.input,
    tokensOutput = tokens.output,
    tokensReasoning = tokens.reasoning,
    tokensCacheRead = tokens.cacheRead,
    tokensCacheWrite = tokens.cacheWrite,
    outcome = outcome?.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
    idleAt = idleAt,
    viewedAt = viewedAt,
    revertMessageId = revertMessageId,
)

internal fun SessionEntity.toDomain() = Session(
    id = sessionId,
    parentId = parentId,
    projectId = projectId,
    title = title,
    directory = directory,
    agent = agent,
    model = if (modelId != null && modelProviderId != null) ModelRef(modelId, modelProviderId, modelVariant) else null,
    cost = cost,
    tokens = TokenUsage(tokensInput, tokensOutput, tokensReasoning, tokensCacheRead, tokensCacheWrite),
    outcome = SessionOutcome.entries.firstOrNull { it.name == outcome },
    createdAt = createdAt,
    updatedAt = updatedAt,
    archivedAt = archivedAt,
    idleAt = idleAt,
    viewedAt = viewedAt,
    revertMessageId = revertMessageId,
)

/** Version 6 stores each session once and lists as membership; the old JSON lists are moved on first use. */
internal val CREATE_SESSION_TABLES = listOf(
    "CREATE TABLE IF NOT EXISTS `session` (`serverId` TEXT NOT NULL, `sessionId` TEXT NOT NULL, `parentId` TEXT, " +
        "`projectId` TEXT NOT NULL, `title` TEXT NOT NULL, `directory` TEXT NOT NULL, `agent` TEXT, `modelId` TEXT, " +
        "`modelProviderId` TEXT, `modelVariant` TEXT, `cost` REAL NOT NULL, `tokensInput` INTEGER NOT NULL, " +
        "`tokensOutput` INTEGER NOT NULL, `tokensReasoning` INTEGER NOT NULL, `tokensCacheRead` INTEGER NOT NULL, " +
        "`tokensCacheWrite` INTEGER NOT NULL, `outcome` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
        "`archivedAt` INTEGER, `idleAt` INTEGER, `viewedAt` INTEGER, `revertMessageId` TEXT, PRIMARY KEY(`serverId`, `sessionId`))",
    "CREATE TABLE IF NOT EXISTS `session_list` (`serverId` TEXT NOT NULL, `listKey` TEXT NOT NULL, `savedAt` INTEGER NOT NULL, " +
        "`pageLimit` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `listKey`))",
    "CREATE TABLE IF NOT EXISTS `session_list_entry` (`serverId` TEXT NOT NULL, `listKey` TEXT NOT NULL, `sessionId` TEXT NOT NULL, " +
        "`position` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `listKey`, `sessionId`))",
    "CREATE INDEX IF NOT EXISTS `index_session_list_entry_serverId_sessionId` ON `session_list_entry` (`serverId`, `sessionId`)",
)
