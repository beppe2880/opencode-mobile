package io.github.beppe2880.opencodemobile.core.data.state

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SingleFlightTest {

    @Test
    fun callersAskingTogetherShareOneRequestAndTheNextOneAsksAgain() = runTest {
        val flights = SingleFlight(backgroundScope)
        var requests = 0
        val gate = CompletableDeferred<Unit>()
        val request: suspend () -> Int = {
            val number = ++requests
            gate.await()
            number
        }

        val callers = List(5) { async { flights.run("active", version = 1, request) } }
        runCurrent()
        assertEquals(1, requests)
        gate.complete(Unit)

        assertEquals(List(5) { 1 }, callers.map { it.await() })
        // Nothing is kept after the answer: this is no cache.
        assertEquals(2, flights.run("active", version = 1, request))
    }

    @Test
    fun aRequestSentBeforeAChangeIsNotJoinedAfterIt() = runTest {
        val flights = SingleFlight(backgroundScope)
        val first = CompletableDeferred<String>()
        val second = CompletableDeferred<String>()

        val before = async { flights.run("permissions:a", version = 1) { first.await() } }
        runCurrent()
        // An event changed what the request reads: its answer may be older than the event.
        val after = async { flights.run("permissions:a", version = 2) { second.await() } }
        val alsoAfter = async { flights.run<String>("permissions:a", version = 2) { error("did not join the newer request") } }
        runCurrent()
        second.complete("new")
        first.complete("old")

        assertEquals("old", before.await())
        assertEquals("new", after.await())
        assertEquals("new", alsoAfter.await())
    }

    @Test
    fun differentKeysDoNotShareAndOneCallerLeavingDoesNotCancelTheOthers() = runTest {
        val flights = SingleFlight(backgroundScope)
        val gate = CompletableDeferred<Unit>()
        var cancelled = false
        val request: suspend () -> String = {
            try {
                gate.await()
                "answer"
            } catch (e: kotlinx.coroutines.CancellationException) {
                cancelled = true
                throw e
            }
        }

        val leaving = launch { flights.run("a", 0, request) }
        val staying = async { flights.run("a", 0, request) }
        val other = async { flights.run("b", 0) { "other" } }
        runCurrent()
        leaving.cancel()
        runCurrent()
        assertTrue(!cancelled)
        gate.complete(Unit)

        assertEquals("answer", staying.await())
        assertEquals("other", other.await())
    }

    @Test
    fun anAnswerThatIsNullIsAnAnswerAndIsNotAskedForTwice() = runTest {
        val flights: SingleFlight? = SingleFlight(backgroundScope)
        var requests = 0
        val request: suspend () -> String? = {
            requests++
            null
        }

        assertEquals(null, with(SingleFlight) { flights.runOrDirect("a", 0, request) })
        assertEquals(1, requests)
        // Without shared flights the request runs directly, once.
        val none: SingleFlight? = null
        assertEquals(null, with(SingleFlight) { none.runOrDirect("a", 0, request) })
        assertEquals(2, requests)
    }

    @Test
    fun requestsOfTwoConnectionsOfOneServerAreNeverShared() = runTest {
        val flights = SingleFlight(backgroundScope)
        val gate = CompletableDeferred<Unit>()
        var requests = 0
        val request: suspend () -> Int = {
            val number = ++requests
            gate.await()
            number
        }
        // The same read of the same server, before and after it was paired again.
        val old = async { flights.run(FlightKey("srv", 1, ReadKey.Active), 0, request) }
        val new = async { flights.run(FlightKey("srv", 2, ReadKey.Active), 0, request) }
        val alsoNew = async { flights.run(FlightKey("srv", 2, ReadKey.Active), 0, request) }
        runCurrent()
        gate.complete(Unit)

        assertEquals(listOf(1, 2, 2), listOf(old.await(), new.await(), alsoNew.await()))
        // The key names the connection by a number: neither the address nor the secret is in it.
        assertEquals("FlightKey(serverId=srv, generation=2, what=Active)", FlightKey("srv", 2, ReadKey.Active).toString())
    }

    @Test
    fun aRequestNobodyWaitsForIsCancelled() = runTest {
        val flights = SingleFlight(backgroundScope)
        var cancelled = false
        val only = launch {
            flights.run("a", 0) {
                try {
                    awaitCancellation()
                } finally {
                    cancelled = true
                }
            }
        }
        runCurrent()
        only.cancel()
        runCurrent()

        assertTrue(cancelled)
    }
}
