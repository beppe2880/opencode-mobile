package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.data.ServerCall
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * What a shared request is: a read ([what]) of one server through one of its connections. The
 * connection is told by its [generation], which names neither the address nor the secret, so a
 * caller with new credentials never joins a request sent with the old ones.
 */
internal data class FlightKey(val serverId: String, val generation: Int, val what: ReadKey) {
    constructor(call: ServerCall, what: ReadKey) : this(call.serverId, call.generation, what)
}

/**
 * Shares one request between callers that ask for the same thing at the same time: the list, a
 * chat, the notification monitor and the widget often read the same value within a moment.
 *
 * A caller only joins a request sent for the same [version][run] of what it reads: once an event
 * or a write changed it, the request on its way may be older than the change, so the next caller
 * sends its own. Nothing is kept once a request ends: this is no cache.
 *
 * Requests run in [scope], so one caller leaving does not cancel the others; a request nobody
 * waits for any more is cancelled.
 */
internal class SingleFlight(private val scope: CoroutineScope) {
    private class Flight(val version: Long, val result: Deferred<Any?>) {
        var waiters = 0
    }

    private val lock = SynchronizedObject()
    private val flights = HashMap<Any, Flight>()

    suspend fun <T> run(key: Any, version: Long, request: suspend () -> T): T {
        val flight = synchronized(lock) {
            val joined = flights[key]?.takeIf { it.version == version && !it.result.isCompleted }
                ?: Flight(version, scope.async(start = CoroutineStart.LAZY) { request() }).also { flights[key] = it }
            joined.waiters++
            joined
        }
        try {
            @Suppress("UNCHECKED_CAST")
            return flight.result.await() as T
        } finally {
            synchronized(lock) {
                if (--flight.waiters == 0) {
                    if (flights[key] === flight) flights.remove(key)
                    flight.result.cancel()
                }
            }
        }
    }

    companion object {
        /** Runs [request] directly when no flights are shared (repositories built without a scope). */
        suspend fun <T> SingleFlight?.runOrDirect(key: Any, version: Long, request: suspend () -> T): T =
            if (this == null) request() else run(key, version, request)
    }
}
