package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import io.github.beppe2880.opencodemobile.core.data.nowMillis
import io.github.beppe2880.opencodemobile.core.network.MediaSink
import io.github.beppe2880.opencodemobile.core.network.MediaSpool
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.uuid.Uuid

/** One file of the media cache: [bytes] long, last shown in a transcript at [usedAt]. */
@Entity(tableName = "media_file")
internal data class MediaFileEntity(@PrimaryKey val name: String, val bytes: Long, val usedAt: Long)

@Dao
internal abstract class MediaFileDao {
    @Upsert
    abstract suspend fun upsert(files: List<MediaFileEntity>)

    @Query("UPDATE media_file SET usedAt = :now WHERE name IN (:names)")
    abstract suspend fun touch(names: List<String>, now: Long)

    @Query("SELECT COALESCE(SUM(bytes), 0) FROM media_file")
    abstract suspend fun totalBytes(): Long

    @Query("SELECT * FROM media_file ORDER BY usedAt LIMIT :limit")
    abstract suspend fun leastRecentlyUsed(limit: Int): List<MediaFileEntity>

    @Query("SELECT name FROM media_file")
    abstract suspend fun names(): List<String>

    @Query("DELETE FROM media_file WHERE name IN (:names)")
    abstract suspend fun delete(names: List<String>)
}

/** Size and last use of each cached media file, kept apart from the files so eviction needs no scan. */
internal interface MediaIndex {
    suspend fun add(files: List<MediaFileEntity>)
    suspend fun touch(names: List<String>, now: Long)
    suspend fun totalBytes(): Long
    suspend fun leastRecentlyUsed(limit: Int): List<MediaFileEntity>
    suspend fun names(): Set<String>
    suspend fun remove(names: List<String>)
}

internal class RoomMediaIndex(private val dao: suspend () -> MediaFileDao) : MediaIndex {
    override suspend fun add(files: List<MediaFileEntity>) = dao().upsert(files)

    // Old SQLite versions take at most 999 parameters.
    override suspend fun touch(names: List<String>, now: Long) = names.chunked(MAX_PARAMS).forEach { dao().touch(it, now) }
    override suspend fun totalBytes(): Long = dao().totalBytes()
    override suspend fun leastRecentlyUsed(limit: Int): List<MediaFileEntity> = dao().leastRecentlyUsed(limit)
    override suspend fun names(): Set<String> = dao().names().toSet()
    override suspend fun remove(names: List<String>) = names.chunked(MAX_PARAMS).forEach { dao().delete(it) }

    private companion object {
        const val MAX_PARAMS = 500
    }
}

/**
 * Images and other files that message pages carried inline (see `MediaExtractor`), decoded, in
 * the platform cache folder ([directory]): clearing the app's cache removes them, and messages
 * then fall back to fetching them from the server. Files are named by content (`<hash>-<size>`),
 * so the same image synced again is stored once.
 *
 * Above [maxBytes] the files shown least recently go first: [resolve] marks those of the chat
 * being opened, so the media of the chats opened least recently are evicted first. Blob
 * references of newer servers (`media_blob`) can be downloaded into the same files.
 */
internal class FileMediaCache(
    private val directory: Path,
    private val index: MediaIndex,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    private val clock: () -> Long = ::nowMillis,
) : MediaSpool {

    private val temporary = Path(directory, "tmp")
    private val lock = SynchronizedObject()

    /** Committed files not in the [index] yet, and temporary files being written. */
    private val pending = LinkedHashMap<String, Long>()
    private val writing = HashSet<String>()
    private val settleLock = Mutex()
    private var swept = false

    override fun begin(): MediaSink {
        SystemFileSystem.createDirectories(temporary)
        val name = Uuid.random().toHexString()
        synchronized(lock) { writing += name }
        return FileSink(name, Path(temporary, name))
    }

    /** Absolute paths of the [names] still cached, marked as just used. */
    suspend fun resolve(names: Collection<String>): Map<String, String> {
        if (names.isEmpty()) return emptyMap()
        return withContext(Dispatchers.IO) {
            val found = names.toSet().associateWith { Path(directory, it) }.filterValues { SystemFileSystem.exists(it) }
            if (found.isNotEmpty()) cacheOperation("Marking media as used", {}) { index.touch(found.keys.toList(), clock()) }
            found.mapValues { it.value.toString() }
        }
    }

    /**
     * Records the files written since the last call and evicts the least recently used ones
     * above [maxBytes]. The first call of the process also removes files the index does not know
     * (written before a crash, or kept when the database was reset) and index entries without a
     * file (the cache folder was cleared). A failing index never fails the sync that wrote the
     * files; files it could not record are swept later, and messages then fetch them again.
     */
    suspend fun settle() = withContext(Dispatchers.IO) {
        settleLock.withLock { cacheOperation("Settling the media cache", {}) { settleLocked() } }
    }

    private suspend fun settleLocked() {
        val added = synchronized(lock) { pending.toList().also { pending.clear() } }
        if (added.isNotEmpty()) index.add(added.map { (name, bytes) -> MediaFileEntity(name, bytes, clock()) })
        if (!swept) {
            swept = true
            sweep()
        }
        var total = index.totalBytes()
        while (total > maxBytes) {
            val oldest = index.leastRecentlyUsed(EVICTION_BATCH).ifEmpty { break }
            for (file in oldest) {
                if (total <= maxBytes) break
                SystemFileSystem.delete(Path(directory, file.name), mustExist = false)
                index.remove(listOf(file.name))
                total -= file.bytes
            }
        }
    }

    private suspend fun sweep() {
        val known = index.names()
        val files = if (SystemFileSystem.exists(directory)) SystemFileSystem.list(directory) else emptyList()
        val present = HashSet<String>()
        for (path in files) {
            if (path == temporary) continue
            present += path.name
            val kept = path.name in known || synchronized(lock) { path.name in pending }
            if (!kept) SystemFileSystem.delete(path, mustExist = false)
        }
        if (SystemFileSystem.exists(temporary)) {
            for (path in SystemFileSystem.list(temporary)) {
                if (synchronized(lock) { path.name !in writing }) SystemFileSystem.delete(path, mustExist = false)
            }
        }
        val missing = known.filter { it !in present }
        if (missing.isNotEmpty()) index.remove(missing)
    }

    private inner class FileSink(private val id: String, private val path: Path) : MediaSink {
        private var sink: Sink? = SystemFileSystem.sink(path).buffered()
        private var hash = FNV_OFFSET
        private var size = 0L

        override fun write(bytes: ByteArray, offset: Int, length: Int) {
            for (i in offset until offset + length) hash = (hash xor (bytes[i].toLong() and 0xFF)) * FNV_PRIME
            size += length
            checkNotNull(sink).write(bytes, offset, offset + length)
        }

        override fun commit(): String {
            close()
            val name = hash.toULong().toString(16).padStart(16, '0') + "-" + size
            val target = Path(directory, name)
            // Together, so a settle never records (and evicts) a file before it is in place.
            synchronized(lock) {
                if (SystemFileSystem.exists(target)) {
                    SystemFileSystem.delete(path, mustExist = false)
                } else {
                    SystemFileSystem.atomicMove(path, target)
                }
                pending[name] = size
                writing -= id
            }
            return name
        }

        override fun discard() {
            runCatching { close() }
            SystemFileSystem.delete(path, mustExist = false)
            synchronized(lock) { writing -= id }
        }

        private fun close() {
            sink?.close()
            sink = null
        }
    }

    companion object {
        const val DEFAULT_MAX_BYTES = 500L * 1024 * 1024
        const val DIRECTORY = "media"
        private const val EVICTION_BATCH = 64
        private const val FNV_OFFSET = -0x340d631b7bdddcdbL
        private const val FNV_PRIME = 0x100000001b3L
    }
}
