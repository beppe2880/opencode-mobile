package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Room
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The real Room queries (seq arithmetic, trimming, eviction) on an in-memory database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomMessageCacheTest {

    private lateinit var db: CacheDatabase
    private lateinit var cache: RoomMessageCache
    private var now = 0L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CacheDatabase::class.java).build()
        cache = RoomMessageCache({ db.messages() }, keepSessions = 2, clock = { ++now })
    }

    @After
    fun tearDown() = db.close()

    private fun entries(vararg ids: String) = ids.map { CachedEntry(it, """{"id":"$it"}""") }

    private suspend fun ids(server: String = "s1", session: String = "ses_1") = cache.read(server, session).entries.map { it.id }

    private suspend fun cursor(server: String = "s1", session: String = "ses_1") = cache.read(server, session).olderCursor

    @Test
    fun `a fresh cache instance reads only the matching tail without touching history`() = runBlocking {
        val all = entries("a", "b", "c", "d")
        cache.write("s1", "chat", null, all, "older", max = 10, updatedAt = 42.0)
        val reopened = RoomMessageCache({ db.messages() }, keepSessions = 2, clock = { ++now })
        assertEquals(all.takeLast(2), reopened.preview("s1", "chat", 42, 2))
        assertTrue(reopened.preview("s1", "chat", 43, 2).isEmpty())
        assertTrue(reopened.preview("s2", "chat", 42, 2).isEmpty())
        assertEquals(all, reopened.read("s1", "chat").entries)
        assertEquals("older", cursor(session = "chat"))
        cache.write("s1", "chat", "d", listOf(CachedEntry("e", "x".repeat(140_000))), null, max = 10, updatedAt = 43.0)
        assertTrue(reopened.preview("s1", "chat", 43, 8).isEmpty())
        cache.clearServer("s1")
        assertTrue(reopened.preview("s1", "chat", 42, 8).isEmpty())
    }

    @Test
    fun `replaceTail stores, keeps up to the anchor and replaces the rest`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("a", "b", "c"), "c1", max = 10)
        assertEquals(listOf("a", "b", "c"), ids())
        assertEquals("c1", cursor())
        assertEquals("""{"id":"b"}""", cache.read("s1", "ses_1").entries[1].json)

        cache.write("s1", "ses_1", "b", entries("c2", "d"), "c1", max = 10)
        assertEquals(listOf("a", "b", "c2", "d"), ids())
        assertEquals("c1", cursor())

        // An anchor that is not stored restarts the session.
        cache.write("s1", "ses_1", "gone", entries("x"), "c9", max = 10)
        assertEquals(listOf("x"), ids())
        assertEquals("c9", cursor())

        // No anchor: everything is replaced.
        cache.write("s1", "ses_1", null, emptyList(), null, max = 10)
        assertEquals(emptyList<String>(), ids())
        assertNull(cursor())
    }

    @Test
    fun `replaceTail beyond the cap keeps the newest entries and drops the cursor`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("a", "b", "c"), "c1", max = 4)
        cache.write("s1", "ses_1", "c", entries("d", "e"), "c1", max = 4)

        assertEquals(listOf("b", "c", "d", "e"), ids())
        assertNull(cursor())

        // Exactly at the cap nothing is dropped.
        cache.write("s1", "ses_2", null, entries("a", "b"), "c2", max = 2)
        assertEquals(listOf("a", "b"), ids(session = "ses_2"))
        assertEquals("c2", cursor(session = "ses_2"))
    }

    @Test
    fun `prepend adds older entries before the stored ones`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("c", "d"), "c1", max = 10)
        cache.prepend("s1", "ses_1", entries("a", "b"), "c0", max = 10)
        assertEquals(listOf("a", "b", "c", "d"), ids())
        assertEquals("c0", cursor())

        // Negative seqs keep their order through another prepend and a later sync.
        cache.prepend("s1", "ses_1", entries("y", "z"), null, max = 10)
        cache.write("s1", "ses_1", "c", entries("n"), null, max = 10)
        assertEquals(listOf("y", "z", "a", "b", "c", "n"), ids())

        // On an empty session the entries start at seq 0.
        cache.prepend("s1", "ses_2", entries("p"), "c5", max = 10)
        cache.write("s1", "ses_2", "p", entries("q"), "c5", max = 10)
        assertEquals(listOf("p", "q"), ids(session = "ses_2"))
    }

    @Test
    fun `the session's updated time is stored and kept while paging older history`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("c", "d"), "c1", max = 10, updatedAt = 1234.0)
        assertEquals(1234.0, cache.read("s1", "ses_1").updatedAt)

        // Older pages do not change the session, so its sync stamp survives them.
        cache.prepend("s1", "ses_1", entries("a", "b"), "c0", max = 10)
        assertEquals(1234.0, cache.read("s1", "ses_1").updatedAt)

        cache.write("s1", "ses_1", "c", entries("e"), null, max = 10, updatedAt = null)
        assertNull(cache.read("s1", "ses_1").updatedAt)
    }

    @Test
    fun `prepend at the cap keeps the newest part of the page and drops the cursor`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("c", "d"), "c1", max = 3)
        cache.prepend("s1", "ses_1", entries("a", "b"), "c0", max = 3)

        assertEquals(listOf("b", "c", "d"), ids())
        assertNull(cursor())

        // A full cache takes nothing more.
        cache.prepend("s1", "ses_1", entries("x"), "c9", max = 3)
        assertEquals(listOf("b", "c", "d"), ids())
        assertNull(cursor())
    }

    @Test
    fun `only the most recently synced sessions are kept`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("a"), null, max = 10)
        cache.write("s1", "ses_2", null, entries("b"), null, max = 10)
        cache.write("s2", "ses_9", null, entries("z"), null, max = 10)
        cache.write("s1", "ses_3", null, entries("c"), null, max = 10)

        assertEquals(emptyList<String>(), ids(session = "ses_1"))
        assertEquals(listOf("b"), ids(session = "ses_2"))
        assertEquals(listOf("c"), ids(session = "ses_3"))
        // Other servers are counted separately.
        assertEquals(listOf("z"), ids(server = "s2", session = "ses_9"))
    }

    @Test
    fun `a revision names the stored transcript until it changes`() = runBlocking {
        assertNull(cache.revision("s1", "ses_1"))
        val written = cache.write("s1", "ses_1", null, entries("a", "b"), "c1", max = 10)
        assertNotNull(written)
        assertEquals(written, cache.revision("s1", "ses_1"))
        // Reading what was written, any number of times, is the same revision.
        assertEquals(written, cache.read("s1", "ses_1").revision)
        assertEquals(written, cache.read("s1", "ses_1").revision)

        val appended = cache.write("s1", "ses_1", "b", entries("c"), "c1", max = 10)
        assertNotEquals(written, appended)
        assertEquals(appended, cache.revision("s1", "ses_1"))
        val prepended = cache.prepend("s1", "ses_1", entries("y", "z"), null, max = 10)
        assertNotEquals(appended, prepended)
        assertEquals(prepended, cache.read("s1", "ses_1").revision)

        // A session only read gets its revision from the read.
        cache.write("s2", "ses_1", null, entries("x"), null, max = 10)
        val other = RoomMessageCache({ db.messages() }, keepSessions = 2, clock = { ++now })
        assertNull(other.revision("s2", "ses_1"))
        assertEquals(other.read("s2", "ses_1").revision, other.revision("s2", "ses_1"))
        // The same session id on another server is another transcript.
        assertNotEquals(cache.revision("s1", "ses_1"), cache.revision("s2", "ses_1"))
    }

    @Test
    fun `a write that did not find its anchor vouches for nothing`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("a", "b"), "c1", max = 10)

        // The session then holds only what was written, not what the caller built on.
        assertNull(cache.write("s1", "ses_1", "gone", entries("x"), "c9", max = 10))
        assertNull(cache.revision("s1", "ses_1"))
        assertEquals(listOf("x"), ids())
        assertNotNull(cache.revision("s1", "ses_1"))

        // Older entries for a session that is not stored anymore.
        assertNull(cache.prepend("s1", "ses_9", entries("p"), "c5", max = 10))
        assertNull(cache.revision("s1", "ses_9"))
    }

    @Test
    fun `evicted and cleared sessions lose their revision`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("a"), null, max = 10)
        cache.write("s1", "ses_2", null, entries("b"), null, max = 10)
        val kept = cache.revision("s1", "ses_2")
        cache.write("s2", "ses_1", null, entries("z"), null, max = 10)
        val other = cache.revision("s2", "ses_1")
        assertNotNull(cache.revision("s1", "ses_1"))

        // The third session of the server evicts the first one.
        cache.write("s1", "ses_3", null, entries("c"), null, max = 10)
        assertNull(cache.revision("s1", "ses_1"))
        assertEquals(kept, cache.revision("s1", "ses_2"))
        assertEquals(other, cache.revision("s2", "ses_1"))

        cache.clearServer("s1")
        assertNull(cache.revision("s1", "ses_2"))
        assertNull(cache.revision("s1", "ses_3"))
        assertEquals(other, cache.revision("s2", "ses_1"))
    }

    @Test
    fun `a failed write or read drops the session and its revision`() = runBlocking {
        var failing = false
        val flaky = RoomMessageCache({ if (failing) error("disk full") else db.messages() }, keepSessions = 2, clock = { ++now })
        flaky.write("s1", "ses_1", null, entries("a", "b"), "c1", max = 10)
        flaky.write("s1", "ses_2", null, entries("k"), null, max = 10)
        assertNotNull(flaky.revision("s1", "ses_1"))

        failing = true
        assertNull(flaky.write("s1", "ses_1", "b", entries("c"), "c1", max = 10))
        assertNull(flaky.revision("s1", "ses_1"))
        assertNull(flaky.read("s1", "ses_2").revision)
        assertNull(flaky.revision("s1", "ses_2"))

        failing = false
        assertNotNull(flaky.read("s1", "ses_1").revision)
    }

    @Test
    fun `clearServer forgets only that server`() = runBlocking {
        cache.write("s1", "ses_1", null, entries("a", "b"), "c1", max = 10)
        cache.write("s2", "ses_1", null, entries("x"), "c2", max = 10)

        cache.clearServer("s1")

        assertTrue(ids().isEmpty())
        assertNull(cursor())
        assertEquals(listOf("x"), ids(server = "s2"))
        assertEquals("c2", cursor(server = "s2"))
    }
}
