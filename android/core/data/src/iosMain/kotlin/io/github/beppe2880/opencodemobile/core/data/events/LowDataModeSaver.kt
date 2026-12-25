package io.github.beppe2880.opencodemobile.core.data.events

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.darwin.dispatch_queue_create

/** Reads the current path once per question: they are few, one for each icon not on the device yet. */
@OptIn(ExperimentalForeignApi::class)
internal class LowDataModeSaver : DataSaver {
    override suspend fun isOn(): Boolean {
        val answer = CompletableDeferred<Boolean>()
        val monitor = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(monitor) { path -> answer.complete(nw_path_is_constrained(path)) }
        nw_path_monitor_set_queue(monitor, dispatch_queue_create("io.github.beppe2880.opencodemobile.datasaver", null))
        nw_path_monitor_start(monitor)
        return try {
            // Unknown counts as on: nothing is downloaded that may not be.
            withTimeoutOrNull(ANSWER_TIMEOUT_MS) { answer.await() } ?: true
        } finally {
            nw_path_monitor_cancel(monitor)
        }
    }

    private companion object {
        const val ANSWER_TIMEOUT_MS = 1_000L
    }
}
