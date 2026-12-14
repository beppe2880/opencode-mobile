package io.github.beppe2880.opencodemobile.core.data.cache

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Reads and changes of the stored transcripts that overlap, as coroutines on other threads make them. */
class CacheRevisionsTest {
    private val revisions = CacheRevisions()

    private fun stored(server: String, session: String): Long? {
        val began = revisions.beginChange(server, session)
        return revisions.endChange(server, session, began, asExpected = true, evicted = emptyList())
    }

    @Test
    fun `a read alone keeps the revision and a read across a change gets none`() {
        val written = stored("s1", "a")
        assertNotNull(written)
        assertEquals(written, revisions.endRead("s1", "a", revisions.beginRead()))

        // The change starts during the read: the rows may be those before or after it.
        val reading = revisions.beginRead()
        val changing = revisions.beginChange("s1", "a")
        assertNull(revisions.endRead("s1", "a", reading))
        // The change ends during another read.
        val during = revisions.beginRead()
        val after = revisions.endChange("s1", "a", changing, asExpected = true, evicted = emptyList())
        assertNull(revisions.endRead("s1", "a", during))
        assertNotEquals(written, after)
        assertEquals(after, revisions.current("s1", "a"))
    }

    @Test
    fun `nothing of a server is known while one of its sessions is being stored`() {
        val a = stored("s1", "a")
        val other = stored("s2", "a")
        val changing = revisions.beginChange("s1", "b")

        // The change may be evicting any session of its server.
        assertNull(revisions.current("s1", "a"))
        assertEquals(other, revisions.current("s2", "a"))

        revisions.endChange("s1", "b", changing, asExpected = true, evicted = listOf("a"))
        assertNull(revisions.current("s1", "a"))
        assertNotNull(revisions.current("s1", "b"))
        assertNotEquals(a, revisions.current("s1", "b"))
    }

    @Test
    fun `a read during a change is given up when the change touched the session`() {
        stored("s1", "a")
        val changing = revisions.beginChange("s1", "b")
        // Started and ended inside the change: it saw the rows in one piece, before or after.
        val read = revisions.endRead("s1", "a", revisions.beginRead())
        assertNotNull(read)

        revisions.endChange("s1", "b", changing, asExpected = true, evicted = listOf("a"))

        assertNull(revisions.current("s1", "a"))
    }

    @Test
    fun `two changes of one session at once leave it unknown`() {
        val first = revisions.beginChange("s1", "a")
        val second = revisions.beginChange("s1", "a")
        // Whose rows are stored last is not known: nothing is current while the other one runs,
        // and the one that ends last knows it did not run alone.
        revisions.endChange("s1", "a", second, asExpected = true, evicted = emptyList())
        assertNull(revisions.current("s1", "a"))
        assertNull(revisions.endChange("s1", "a", first, asExpected = true, evicted = emptyList()))
        assertNull(revisions.current("s1", "a"))
    }

    @Test
    fun `a change that did not complete leaves its whole server unknown`() {
        stored("s1", "a")
        val other = stored("s2", "a")
        val changing = revisions.beginChange("s1", "b")

        // Cancelled after it may have evicted other sessions: which ones is not known.
        assertNull(revisions.endChange("s1", sessionId = null, changing, asExpected = false, evicted = emptyList()))

        assertNull(revisions.current("s1", "a"))
        assertNull(revisions.current("s1", "b"))
        assertEquals(other, revisions.current("s2", "a"))
    }

    @Test
    fun `a write that did not build on what its caller read gives no revision`() {
        stored("s1", "a")
        val changing = revisions.beginChange("s1", "a")

        assertNull(revisions.endChange("s1", "a", changing, asExpected = false, evicted = emptyList()))

        assertNull(revisions.current("s1", "a"))
        // The next read tells what is stored now.
        assertNotNull(revisions.endRead("s1", "a", revisions.beginRead()))
    }
}
