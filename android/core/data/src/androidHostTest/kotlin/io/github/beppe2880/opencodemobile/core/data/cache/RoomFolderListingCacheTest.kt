package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Room
import io.github.beppe2880.opencodemobile.core.domain.SavedListing
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomFolderListingCacheTest {

    private lateinit var db: CacheDatabase
    private var now = 1L
    private val listing = listOf(WorkspaceEntry("src/main", true), WorkspaceEntry("src/a b.kt", false), WorkspaceEntry("src/dir.d", false))

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CacheDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    private fun cache(keepListings: Int = 200, keepInMemory: Int = 32, maxEntries: Int = 5_000) =
        RoomFolderListingCache({ db.folders() }, keepListings, keepInMemory, maxEntries) { now }

    @Test
    fun `a saved listing reads back from disk by server, directory and folder`() = runBlocking {
        now = 42
        cache().write("s1", "/repo", "src", listing)

        // A new cache has nothing in memory: this is the copy on disk.
        val fresh = cache()
        assertEquals(SavedListing(listing, 42), fresh.read("s1", "/repo", "src"))
        assertNull(fresh.read("s2", "/repo", "src"))
        assertNull(fresh.read("s1", "/other", "src"))
        assertNull(fresh.read("s1", "/repo", ""))
    }

    @Test
    fun `only the most recently saved listings of a server are kept on disk`() = runBlocking {
        val cache = cache(keepListings = 2, keepInMemory = 0)
        for (folder in listOf("a", "b", "c")) {
            now++
            cache.write("s1", "/repo", folder, listing)
        }
        cache.write("s2", "/repo", "a", listing)

        assertNull(cache.read("s1", "/repo", "a"))
        assertEquals(listing, cache.read("s1", "/repo", "b")?.entries)
        assertEquals(listing, cache.read("s1", "/repo", "c")?.entries)
        assertEquals(listing, cache.read("s2", "/repo", "a")?.entries)
    }

    @Test
    fun `memory holds the listings used last and reads the rest from disk`() = runBlocking {
        val cache = cache(keepInMemory = 1)
        cache.write("s1", "/repo", "a", listing)
        cache.write("s1", "/repo", "b", emptyList())
        db.folders().clear("s1")

        // "b" was used last and is still in memory; "a" was only on disk.
        assertEquals(emptyList<WorkspaceEntry>(), cache.read("s1", "/repo", "b")?.entries)
        assertNull(cache.read("s1", "/repo", "a"))
    }

    @Test
    fun `a listing too long to keep is not saved and drops the older copy`() = runBlocking {
        val cache = cache(maxEntries = 2)
        cache.write("s1", "/repo", "src", listing.take(2))
        cache.write("s1", "/repo", "src", listing)

        assertNull(cache.read("s1", "/repo", "src"))
        assertNull(cache().read("s1", "/repo", "src"))
    }

    @Test
    fun `removing a server forgets its listings in memory and on disk`() = runBlocking {
        val cache = cache()
        cache.write("s1", "/repo", "src", listing)
        cache.write("s2", "/repo", "src", listing)

        cache.clearServer("s1")

        assertNull(cache.read("s1", "/repo", "src"))
        assertNull(cache().read("s1", "/repo", "src"))
        assertEquals(listing, cache.read("s2", "/repo", "src")?.entries)
    }

    @Test
    fun `an unreadable row is dropped`() = runBlocking {
        db.folders().upsert(FolderListingEntity("s1", "/repo", "src", "{not json", 1))

        assertNull(cache().read("s1", "/repo", "src"))
        assertNull(db.folders().read("s1", "/repo", "src"))
    }
}
