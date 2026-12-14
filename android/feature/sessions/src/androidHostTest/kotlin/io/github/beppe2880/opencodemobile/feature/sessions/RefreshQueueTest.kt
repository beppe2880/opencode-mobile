package io.github.beppe2880.opencodemobile.feature.sessions

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RefreshQueueTest {

    @Test
    fun `a burst runs once with everything asked, after the shortest delay`() = runTest {
        val runs = mutableListOf<Set<String>>()
        val queue = RefreshQueue<Set<String>>(backgroundScope, { a, b -> a + b }) { runs += it }

        queue.request(setOf("a"), 1_000)
        advanceTimeBy(400)
        queue.request(setOf("b"), 1_000)
        advanceTimeBy(500)
        assertEquals(emptyList<Set<String>>(), runs)
        advanceTimeBy(200)
        assertEquals(listOf(setOf("a", "b")), runs)

        // An urgent request does not wait for the slower one already asked.
        queue.request(setOf("c"), 1_000)
        queue.request(setOf("d"))
        runCurrent()
        assertEquals(listOf(setOf("a", "b"), setOf("c", "d")), runs)
    }

    @Test
    fun `a request made during a run runs again afterwards`() = runTest {
        val runs = mutableListOf<Set<String>>()
        val gate = CompletableDeferred<Unit>()
        val queue = RefreshQueue<Set<String>>(backgroundScope, { a, b -> a + b }) {
            runs += it
            if (runs.size == 1) gate.await()
        }

        queue.request(setOf("a"))
        runCurrent()
        queue.request(setOf("b"), 300)
        queue.request(setOf("c"), 300)
        gate.complete(Unit)
        advanceTimeBy(200)
        assertEquals(listOf(setOf("a")), runs)
        advanceTimeBy(200)
        assertEquals(listOf(setOf("a"), setOf("b", "c")), runs)
    }

    @Test
    fun `cancel drops what waits and what runs`() = runTest {
        val runs = mutableListOf<Int>()
        val gate = CompletableDeferred<Unit>()
        val queue = RefreshQueue<Int>(backgroundScope, { a, b -> a + b }) {
            gate.await()
            runs += it
        }

        queue.request(1)
        runCurrent()
        queue.request(2, 100)
        queue.cancel()
        gate.complete(Unit)
        advanceTimeBy(1_000)
        assertEquals(emptyList<Int>(), runs)

        // It works again afterwards.
        queue.request(3)
        runCurrent()
        assertEquals(listOf(3), runs)
    }
}
