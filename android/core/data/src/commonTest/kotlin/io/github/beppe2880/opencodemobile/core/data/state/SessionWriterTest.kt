package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SessionWriterTest {

    private val store = InMemorySessionStore()

    private suspend fun stored(vararg ids: String, serverId: String = S) {
        store.writeList(serverId, ALL, ids.map { testSession(it) }, wholeList())
        store.written.clear()
    }

    /** A writer and the shared state it stores, wired as in the app. */
    private fun shared(writer: SessionWriter, saved: () -> Boolean = { true }) =
        SessionProjection(writes = writer, isSaved = { saved() }).also { writer.snapshots = it }

    @Test
    fun changesOfOneSessionWaitTogetherAndOnlyTheLastIsWritten() = runTest {
        stored("a", "b")
        val writer = SessionWriter(store, backgroundScope)

        writer.update(S, testSession("a", title = "one"))
        writer.update(S, testSession("a", title = "two"))
        writer.update(S, testSession("b", title = "b2"))
        advanceTimeBy(499)
        assertTrue(store.applied.isEmpty())
        advanceTimeBy(2)

        assertEquals(listOf(listOf("a", "b") to emptyList<String>()), store.applied)
        assertEquals("two", store.sessions.getValue(S to "a").title)
    }

    @Test
    fun aSteadyFlowOfChangesIsStillWrittenByTheDeadline() = runTest {
        stored("a")
        val writer = SessionWriter(store, backgroundScope, debounceMillis = 500, maxDelayMillis = 2_000)

        // A change every 300 ms never leaves the quiet time a debounce alone would wait for.
        repeat(10) { i ->
            writer.update(S, testSession("a", title = "v$i"))
            advanceTimeBy(300)
        }

        assertEquals(1, store.applied.size)
        assertEquals("v6", store.sessions.getValue(S to "a").title)
        advanceTimeBy(2_001)
        assertEquals("v9", store.sessions.getValue(S to "a").title)
    }

    @Test
    fun aDeletionOrARenameIsWrittenAtOnceWithWhatWaitsAndIsNeverUndone() = runTest {
        stored("a", "b", "c")
        val writer = SessionWriter(store, backgroundScope)

        writer.update(S, testSession("b", title = "waiting"))
        writer.delete(S, "a")
        // Computed before the deletion was known.
        writer.update(S, testSession("a", title = "ghost"))
        runCurrent()

        assertEquals(listOf(listOf("b") to listOf("a")), store.applied)
        assertNull(store.sessions[S to "a"])
        assertEquals(listOf("b", "c"), store.lists.getValue(S to ALL))

        writer.update(S, testSession("c", title = "renamed"), urgent = true)
        runCurrent()
        assertEquals("renamed", store.sessions.getValue(S to "c").title)
    }

    @Test
    fun aListReadBeforeARenameAndADeletionIsStoredWithThemWhenItsTurnComes() = runTest {
        stored("a", "b", "c")
        val writer = SessionWriter(store, backgroundScope)
        val projection = shared(writer)
        val ticket = projection.begin(S)
        // The answer of the server, as it was committed: both sessions, with their old titles.
        val answer = projection.sessionsRead(ticket, listOf(testSession("a"), testSession("b"), testSession("c")))
        // A write is in progress, so the list waits for its turn.
        store.applyGate = CompletableDeferred()
        writer.update(S, testSession("c", title = "busy"), urgent = true)
        runCurrent()
        val list = launch { writer.writeList(S, ALL, answer, fullPage()) }
        runCurrent()

        // Meanwhile: renamed and deleted, both written at once, before the list gets its turn.
        projection.onEvent(S, ServerEvent.SessionChanged("a", change = ServerEvent.SessionChange.Renamed("Renamed")))
        projection.onEvent(S, ServerEvent.SessionChanged("b", deleted = true))
        store.applyGate!!.complete(Unit)
        store.applyGate = null
        list.join()
        runCurrent()

        // The list did not put the old title or the deleted session back, in either order of the two writes.
        assertEquals("Renamed", store.sessions.getValue(S to "a").title)
        assertNull(store.sessions[S to "b"])
        assertEquals(listOf("a", "c"), store.lists.getValue(S to ALL))
        assertEquals(listOf(S to listOf("Renamed", "c")), store.written)
    }

    @Test
    fun aChangeThatWaitedThroughANewerListDoesNotPutTheOlderRowBack() = runTest {
        stored("a")
        val writer = SessionWriter(store, backgroundScope)
        val projection = shared(writer)
        projection.sessionRead(projection.begin(S), testSession("a", title = "Old"))
        runCurrent()
        advanceTimeBy(1_000)
        store.applied.clear()

        // An update with the old row waits (not urgent)...
        writer.update(S, testSession("a", title = "Old", updatedAt = 11))
        // ...while a newer list is read and stored first.
        val fresh = projection.sessionsRead(projection.begin(S), listOf(testSession("a", title = "Fresh", updatedAt = 20)))
        writer.writeList(S, ALL, fresh, fullPage())
        assertEquals("Fresh", store.sessions.getValue(S to "a").title)

        advanceTimeBy(3_000)

        // What waited is written as memory knows the session now, not as it was when it started waiting.
        assertEquals("Fresh", store.sessions.getValue(S to "a").title)
        assertEquals(20L, store.sessions.getValue(S to "a").updatedAt)
    }

    @Test
    fun aDeletionStillWaitingToBeStoredKeepsItsSessionOutOfAList() = runTest {
        stored("a", "b")
        val writer = SessionWriter(store, backgroundScope, retryDelaysMillis = emptyList())
        store.failing = true
        writer.delete(S, "a")
        runCurrent()
        assertEquals(1, writer.waiting)

        // Memory forgot the deletion long ago (as after many others); the store still has to learn it.
        store.failing = false
        writer.writeList(S, ALL, listOf(testSession("a"), testSession("b")), fullPage())

        assertEquals(listOf("b"), store.lists.getValue(S to ALL))
    }

    @Test
    fun aWriteThatIsCancelledGivesBackWhatItDidNotStoreWithoutUndoingNewerChanges() = runTest {
        stored("a", "b", "c")
        val writer = SessionWriter(store, backgroundScope, retryDelaysMillis = emptyList())
        // A deletion already waits (the store refused it once) when two updates join it.
        store.failing = true
        writer.delete(S, "c")
        runCurrent()
        store.failing = false
        store.applyGate = CompletableDeferred()
        writer.update(S, testSession("a", title = "first"))
        writer.update(S, testSession("b", title = "kept"))
        val flushing = launch { writer.flush() }
        runCurrent()
        // The write has taken all three and waits in the store. A newer change of `a` arrives.
        assertEquals(0, writer.waiting)
        writer.update(S, testSession("a", title = "newer"))

        flushing.cancelAndJoin()
        store.applyGate = null
        assertTrue(store.applied.isEmpty())
        assertEquals(3, writer.waiting)

        advanceTimeBy(3_000)

        // Nothing was lost, and the newer change was not replaced by the one given back.
        assertEquals("newer", store.sessions.getValue(S to "a").title)
        assertEquals("kept", store.sessions.getValue(S to "b").title)
        assertNull(store.sessions[S to "c"])
        assertEquals(0, writer.waiting)
    }

    @Test
    fun aStoreThatKeepsFailingIsRetriedAFewTimesThenOnlyWithTheNextWriteAndLosesNoDeletion() = runTest {
        stored("a", "b")
        val writer = SessionWriter(store, backgroundScope, retryDelaysMillis = listOf(1_000, 5_000))
        store.failing = true
        writer.update(S, testSession("b", title = "also kept"))
        writer.delete(S, "a")
        runCurrent()
        assertEquals(1, store.attempts)
        assertEquals(2, writer.waiting)

        // Tried again after 1 s and 5 s, then no more by itself: no loop on a broken store.
        advanceTimeBy(1_001)
        assertEquals(2, store.attempts)
        advanceTimeBy(5_001)
        assertEquals(3, store.attempts)
        advanceTimeBy(3_600_000)
        assertEquals(3, store.attempts)
        // Neither the deletion nor the update was given up.
        assertEquals(2, writer.waiting)

        // The store works again; the next thing there is to write takes everything with it.
        store.failing = false
        writer.update(S, testSession("b", title = "latest"))
        advanceTimeBy(600)

        assertNull(store.sessions[S to "a"])
        assertEquals("latest", store.sessions.getValue(S to "b").title)
        assertEquals(0, writer.waiting)
    }

    @Test
    fun whatWaitsIsBoundedAndDeletionsGoLast() = runTest {
        val writer = SessionWriter(store, backgroundScope, retryDelaysMillis = emptyList(), maxPending = 3)
        store.failing = true
        writer.delete(S, "gone")
        repeat(10) { writer.update(S, testSession("s$it")) }
        runCurrent()
        advanceTimeBy(10_000)

        assertEquals(3, writer.waiting)
        store.failing = false
        stored("gone")
        writer.flush()
        assertNull(store.sessions[S to "gone"])
    }

    @Test
    fun aSessionTheServerHasAgainIsNotDeletedByADeletionThatWaited() = runTest {
        stored("a")
        val writer = SessionWriter(store, backgroundScope, retryDelaysMillis = emptyList())
        val projection = shared(writer)
        store.failing = true
        // A 404 that turned out wrong: the next read finds the session.
        projection.sessionGone(projection.begin(S), "a")
        runCurrent()
        projection.sessionRead(projection.begin(S), testSession("a", title = "Still here"))
        store.failing = false
        writer.flush()

        assertEquals("Still here", store.sessions.getValue(S to "a").title)
    }

    @Test
    fun leavingTheForegroundWritesWhatWaitsAndARemovedServerIsNeverWrittenAgain() = runTest {
        stored("a")
        stored("x", serverId = "other")
        var saved = true
        val writer = SessionWriter(store, backgroundScope)
        val projection = shared(writer) { saved }
        val ticket = projection.begin(S)
        projection.sessionRead(projection.begin(S), testSession("a"))
        runCurrent()
        advanceTimeBy(3_000)

        writer.update(S, testSession("a", title = "flushed"))
        projection.renamed(S, "a", "flushed")
        writer.flush()
        assertEquals("flushed", store.sessions.getValue(S to "a").title)

        // A write is in progress when the server is removed.
        store.applyGate = CompletableDeferred()
        projection.renamed(S, "a", "in progress")
        runCurrent()
        saved = false
        projection.forgetServer(S)
        val clearing = launch { writer.clearServer(S) }
        runCurrent()
        store.applyGate!!.complete(Unit)
        store.applyGate = null
        clearing.join()
        // An answer of the removed server that was still on its way, and what it would have stored.
        val late = projection.sessionsRead(ticket, listOf(testSession("late")))
        writer.writeList(S, ALL, late, wholeList())
        writer.update(S, testSession("a", title = "late"))
        writer.delete(S, "a")
        advanceTimeBy(10_000)

        assertTrue(store.sessions.keys.none { it.first == S })
        assertTrue(store.lists.keys.none { it.first == S })
        assertEquals(0, writer.waiting)
        assertEquals("x", store.sessions.getValue("other" to "x").id)
    }

    private companion object {
        const val S = "server"
        const val ALL = "sessions:"
    }
}
