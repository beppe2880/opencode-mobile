package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.beppe2880.opencodemobile.core.data.nowMillis
import io.github.beppe2880.opencodemobile.core.domain.SavedListing
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Folder listings of the file browser last read from each saved server, by session directory and
 * root-relative folder, so a folder opens at once and while the server is unreachable. Owned by
 * the file repository; cleared with the rest of a server's cache when the server is removed.
 */
internal interface FolderListingCache {
    suspend fun read(serverId: String, directory: String, folder: String): SavedListing?

    suspend fun write(serverId: String, directory: String, folder: String, entries: List<WorkspaceEntry>)

    /** Forgets every listing of [serverId], e.g. when the server is removed. */
    suspend fun clearServer(serverId: String)

    companion object {
        /** Keeps nothing; for repositories used without a device cache. */
        val None: FolderListingCache = object : FolderListingCache {
            override suspend fun read(serverId: String, directory: String, folder: String): SavedListing? = null
            override suspend fun write(serverId: String, directory: String, folder: String, entries: List<WorkspaceEntry>) = Unit
            override suspend fun clearServer(serverId: String) = Unit
        }
    }
}

@Entity(tableName = "folder_listing", primaryKeys = ["serverId", "directory", "folder"])
internal data class FolderListingEntity(
    val serverId: String,
    val directory: String,
    val folder: String,
    /** [FolderListingCodec] JSON. */
    val json: String,
    val savedAt: Long,
)

@Dao
internal abstract class FolderListingDao {

    @Query("SELECT * FROM folder_listing WHERE serverId = :serverId AND directory = :directory AND folder = :folder")
    abstract suspend fun read(serverId: String, directory: String, folder: String): FolderListingEntity?

    @Upsert
    abstract suspend fun upsert(entity: FolderListingEntity)

    @Query(
        "DELETE FROM folder_listing WHERE serverId = :serverId AND rowid NOT IN " +
            "(SELECT rowid FROM folder_listing WHERE serverId = :serverId ORDER BY savedAt DESC LIMIT :keep)",
    )
    abstract suspend fun trim(serverId: String, keep: Int)

    @Query("DELETE FROM folder_listing WHERE serverId = :serverId AND directory = :directory AND folder = :folder")
    abstract suspend fun delete(serverId: String, directory: String, folder: String)

    @Query("DELETE FROM folder_listing WHERE serverId = :serverId")
    abstract suspend fun clear(serverId: String)

    @Transaction
    open suspend fun write(entity: FolderListingEntity, keep: Int) {
        upsert(entity)
        trim(entity.serverId, keep)
    }
}

/** A listing as JSON names, folders ending with `/`: a stored listing reads back exactly as it was listed. */
internal object FolderListingCodec {
    private val serializer = ListSerializer(String.serializer())

    fun encode(entries: List<WorkspaceEntry>): String =
        Json.encodeToString(serializer, entries.map { if (it.isDirectory) "${it.path}/" else it.path })

    /** Null when [json] is not a stored listing. */
    fun decode(json: String): List<WorkspaceEntry>? = try {
        Json.decodeFromString(serializer, json).map { name ->
            val isDirectory = name.endsWith('/')
            WorkspaceEntry(if (isDirectory) name.dropLast(1) else name, isDirectory)
        }
    } catch (_: IllegalArgumentException) {
        null
    }
}

/**
 * [FolderListingCache] in the Room cache database, with the [keepInMemory] listings used last held in
 * memory as well. Keeps the [keepListings] most recently saved listings per server; listings longer
 * than [maxEntries] are not kept at all, so neither copy grows with a huge folder.
 */
internal class RoomFolderListingCache(
    private val dao: suspend () -> FolderListingDao,
    private val keepListings: Int = 200,
    private val keepInMemory: Int = 32,
    private val maxEntries: Int = 5_000,
    private val clock: () -> Long = ::nowMillis,
) : FolderListingCache {

    private data class Key(val serverId: String, val directory: String, val folder: String)

    private val lock = SynchronizedObject()

    /** Least recently used first. */
    private val memory = LinkedHashMap<Key, SavedListing>()

    override suspend fun read(serverId: String, directory: String, folder: String): SavedListing? {
        val key = Key(serverId, directory, folder)
        remembered(key)?.let { return it }
        val entity = cacheOperation("Reading a saved folder", { null }) { dao().read(serverId, directory, folder) } ?: return null
        val entries = FolderListingCodec.decode(entity.json)
        if (entries == null) {
            // An unreadable row is dropped: the folder is simply listed from the server again.
            cacheOperation("Dropping a saved folder", {}) { dao().delete(serverId, directory, folder) }
            return null
        }
        val listing = SavedListing(entries, entity.savedAt)
        // A newer listing may have been written while this one was read from disk.
        return synchronized(lock) { memory[key] ?: listing.also { remember(key, it) } }
    }

    override suspend fun write(serverId: String, directory: String, folder: String, entries: List<WorkspaceEntry>) {
        val key = Key(serverId, directory, folder)
        if (entries.size > maxEntries) {
            synchronized(lock) { memory.remove(key) }
            cacheOperation("Dropping a saved folder", {}) { dao().delete(serverId, directory, folder) }
            return
        }
        val listing = SavedListing(entries, clock())
        synchronized(lock) { remember(key, listing) }
        // A failed write only leaves the previous copy, never fails the listing that produced it.
        cacheOperation("Saving a folder", {}) {
            dao().write(FolderListingEntity(serverId, directory, folder, FolderListingCodec.encode(entries), listing.savedAt), keepListings)
        }
    }

    override suspend fun clearServer(serverId: String) {
        synchronized(lock) { memory.keys.removeAll { it.serverId == serverId } }
        cacheOperation("Clearing saved folders", {}) { dao().clear(serverId) }
    }

    private fun remembered(key: Key): SavedListing? = synchronized(lock) {
        memory.remove(key)?.also { memory[key] = it }
    }

    private fun remember(key: Key, listing: SavedListing) {
        memory.remove(key)
        memory[key] = listing
        while (memory.size > keepInMemory) memory.remove(memory.keys.first())
    }
}
