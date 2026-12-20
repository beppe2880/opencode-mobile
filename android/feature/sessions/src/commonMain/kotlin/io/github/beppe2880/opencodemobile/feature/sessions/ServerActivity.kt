package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull

/**
 * What a connected saved server is doing, for the server picker and the header: its connection,
 * the OpenCode version it reported (servers may run different ones), and how many of its root
 * sessions run and wait for the user, as far as its shared state knows.
 */
@Immutable
data class ServerActivity(
    val connection: ConnectionState,
    val version: String? = null,
    val running: Int = 0,
    val waiting: Int = 0,
) {
    val busy: Boolean get() = running > 0 || waiting > 0
}

/** [link] with what [state] knows of its sessions; a subagent's request counts for its root session. */
internal fun serverActivity(link: ServerLink, state: ServerSessionState): ServerActivity {
    fun root(id: String): String {
        var current = id
        repeat(MAX_DEPTH) { current = state.sessions[current]?.parentId ?: return current }
        return current
    }
    val running = state.running.valueOrNull.orEmpty().filterTo(HashSet()) { state.sessions[it]?.parentId == null }
    val waiting = HashSet<String>()
    state.permissions.forEach { (id, known) -> if (known.valueOrNull?.isNotEmpty() == true) waiting += root(id) }
    state.forms.forEach { (id, known) -> if (known.valueOrNull?.isNotEmpty() == true) waiting += root(id) }
    return ServerActivity(link.connection, link.version, running = running.size, waiting = waiting.size)
}

private const val MAX_DEPTH = 16
