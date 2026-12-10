package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

/** The media files and their Room index getting out of step, and recovering. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomMediaCacheTest {

    private lateinit var db: CacheDatabase
    private val directory: File = File(Files.createTempDirectory("media-root").toFile(), "media")
    private var now = 1L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CacheDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
        directory.parentFile!!.deleteRecursively()
    }

    private fun media(index: MediaIndex = RoomMediaIndex { db.media() }, maxBytes: Long = FileMediaCache.DEFAULT_MAX_BYTES) =
        FileMediaCache(Path(directory.path), index, maxBytes) { now }

    private fun FileMediaCache.store(size: Int, seed: Int): String = begin().run {
        write(ByteArray(size) { (it * 31 + seed).toByte() }, 0, size)
        commit()
    }

    private fun files() = directory.listFiles().orEmpty().filter { it.isFile }.map { it.name }.toSet()

    private suspend fun indexed() = db.media().names().toSet()

    @Test
    fun `a deleted media folder empties the index and new files are stored again`() = runBlocking {
        val first = media()
        val name = first.store(100, seed = 1)
        first.settle()
        assertEquals(setOf(name), indexed())

        // The user cleared the app's cache; the database stayed.
        directory.deleteRecursively()
        val next = media()
        assertTrue(next.resolve(listOf(name)).isEmpty())
        next.settle()
        assertEquals(emptySet<String>(), indexed())

        val again = next.store(100, seed = 1)
        next.settle()
        assertEquals(setOf(again), files())
        assertEquals(setOf(again), indexed())
        assertEquals(mapOf(again to File(directory, again).path), next.resolve(listOf(again)))
    }

    @Test
    fun `files left after the database was reset are removed`() = runBlocking {
        val first = media()
        first.store(100, seed = 1)
        first.store(200, seed = 2)
        first.settle()
        assertEquals(2, files().size)

        withContext(Dispatchers.IO) { db.clearAllTables() }
        media().settle()

        assertEquals(emptySet<String>(), files())
        assertEquals(0L, db.media().totalBytes())
    }

    @Test
    fun `index rows without a file and files without a row are both dropped`() = runBlocking {
        val first = media()
        val kept = first.store(100, seed = 1)
        val lost = first.store(200, seed = 2)
        first.settle()
        File(directory, lost).delete()
        File(directory, "0123456789abcdef-5").writeBytes(ByteArray(5))
        File(directory, "tmp").mkdirs()
        File(directory, "tmp/interrupted").writeBytes(ByteArray(3))

        media().settle()

        assertEquals(setOf(kept), files())
        assertEquals(setOf(kept), indexed())
        assertEquals(100L, db.media().totalBytes())
        assertTrue(File(directory, "tmp").list()!!.isEmpty())
    }

    @Test
    fun `above the cap the least recently used files are evicted`() = runBlocking {
        val cache = media(maxBytes = 250)
        val a = cache.store(100, seed = 1).also { cache.settle() }
        now = 2
        val b = cache.store(100, seed = 2).also { cache.settle() }
        now = 3
        cache.resolve(listOf(a))
        now = 4
        val c = cache.store(100, seed = 3).also { cache.settle() }

        assertEquals(setOf(a, c), files())
        assertEquals(setOf(a, c), indexed())
        assertFalse(File(directory, b).exists())
        assertEquals(200L, db.media().totalBytes())
    }

    @Test
    fun `concurrent writes and settles keep files and index in step`() = runBlocking {
        repeat(20) { round ->
            val cache = media(maxBytes = 20 * 1_000L)
            val names = (1..60).map { i ->
                async(Dispatchers.IO) { cache.store(1_000, seed = round * 100 + i).also { cache.settle() } }
            }.awaitAll()
            cache.settle()

            assertEquals(60, names.toSet().size)
            assertEquals(indexed(), files())
            assertEquals(20, files().size)
            assertEquals(20_000L, db.media().totalBytes())
        }
    }

    @Test
    fun `a failing index never fails the sync that wrote the files`() = runBlocking {
        val failing = object : MediaIndex {
            override suspend fun add(files: List<MediaFileEntity>) = error("disk full")
            override suspend fun touch(names: List<String>, now: Long) = error("disk full")
            override suspend fun totalBytes(): Long = error("disk full")
            override suspend fun leastRecentlyUsed(limit: Int): List<MediaFileEntity> = error("disk full")
            override suspend fun names(): Set<String> = error("disk full")
            override suspend fun remove(names: List<String>) = error("disk full")
        }
        val cache = media(failing)
        val name = cache.store(100, seed = 1)

        cache.settle()

        assertEquals(mapOf(name to File(directory, name).path), cache.resolve(listOf(name)))
    }
}
