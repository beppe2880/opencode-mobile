package io.github.beppe2880.opencodemobile.feature.sessions

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Runs [run] once for all the requests made while it waits, so a burst of events costs one refresh.
 * Requests are merged with [merge] and run after the shortest delay asked for. A request made while
 * [run] is working is never counted as served by it: what it reads may be older than the request,
 * so it runs again afterwards. Used from one thread (the scope's main dispatcher).
 */
internal class RefreshQueue<T : Any>(
    private val scope: CoroutineScope,
    private val merge: (T, T) -> T,
    private val run: suspend (T) -> Unit,
) {
    private var pending: T? = null
    private var delayMs = 0L
    private var job: Job? = null
    private var running = false

    fun request(value: T, delayMs: Long = 0) {
        val waiting = pending != null
        pending = pending?.let { merge(it, value) } ?: value
        when {
            job?.isActive != true -> start(delayMs)
            running -> this.delayMs = if (waiting) minOf(this.delayMs, delayMs) else delayMs
            delayMs < this.delayMs -> {
                job?.cancel()
                start(delayMs)
            }
        }
    }

    /** Drops what waits and stops what runs. */
    fun cancel() {
        job?.cancel()
        job = null
        pending = null
        running = false
    }

    private fun start(delayMs: Long) {
        this.delayMs = delayMs
        job = scope.launch {
            while (true) {
                delay(this@RefreshQueue.delayMs)
                val value = pending ?: break
                pending = null
                running = true
                try {
                    run(value)
                } finally {
                    running = false
                }
                if (pending == null) break
            }
        }
    }
}
