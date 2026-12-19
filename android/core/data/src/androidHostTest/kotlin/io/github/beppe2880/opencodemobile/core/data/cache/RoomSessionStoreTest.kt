package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Room
import io.github.beppe2880.opencodemobile.core.data.state.fullPage
import io.github.beppe2880.opencodemobile.core.data.state.testSession
import io.github.beppe2880.opencodemobile.core.data.state.wholeList
import io.github.beppe2880.opencodemobile.core.domain.Session
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomSessionStoreTest {

    private lateinit var db: CacheDatabase
    private var now = 100L
    private lateinit var store: RoomSessionStore

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CacheDatabase::class.java).build()
        store = RoomSessionStore({ db.sessions() }, keepLists = 3, clock = { now++ })
    }

    @After
    fun tearDown() = db.close()

    /** Newest first, as the server lists them: `s0` was updated last. */
    private fun page(count: Int, prefix: String = "s") = List(count) { testSession("$prefix$it", updatedAt = 1_000L - it) }

    /** A page of [limit] the server answered with [rows], with or without a cursor to more. */
    private fun served(rows: List<Session>, limit: Int, received: Int = rows.size, hasMore: Boolean = false) =
        ListPage.of(rows, limit, received, hasMore)

    @Test
    fun `a session is stored once and every list shows its latest version`() = runBlocking {
        assertNull(store.readList("srv", ALL))
        store.writeList("srv", ALL, page(3), wholeList())
        store.writeList("srv", REPO, listOf(testSession("s1", title = "Renamed in the project list")), wholeList())

        assertEquals(listOf("s0", "s1", "s2"), store.readList("srv", ALL)?.map { it.id })
        assertEquals("Renamed in the project list", store.readList("srv", ALL)!![1].title)
        assertEquals(3, db.sessions().sessions("srv", ALL).size)
        // An empty list that was stored is not a list never stored.
        store.writeList("srv", "sessions:/empty", emptyList(), wholeList())
        assertEquals(emptyList<Any>(), store.readList("srv", "sessions:/empty"))
        assertNull(store.readList("other", ALL))
    }

    @Test
    fun `a short page from the widget or a chat does not shorten the list the app shows`() = runBlocking {
        store.writeList("srv", ALL, page(100), served(page(100), limit = 100))

        // The widget asks for 30: the newest, one of them new and one renamed; s5 was deleted meanwhile.
        val short = listOf(testSession("new", updatedAt = 2_000), testSession("s0", title = "Renamed", updatedAt = 1_000)) +
            page(100).subList(1, 30).filterNot { it.id == "s5" }
        // Thirty rows for a limit of thirty and no cursor: an older server has none, so the page says nothing of what follows.
        store.writeList("srv", ALL, short, served(short, limit = 30))

        val stored = store.readList("srv", ALL)!!
        // Everything the page does not reach stays; what it should have listed and does not is no ghost.
        assertEquals(100, stored.size)
        assertEquals(listOf("new", "s0", "s1"), stored.take(3).map { it.id })
        assertEquals("Renamed", stored[1].title)
        assertTrue(stored.any { it.id == "s98" })
        assertTrue(stored.none { it.id == "s5" })

        // Fewer rows than asked and no cursor: that is the whole list, however short the question was.
        store.writeList("srv", ALL, page(2), served(page(2), limit = 30))
        assertEquals(listOf("s0", "s1"), store.readList("srv", ALL)?.map { it.id })
        // Sessions no list holds any more are not kept.
        assertEquals(2, db.sessions().sessionIds("srv").size)
    }

    @Test
    fun `what a page says of the list comes from the rows received and the cursor`() {
        val rows = page(30)
        // All of the list only with fewer rows than asked, no cursor and every row decoded.
        assertTrue(served(rows, limit = 100).complete)
        assertFalse(served(rows, limit = 30).complete)
        assertFalse(served(rows, limit = 100, hasMore = true).complete)
        assertFalse(served(rows, limit = 100, received = 31).complete)
        assertTrue(served(emptyList(), limit = 100).complete)

        // How far it reached is only said by a page in the server's order with every row decoded.
        assertEquals(971L, served(rows, limit = 30).reach)
        assertNull(served(rows, limit = 30, received = 31).reach)
        assertTrue(served(rows, limit = 30, received = 31).lossy)
        assertNull(served(rows.reversed(), limit = 30).reach)
        assertNull(served(emptyList(), limit = 30, received = 2).reach)
    }

    @Test
    fun `sessions updated at the same moment as the last row of a short page are kept`() = runBlocking {
        // Three sessions share the timestamp the short page ends on.
        val full = page(10).map { if (it.id in setOf("s4", "s5", "s6")) it.copy(updatedAt = 500) else it }
            .sortedByDescending { it.updatedAt }
        store.writeList("srv", ALL, full, served(full, limit = 10))
        // The page reaches one of the three: the others may be the next rows, not deleted ones.
        val short = full.filter { it.updatedAt > 500 } + full.first { it.updatedAt == 500L }
        store.writeList("srv", ALL, short, served(short, limit = short.size))

        val stored = store.readList("srv", ALL)!!.map { it.id }
        assertTrue(listOf("s4", "s5", "s6").all { it in stored })
        assertEquals(10, stored.size)
    }

    @Test
    fun `a page with rows that did not decode infers no deletion and replaces nothing`() = runBlocking {
        store.writeList("srv", ALL, page(100), served(page(100), limit = 100))

        // The widget's page, one of its rows of a kind this client cannot read: s3 is missing from what decoded.
        val short = page(100).take(30).filterNot { it.id == "s3" }
        store.writeList("srv", ALL, short, served(short, limit = 30, received = 30))
        assertTrue(store.readList("srv", ALL)!!.any { it.id == "s3" })
        assertEquals(100, store.readList("srv", ALL)!!.size)

        // The same for the app's own full page: what did not decode is not known to be gone.
        val lossy = page(100).filterNot { it.id == "s7" }.map { if (it.id == "s0") it.copy(title = "Still updated") else it }
        store.writeList("srv", ALL, lossy, served(lossy, limit = 100, received = 100))
        val stored = store.readList("srv", ALL)!!
        assertEquals(100, stored.size)
        assertTrue(stored.any { it.id == "s7" })
        assertEquals("Still updated", stored.first().title)

        // A page that is not in the order the reach is read from infers nothing either.
        val unordered = page(100).take(30).filterNot { it.id == "s9" }.reversed()
        store.writeList("srv", ALL, unordered, served(unordered, limit = unordered.size))
        assertTrue(store.readList("srv", ALL)!!.any { it.id == "s9" })
    }

    @Test
    fun `the rows a screen shows replace the stored list and keep its page size`() = runBlocking {
        store.writeList("srv", ALL, page(100), fullPage())
        // Changed by events: one more row than a page.
        store.writeList("srv", ALL, listOf(testSession("created", updatedAt = 2_000)) + page(100), ListPage.Rows)
        assertEquals(101, store.readList("srv", ALL)?.size)

        // The next page from the server is the list again, not an addition to the longer one.
        store.writeList("srv", ALL, page(100), fullPage())
        assertEquals(100, store.readList("srv", ALL)?.size)
    }

    @Test
    fun `storing a list again writes only the sessions and the order that changed`() = runBlocking {
        val writes = mutableListOf<String>()
        val counting = RoomSessionStore({ CountingDao(db.sessions(), writes) }, keepLists = 3, clock = { now++ })
        counting.writeList("srv", ALL, page(50), wholeList())
        assertEquals(listOf("sessions 50", "entries 50"), writes)
        writes.clear()

        // The same rows again, as a screen stores them after an event that changed one title.
        counting.writeList("srv", ALL, page(50).map { if (it.id == "s7") it.copy(title = "Renamed") else it }, ListPage.Rows)
        assertEquals(listOf("sessions 1"), writes)
        writes.clear()

        counting.writeList("srv", ALL, page(50), wholeList())
        counting.writeList("srv", ALL, page(50), wholeList())
        assertEquals(listOf("sessions 1"), writes)
        writes.clear()

        // A change that is none (the same row again) writes nothing at all.
        counting.apply("srv", listOf(page(50)[3]), emptyList())
        assertTrue(writes.isEmpty())
        assertEquals(50, counting.readList("srv", ALL)?.size)
    }

    /** Counts the rows each write touches; everything else is the database's own DAO. */
    private class CountingDao(private val dao: SessionStoreDao, private val writes: MutableList<String>) : SessionStoreDao() {
        override suspend fun list(serverId: String, key: String) = dao.list(serverId, key)
        override suspend fun sessions(serverId: String, key: String) = dao.sessions(serverId, key)
        override suspend fun sessionIds(serverId: String) = dao.sessionIds(serverId)
        override suspend fun sessionsById(serverId: String, sessionIds: List<String>) = dao.sessionsById(serverId, sessionIds)
        override suspend fun entriesOf(serverId: String, sessionIds: List<String>) = dao.entriesOf(serverId, sessionIds)
        override suspend fun deleteEntry(serverId: String, key: String, sessionId: String) = dao.deleteEntry(serverId, key, sessionId)
        override suspend fun legacyLists(serverId: String) = dao.legacyLists(serverId)
        override suspend fun deleteLegacyLists(serverId: String) = dao.deleteLegacyLists(serverId)
        override suspend fun upsertSessions(sessions: List<SessionEntity>) {
            writes += "sessions ${sessions.size}"
            dao.upsertSessions(sessions)
        }
        override suspend fun updateSessions(sessions: List<SessionEntity>): Int {
            writes += "updates ${sessions.size}"
            return dao.updateSessions(sessions)
        }
        override suspend fun upsertList(list: SessionListEntity) = dao.upsertList(list)
        override suspend fun insertEntries(entries: List<SessionListEntryEntity>) {
            writes += "entries ${entries.size}"
            dao.insertEntries(entries)
        }
        override suspend fun deleteEntries(serverId: String, key: String) = dao.deleteEntries(serverId, key)
        override suspend fun deleteEntriesOf(serverId: String, sessionIds: List<String>) = dao.deleteEntriesOf(serverId, sessionIds)
        override suspend fun deleteSessions(serverId: String, sessionIds: List<String>) = dao.deleteSessions(serverId, sessionIds)
        override suspend fun staleLists(serverId: String, keep: Int) = dao.staleLists(serverId, keep)
        override suspend fun deleteLists(serverId: String, keys: List<String>) = dao.deleteLists(serverId, keys)
        override suspend fun deleteEntriesOfLists(serverId: String, keys: List<String>) = dao.deleteEntriesOfLists(serverId, keys)
        override suspend fun deleteOrphans(serverId: String) = dao.deleteOrphans(serverId)
        override suspend fun clearSessions(serverId: String) = dao.clearSessions(serverId)
        override suspend fun clearLists(serverId: String) = dao.clearLists(serverId)
        override suspend fun clearEntries(serverId: String) = dao.clearEntries(serverId)
    }

    @Test
    fun `single changes update one row, delete from every list and never add a row`() = runBlocking {
        store.writeList("srv", ALL, page(3), wholeList())
        store.writeList("srv", REPO, page(2), wholeList())
        store.writeList("other", ALL, page(3), wholeList())

        assertTrue(store.apply("srv", updates = listOf(testSession("s1", title = "Renamed"), testSession("subagent")), deletes = listOf("s0")))

        assertEquals(listOf("s1", "s2"), store.readList("srv", ALL)?.map { it.id })
        assertEquals(listOf("s1"), store.readList("srv", REPO)?.map { it.id })
        assertEquals("Renamed", store.readList("srv", REPO)!!.single().title)
        assertEquals(3, store.readList("other", ALL)?.size)
        assertFalse("subagent" in db.sessions().sessionIds("srv"))
    }

    @Test
    fun `a session that moved leaves the lists of the folders it is no longer in`() = runBlocking {
        store.writeList("srv", ALL, page(3), wholeList())
        store.writeList("srv", REPO, page(3), wholeList())
        store.writeList("srv", SessionStore.key("/elsewhere/"), listOf(testSession("there", directory = "/elsewhere")), wholeList())

        // Moved to a worktree: no longer a session of /repo, now one of /elsewhere.
        store.apply("srv", listOf(page(3)[1].copy(directory = "/elsewhere")), emptyList())

        assertEquals(listOf("s0", "s2"), store.readList("srv", REPO)?.map { it.id })
        // Still a session of the server, in the list of every folder.
        assertEquals(listOf("s0", "s1", "s2"), store.readList("srv", ALL)?.map { it.id })
        assertEquals("/elsewhere", store.readList("srv", ALL)!![1].directory)
        assertEquals(listOf("srv" to ALL), db.sessions().entriesOf("srv", listOf("s1")).map { it.serverId to it.listKey })
        // The same folder written another way is the same folder.
        store.apply("srv", listOf(testSession("there", directory = "/elsewhere/")), emptyList())
        assertEquals(listOf("there"), store.readList("srv", SessionStore.key("/elsewhere/"))?.map { it.id })
    }

    @Test
    fun `a stored list never shows a session that is in another folder now`() = runBlocking {
        store.writeList("srv", REPO, page(3), wholeList())
        // Moved while its membership could not follow: written through another list of the same session.
        store.writeList("srv", ALL, listOf(page(3)[1].copy(directory = "/elsewhere")), wholeList())

        assertEquals(listOf("s0", "s2"), store.readList("srv", REPO)?.map { it.id })
        assertEquals(listOf("s1"), store.readList("srv", ALL)?.map { it.id })
    }

    @Test
    fun `archived sessions leave the stored lists and come back when restored`() = runBlocking {
        store.writeList("srv", ALL, page(2), wholeList())
        store.apply("srv", listOf(page(2)[0].copy(archivedAt = 5)), emptyList())
        assertEquals(listOf("s1"), store.readList("srv", ALL)?.map { it.id })
        store.apply("srv", listOf(page(2)[0]), emptyList())
        assertEquals(listOf("s0", "s1"), store.readList("srv", ALL)?.map { it.id })
    }

    @Test
    fun `only the most recently saved lists are kept and a removed server leaves nothing`() = runBlocking {
        for (directory in listOf("/a", "/b", "/c", "/d")) {
            store.writeList("srv", "sessions:$directory", listOf(testSession("in$directory", directory = directory)), wholeList())
        }
        store.writeList("other", ALL, page(1), wholeList())

        assertNull(store.readList("srv", "sessions:/a"))
        assertEquals(listOf("in/d"), store.readList("srv", "sessions:/d")?.map { it.id })
        assertFalse("in/a" in db.sessions().sessionIds("srv"))

        store.clearServer("srv")
        assertNull(store.readList("srv", "sessions:/d"))
        assertEquals(1, store.readList("other", ALL)?.size)
    }

    @Test
    fun `lists stored as documents by earlier versions are moved over once, the newest copy of a session winning`() = runBlocking {
        val old = page(3)
        // The same session in three documents: the one saved last has its latest title, whatever order they are read in.
        db.lists().upsert(ListCacheEntity("srv", "sessions:/z", SessionListCodec.encodeSessions(listOf(old[0].copy(title = "Newest"))), savedAt = 9))
        db.lists().upsert(ListCacheEntity("srv", ALL, SessionListCodec.encodeSessions(old), savedAt = 7))
        db.lists().upsert(ListCacheEntity("srv", "sessions:/a", SessionListCodec.encodeSessions(listOf(old[0].copy(title = "Oldest"))), savedAt = 5))
        db.lists().upsert(ListCacheEntity("srv", REPO, "not json", savedAt = 8))
        db.lists().upsert(ListCacheEntity("srv", ListCache.PROJECTS_KEY, "[]", savedAt = 10))

        val moved = store.readList("srv", ALL)!!
        assertEquals(listOf("s0", "s1", "s2"), moved.map { it.id })
        assertEquals("Newest", moved.first().title)
        // An unreadable one is dropped; the projects keep their place.
        assertNull(store.readList("srv", REPO))
        assertTrue(db.sessions().legacyLists("srv").isEmpty())
        assertEquals("[]", db.lists().read("srv", ListCache.PROJECTS_KEY))

        // A deletion right after the update also reaches a list nobody read yet.
        db.lists().upsert(ListCacheEntity("late", ALL, SessionListCodec.encodeSessions(old), savedAt = 7))
        assertTrue(store.apply("late", emptyList(), listOf("s0")))
        assertEquals(listOf("s1", "s2"), store.readList("late", ALL)?.map { it.id })
    }

    @Test
    fun `a document never replaces a session or a list the tables already hold`() = runBlocking {
        val old = page(3)
        db.lists().upsert(ListCacheEntity("srv", ALL, SessionListCodec.encodeSessions(old), savedAt = 7))
        db.lists().upsert(ListCacheEntity("srv", REPO, SessionListCodec.encodeSessions(old.take(1)), savedAt = 8))
        // Written by this version, before the documents were moved (as another process start could).
        val direct = RoomSessionStore({ db.sessions() }, importLegacy = false, clock = { now++ })
        direct.writeList("srv", REPO, listOf(old[0].copy(title = "Written after the update"), old[1]), wholeList())

        assertEquals(listOf("Written after the update", "s1", "s2"), store.readList("srv", ALL)?.map { it.title })
        assertEquals(listOf("s0", "s1"), store.readList("srv", REPO)?.map { it.id })
    }

    @Test
    fun `a move that fails changes nothing, is tried again and gives up only by dropping the documents`() = runBlocking {
        val old = page(3)
        db.lists().upsert(ListCacheEntity("srv", ALL, SessionListCodec.encodeSessions(old), savedAt = 7))
        db.lists().upsert(ListCacheEntity("srv", REPO, SessionListCodec.encodeSessions(old.take(2)), savedAt = 8))
        // After the first document was written.
        var failAt = 2
        val flaky = RoomSessionStore({ FailingImport(db.sessions()) { failAt } }, clock = { now++ })

        // The move fails half way: nothing of it stays, and the documents are still there.
        assertNull(flaky.readList("srv", ALL))
        assertTrue(db.sessions().sessionIds("srv").isEmpty())
        assertEquals(2, db.sessions().legacyLists("srv").size)
        // A deletion waits rather than be forgotten by a list that is still a document.
        assertFalse(flaky.apply("srv", emptyList(), listOf("s0")))

        // Tried again at the next call: it works now, and is not repeated after that.
        failAt = 0
        assertEquals(listOf("s0", "s1", "s2"), flaky.readList("srv", ALL)?.map { it.id })
        assertEquals(listOf("s0", "s1"), flaky.readList("srv", REPO)?.map { it.id })
        assertTrue(db.sessions().legacyLists("srv").isEmpty())

        // Documents that can never be moved are dropped after a few tries, so nothing is tried for ever.
        db.lists().upsert(ListCacheEntity("stuck", ALL, SessionListCodec.encodeSessions(old), savedAt = 7))
        failAt = 1
        repeat(2) { assertNull(flaky.readList("stuck", ALL)) }
        assertEquals(1, db.sessions().legacyLists("stuck").size)
        assertNull(flaky.readList("stuck", ALL))
        assertTrue(db.sessions().legacyLists("stuck").isEmpty())
        assertTrue(flaky.apply("stuck", emptyList(), listOf("s0")))
    }

    /** A DAO whose move of the old lists fails at document [failAt] (never at 0), inside the transaction. */
    private class FailingImport(private val dao: SessionStoreDao, private val failAt: () -> Int) : SessionStoreDao() {
        override suspend fun importLegacy(serverId: String, decode: (String) -> List<SessionEntity>?, keepLists: Int) {
            var documents = 0
            dao.importLegacy(
                serverId,
                { json ->
                    if (++documents == failAt()) throw IllegalStateException("disk full")
                    decode(json)
                },
                keepLists,
            )
        }
        override suspend fun read(serverId: String, key: String) = dao.read(serverId, key)
        override suspend fun apply(serverId: String, updates: List<SessionEntity>, deletes: List<String>) = dao.apply(serverId, updates, deletes)
        override suspend fun clear(serverId: String) = dao.clear(serverId)
        override suspend fun list(serverId: String, key: String) = dao.list(serverId, key)
        override suspend fun sessions(serverId: String, key: String) = dao.sessions(serverId, key)
        override suspend fun sessionIds(serverId: String) = dao.sessionIds(serverId)
        override suspend fun sessionsById(serverId: String, sessionIds: List<String>) = dao.sessionsById(serverId, sessionIds)
        override suspend fun entriesOf(serverId: String, sessionIds: List<String>) = dao.entriesOf(serverId, sessionIds)
        override suspend fun deleteEntry(serverId: String, key: String, sessionId: String) = dao.deleteEntry(serverId, key, sessionId)
        override suspend fun legacyLists(serverId: String) = dao.legacyLists(serverId)
        override suspend fun deleteLegacyLists(serverId: String) = dao.deleteLegacyLists(serverId)
        override suspend fun upsertSessions(sessions: List<SessionEntity>) = dao.upsertSessions(sessions)
        override suspend fun updateSessions(sessions: List<SessionEntity>) = dao.updateSessions(sessions)
        override suspend fun upsertList(list: SessionListEntity) = dao.upsertList(list)
        override suspend fun insertEntries(entries: List<SessionListEntryEntity>) = dao.insertEntries(entries)
        override suspend fun deleteEntries(serverId: String, key: String) = dao.deleteEntries(serverId, key)
        override suspend fun deleteEntriesOf(serverId: String, sessionIds: List<String>) = dao.deleteEntriesOf(serverId, sessionIds)
        override suspend fun deleteSessions(serverId: String, sessionIds: List<String>) = dao.deleteSessions(serverId, sessionIds)
        override suspend fun staleLists(serverId: String, keep: Int) = dao.staleLists(serverId, keep)
        override suspend fun deleteLists(serverId: String, keys: List<String>) = dao.deleteLists(serverId, keys)
        override suspend fun deleteEntriesOfLists(serverId: String, keys: List<String>) = dao.deleteEntriesOfLists(serverId, keys)
        override suspend fun deleteOrphans(serverId: String) = dao.deleteOrphans(serverId)
        override suspend fun clearSessions(serverId: String) = dao.clearSessions(serverId)
        override suspend fun clearLists(serverId: String) = dao.clearLists(serverId)
        override suspend fun clearEntries(serverId: String) = dao.clearEntries(serverId)
    }

    private companion object {
        val ALL = SessionStore.key(null)
        val REPO = SessionStore.key("/repo")
    }
}
