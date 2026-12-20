package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerActivityTest {

    private fun session(id: String, parent: String? = null) = Session(
        id = id, parentId = parent, projectId = "p", title = id, directory = "/repo",
        agent = null, model = null, cost = 0.0, tokens = TokenUsage(), outcome = null,
        createdAt = 1, updatedAt = 1, archivedAt = null,
    )

    private fun permission(id: String, session: String) = PermissionRequest(id, session, "edit", emptyList(), null, false)

    private val link = ServerLink(ConnectionState.Connected, version = "1.14.0")

    @Test
    fun countsRunningRootSessionsAndWhatWaitsPerRootSession() {
        val state = ServerSessionState(
            serverId = "s2",
            sessions = listOf(session("root"), session("child", parent = "root"), session("other")).associateBy { it.id },
            running = Tracked.Known(setOf("root", "child", "other"), stale = true),
            // The subagent's request and the root's form both make one session wait.
            permissions = mapOf("child" to Tracked.Known(listOf(permission("per_1", "child"))), "other" to Tracked.Known(emptyList())),
            forms = mapOf("root" to Tracked.Known(listOf(Form("frm_1", "root", "Q", emptyList())))),
        )

        val activity = serverActivity(link, state)

        assertEquals(ServerActivity(ConnectionState.Connected, "1.14.0", running = 2, waiting = 1), activity)
        assertTrue(activity.busy)
    }

    @Test
    fun nothingKnownIsNothingShown() {
        val activity = serverActivity(link.copy(connection = ConnectionState.Reconnecting, version = null), ServerSessionState(serverId = "s2"))

        assertEquals(ServerActivity(ConnectionState.Reconnecting), activity)
        assertFalse(activity.busy)
    }

    @Test
    fun theHeaderMarksOnlyOtherServersThatWorkOrWait() {
        val servers = listOf(SavedServer("s1", "Desk", null), SavedServer("s2", "Laptop", null), SavedServer("s3", "Pi", null))
        val state = SessionsState(
            serverId = "s1",
            savedServers = servers,
            serverActivity = mapOf(
                "s1" to ServerActivity(ConnectionState.Connected, running = 4),
                "s2" to ServerActivity(ConnectionState.Connected, running = 1),
                "s3" to ServerActivity(ConnectionState.Connected),
            ),
        )

        assertEquals(listOf("s2"), state.busyServers.map { it.id })
        assertFalse(state.otherServerWaiting)
        assertTrue(state.copy(serverActivity = state.serverActivity + ("s3" to ServerActivity(ConnectionState.Connected, waiting = 1))).otherServerWaiting)
    }
}
