package io.github.beppe2880.opencodemobile.notifications

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMonitorTest {

    private val events = FakeEvents()
    private val sessions = FakeSessions()
    private val chat = FakeChat()
    private val settings = FakeSettings()
    private val servers = FakeServers()
    private val notifier = RecordingNotifier()
    private val visible = MutableStateFlow(false)
    private val mutes = io.github.beppe2880.opencodemobile.core.domain.InMemoryMutedSessions()
    private var serviceStarts = 0

    private val live = MutableStateFlow(ServerSessionState("srv"))

    private fun TestScope.monitor() = SessionMonitor(
        events, sessions, chat, settings, servers, notifier, visible, startService = { serviceStarts++ },
        mutes = mutes,
        live = object : SessionStateRepository {
            override fun observe(serverId: String): StateFlow<ServerSessionState> = live
        },
    ).also {
        it.start(backgroundScope)
        runCurrent()
    }

    private suspend fun TestScope.emit(event: ServerEvent) {
        events.flow.emit(event)
        runCurrent()
    }

    @Test
    fun `muted sessions send no attention or finished notifications and unmuting restores pending ones`() = runTest {
        sessions.add(session("ses_a", "Muted"))
        monitor()
        mutes.setMuted("ses_a", true)
        runCurrent()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        chat.permissions["ses_a"] = listOf(permission("per_1"))
        chat.forms["ses_a"] = listOf(Form("frm_1", "ses_a", "Question", emptyList()))
        emit(ServerEvent.PermissionChanged("ses_a"))
        emit(ServerEvent.ExecutionEnded("ses_a", SessionOutcome.Succeeded))
        assertTrue(notifier.attention().isEmpty())
        assertTrue(notifier.log.none { it.startsWith("finished") })
        mutes.setMuted("ses_a", false)
        runCurrent()
        assertTrue(notifier.attention().any { it.startsWith("permission") })
        assertTrue(notifier.attention().any { it.startsWith("question") })
    }

    @Test
    fun `back to back start and end finish even before the title lookup`() = runTest {
        sessions.add(session("ses_a", "Quick turn"))
        val monitor = monitor()
        assertTrue(events.flow.tryEmit(ServerEvent.ExecutionStarted("ses_a")))
        assertTrue(events.flow.tryEmit(ServerEvent.ExecutionEnded("ses_a", SessionOutcome.Failed)))
        runCurrent()

        assertTrue(monitor.running.value.isEmpty())
        assertEquals(listOf("cancelFinished ses_a", "finished ses_a Quick turn Failed"), notifier.log)
    }

    @Test
    fun `changing a mute only reloads pending attention for that session on unmute`() = runTest {
        monitor()
        chat.forms["ses_a"] = listOf(Form("frm_1", "ses_a", "Question", emptyList()))
        chat.forms["ses_b"] = listOf(Form("frm_2", "ses_b", "Question", emptyList()))
        emit(ServerEvent.FormsChanged("ses_a"))
        emit(ServerEvent.FormsChanged("ses_b"))
        chat.formReads.clear()

        mutes.setMuted("ses_a", true)
        runCurrent()
        assertTrue(chat.formReads.isEmpty())
        mutes.setMuted("ses_a", false)
        runCurrent()
        assertEquals(listOf("ses_a"), chat.formReads)
    }

    @Test
    fun `temporary mute silences its completion but not the next execution`() = runTest {
        sessions.add(session("ses_a", "Title"))
        monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        mutes.setMuted("ses_a", true, untilIdleAfter = 12)
        emit(ServerEvent.ExecutionEnded("ses_a", SessionOutcome.Succeeded, at = 24))
        assertTrue(mutes.muted.value.isEmpty())
        assertTrue(notifier.log.none { it.startsWith("finished") })

        emit(ServerEvent.ExecutionStarted("ses_a"))
        emit(ServerEvent.ExecutionEnded("ses_a", SessionOutcome.Succeeded, at = 36))
        assertTrue("finished ses_a Title Succeeded" in notifier.log)
    }

    @Test
    fun `reconnect expires saved temporary mutes after an intervening idle but not manual mutes`() = runTest {
        sessions.add(session("still-running", "Same turn").copy(idleAt = 12))
        sessions.add(session("new-turn", "Next turn").copy(idleAt = 24))
        sessions.activeIds = setOf("still-running", "new-turn")
        mutes.setMuted("still-running", true, untilIdleAfter = 12)
        mutes.setMuted("new-turn", true, untilIdleAfter = 12)
        mutes.setMuted("no-longer-running", true, untilIdleAfter = 12)
        mutes.setMuted("manual", true)
        monitor()
        emit(ServerEvent.Connected)
        assertEquals(setOf("still-running", "manual"), mutes.muted.value)
    }

    @Test
    fun `muting cancels attention notifications already posted`() = runTest {
        sessions.add(session("ses_a", "Title"))
        monitor()
        chat.permissions["ses_a"] = listOf(permission("per_1"))
        emit(ServerEvent.PermissionChanged("ses_a"))
        mutes.setMuted("ses_a", true)
        runCurrent()
        assertTrue(notifier.attention().contains("cancel per_1"))
    }

    @Test
    fun `completed refresh jobs leave the job map`() = runTest {
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        emit(ServerEvent.PermissionChanged("ses_a"))
        advanceUntilIdle()

        assertEquals(0, monitor.refreshJobCount)
    }

    @Test
    fun `does nothing while notifications are off`() = runTest {
        settings.settings.value = AppSettings(notifications = false)
        val monitor = monitor()
        assertEquals(0, events.flow.subscriptionCount.value)

        settings.settings.value = AppSettings(notifications = true)
        runCurrent()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        assertEquals(listOf("ses_a"), monitor.running.value.keys.toList())
    }

    @Test
    fun `follows root sessions and their activity, ignoring subagents`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        sessions.add(session("ses_child", "Explore", parentId = "ses_a"))
        val monitor = monitor()

        emit(ServerEvent.ExecutionStarted("ses_a"))
        emit(ServerEvent.ExecutionStarted("ses_child"))
        emit(ServerEvent.ToolInputStarted("ses_a", "msg_1", "call_1", "bash", 0))

        assertEquals(
            mapOf("ses_a" to RunningSession("ses_a", "Fix the bug", SessionActivity.Tool("bash"))),
            monitor.running.value,
        )
    }

    @Test
    fun `notifies finished sessions only while the app is in the background`() = runTest {
        sessions.add(session("ses_a", "First"))
        sessions.add(session("ses_b", "Second"))
        monitor()

        visible.value = true
        emit(ServerEvent.ExecutionStarted("ses_a"))
        emit(ServerEvent.ExecutionEnded("ses_a", SessionOutcome.Succeeded))
        visible.value = false
        emit(ServerEvent.ExecutionStarted("ses_b"))
        emit(ServerEvent.ExecutionEnded("ses_b", SessionOutcome.Failed))

        assertEquals(listOf("finished ses_b Second Failed"), notifier.log.filter { it.startsWith("finished") })
    }

    @Test
    fun `notifies a permission request once and removes it when answered`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))

        chat.permissions["ses_a"] = listOf(permission("per_1"))
        emit(ServerEvent.PermissionChanged("ses_a"))
        emit(ServerEvent.PermissionChanged("ses_a"))
        chat.permissions["ses_a"] = emptyList()
        emit(ServerEvent.PermissionChanged("ses_a"))

        assertEquals(listOf("permission Fix the bug per_1", "cancel per_1"), notifier.attention())
    }

    @Test
    fun `each kind of notification can be turned off on its own`() = runTest {
        settings.settings.value = AppSettings(notifyPermissions = false, notifyFinished = false)
        sessions.add(session("ses_a", "Fix the bug"))
        monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))

        chat.permissions["ses_a"] = listOf(permission("per_1"))
        chat.forms["ses_a"] = listOf(Form("frm_1", "ses_a", "Which database?", emptyList()))
        emit(ServerEvent.PermissionChanged("ses_a"))
        emit(ServerEvent.ExecutionEnded("ses_a", SessionOutcome.Succeeded))

        assertEquals(listOf("question Fix the bug frm_1"), notifier.attention())
        assertTrue(notifier.log.none { it.startsWith("finished") })
    }

    @Test
    fun `a request seen while the app is open is notified when the app leaves`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        visible.value = true
        monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        chat.forms["ses_a"] = listOf(Form("frm_1", "ses_a", "Which database?", emptyList()))
        emit(ServerEvent.FormsChanged("ses_a"))
        assertEquals(emptyList<String>(), notifier.attention())

        visible.value = false
        runCurrent()

        assertEquals(listOf("question Fix the bug frm_1"), notifier.attention())
    }

    @Test
    fun `a reconnect catches up with sessions that finished meanwhile`() = runTest {
        sessions.add(session("ses_a", "Fix the bug", outcome = SessionOutcome.Succeeded))
        sessions.add(session("ses_b", "Write tests"))
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))

        sessions.activeIds = setOf("ses_b")
        emit(ServerEvent.Connected)

        assertEquals(listOf("ses_b"), monitor.running.value.keys.toList())
        assertTrue("finished ses_a Fix the bug Succeeded" in notifier.log)
    }

    @Test
    fun `a session whose end cannot be read is not announced as a success`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        visible.value = false
        runCurrent()

        // The stream comes back: the session no longer runs, but how it ended cannot be read.
        sessions.unreadable = setOf("ses_a")
        emit(ServerEvent.Connected)

        assertTrue(monitor.running.value.isEmpty())
        assertTrue(notifier.log.none { it.startsWith("finished") })

        // The next connection reads it: it had failed.
        sessions.unreadable = emptySet()
        sessions.add(session("ses_a", "Fix the bug", outcome = SessionOutcome.Failed))
        emit(ServerEvent.Connected)

        assertEquals(listOf("finished ses_a Fix the bug Failed"), notifier.log.filter { it.startsWith("finished") })
        // Announced once, however often the stream reconnects.
        emit(ServerEvent.Connected)
        assertEquals(1, notifier.log.count { it.startsWith("finished") })
    }

    @Test
    fun `an answer about how a session ended is not used once the session started again`() = runTest {
        sessions.add(session("ses_a", "Fix the bug", outcome = SessionOutcome.Succeeded))
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        visible.value = false
        runCurrent()

        // The stream comes back without the session running; how it ended is being read, slowly.
        sessions.getGate = CompletableDeferred()
        emit(ServerEvent.Connected)
        assertTrue(monitor.running.value.isEmpty())
        // Before the answer arrives the session starts a new turn.
        sessions.activeIds = setOf("ses_a")
        emit(ServerEvent.ExecutionStarted("ses_a"))
        assertEquals(listOf("ses_a"), monitor.running.value.keys.toList())

        sessions.getGate!!.complete(Unit)
        sessions.getGate = null
        runCurrent()

        // The answer is about the turn before: nothing is announced, and the session still runs.
        assertTrue(notifier.log.none { it.startsWith("finished") })
        assertEquals(listOf("ses_a"), monitor.running.value.keys.toList())

        // Its own end is announced once, by its event.
        emit(ServerEvent.ExecutionEnded("ses_a", SessionOutcome.Failed))
        emit(ServerEvent.Connected)
        assertEquals(listOf("finished ses_a Fix the bug Failed"), notifier.log.filter { it.startsWith("finished") })
    }

    @Test
    fun `a session that ended without the server saying how is not announced as a success`() = runTest {
        // A server that keeps no outcome, or a session read between two turns.
        sessions.add(session("ses_a", "Fix the bug", outcome = null))
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        visible.value = false
        runCurrent()

        emit(ServerEvent.Connected)
        emit(ServerEvent.Connected)

        assertTrue(monitor.running.value.isEmpty())
        assertTrue(notifier.log.none { it.startsWith("finished") })
    }

    @Test
    fun `a notification is not removed and posted again by a snapshot that was overtaken`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        // The title has to be read: that is where a notification being posted can take a while.
        sessions.uncached = true
        chat.permissions["ses_a"] = listOf(permission("per_1"))
        monitor()
        visible.value = false
        runCurrent()
        val confirmed = mapOf("ses_a" to Tracked.Known(listOf(permission("per_1"))))
        val none = mapOf("ses_a" to Tracked.Known(emptyList<Nothing>()))

        // The request is being notified (its title is read) when the shared state changes twice: for a
        // moment its list is empty, an answer that raced the event, then it has the request again.
        sessions.getGate = CompletableDeferred()
        emit(ServerEvent.PermissionChanged("ses_a"))
        live.value = ServerSessionState("srv", permissions = none, forms = none)
        runCurrent()
        live.value = ServerSessionState("srv", permissions = confirmed, forms = none)
        sessions.getGate!!.complete(Unit)
        sessions.getGate = null
        runCurrent()

        // Whoever waited looks at what is true when its turn comes, not at what it saw before waiting:
        // the notification is neither removed nor posted a second time, with a second sound.
        assertEquals(listOf("permission Fix the bug per_1"), notifier.attention())
    }

    @Test
    fun `requests told completely by their events move the notifications without a read while the lists are confirmed`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        monitor()
        visible.value = false
        emit(ServerEvent.ExecutionStarted("ses_a"))
        val none = mapOf("ses_a" to Tracked.Known(emptyList<Nothing>()))
        live.value = ServerSessionState("srv", permissions = none, forms = none)
        runCurrent()
        val reads = chat.formReads.size

        // The stream updated the shared state before the monitor sees the event.
        live.value = live.value.copy(permissions = mapOf("ses_a" to Tracked.Known(listOf(permission("per_1")))))
        emit(ServerEvent.PermissionChanged("ses_a", asked = permission("per_1")))
        assertEquals(listOf("permission Fix the bug per_1"), notifier.attention())
        live.value = live.value.copy(permissions = none)
        emit(ServerEvent.PermissionChanged("ses_a", repliedId = "per_1"))
        assertEquals("cancel per_1", notifier.attention().last())
        assertEquals(reads, chat.formReads.size)
        assertEquals(2, notifier.attention().size)

        // In doubt, unknown or not said by the event: read, as before.
        chat.permissions["ses_a"] = listOf(permission("per_2"))
        live.value = live.value.copy(permissions = mapOf("ses_a" to Tracked.Known(emptyList(), stale = true)))
        emit(ServerEvent.PermissionChanged("ses_a", asked = permission("per_2")))
        assertEquals(reads + 1, chat.formReads.size)
        assertEquals("permission Fix the bug per_2", notifier.attention().last())
        emit(ServerEvent.PermissionChanged("ses_a"))
        assertEquals(reads + 2, chat.formReads.size)
        // Notified once, however it was learned.
        assertEquals(1, notifier.attention().count { it == "permission Fix the bug per_2" })
    }

    @Test
    fun `a session deleted or started again while its end was unread is not announced`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        sessions.add(session("ses_b", "Write tests"))
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        emit(ServerEvent.ExecutionStarted("ses_b"))
        visible.value = false
        runCurrent()
        sessions.unreadable = setOf("ses_a", "ses_b")
        emit(ServerEvent.Connected)

        // One was deleted, the other runs again.
        sessions.unreadable = emptySet()
        sessions.remove("ses_a")
        sessions.activeIds = setOf("ses_b")
        emit(ServerEvent.Connected)

        assertEquals(listOf("ses_b"), monitor.running.value.keys.toList())
        assertTrue(notifier.log.none { it.startsWith("finished") })
    }

    @Test
    fun `a request answered in a chat leaves its notification without asking the server`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        chat.permissions["ses_a"] = listOf(permission("per_1"))
        monitor()
        visible.value = false
        emit(ServerEvent.ExecutionStarted("ses_a"))
        emit(ServerEvent.PermissionChanged("ses_a"))
        assertEquals(listOf("permission Fix the bug per_1"), notifier.attention())
        val reads = chat.formReads.size

        // Allowed from the open chat on another device of the split view: the shared state knows first.
        live.value = live.value.copy(permissions = mapOf("ses_a" to Tracked.Known(emptyList())), forms = mapOf("ses_a" to Tracked.Known(emptyList())))
        runCurrent()

        assertEquals("cancel per_1", notifier.attention().last())
        assertEquals(reads, chat.formReads.size)

        // Another server's state, or one that knows nothing, is no word on these requests: they are read.
        val none = mapOf("ses_a" to Tracked.Known(emptyList<Nothing>()))
        live.value = ServerSessionState("other", permissions = none, forms = none)
        chat.permissions["ses_a"] = listOf(permission("per_2"))
        emit(ServerEvent.PermissionChanged("ses_a"))
        assertEquals("permission Fix the bug per_2", notifier.attention().last())
        live.value = ServerSessionState("srv")
        runCurrent()
        assertEquals("permission Fix the bug per_2", notifier.attention().last())
    }

    @Test
    fun `starts the service while the app is visible and something runs`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        assertEquals(0, serviceStarts)

        visible.value = true
        runCurrent()
        assertEquals(1, serviceStarts)
    }

    @Test
    fun `authorization failure forgets running sessions and pending requests`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        chat.permissions["ses_a"] = listOf(permission("per_1"))
        emit(ServerEvent.PermissionChanged("ses_a"))

        events.connection.value = ConnectionState.Unauthorized
        runCurrent()

        assertTrue(monitor.running.value.isEmpty())
        assertEquals("cancel per_1", notifier.attention().last())
    }

    @Test
    fun `switching server forgets running sessions and pending requests`() = runTest {
        sessions.add(session("ses_a", "Fix the bug"))
        val monitor = monitor()
        emit(ServerEvent.ExecutionStarted("ses_a"))
        chat.permissions["ses_a"] = listOf(permission("per_1"))
        emit(ServerEvent.PermissionChanged("ses_a"))

        servers.activeServer.value = servers.activeServer.value!!.copy(id = "other")
        runCurrent()

        assertTrue(monitor.running.value.isEmpty())
        assertEquals("cancel per_1", notifier.attention().last())
    }

    private fun session(id: String, title: String, parentId: String? = null, outcome: SessionOutcome? = null) =
        Session(id, parentId, "prj", title, "/home/user/project", null, null, 0.0, TokenUsage(), outcome, 0, 0, null)

    private fun permission(id: String) = PermissionRequest(id, "ses_a", "edit", listOf("src/todos.ts"), null, canSave = true)
}

private class RecordingNotifier : MonitorNotifier {
    val log = mutableListOf<String>()
    fun attention() = log.filter { it.startsWith("permission") || it.startsWith("question") || it.startsWith("cancel ") }
    override fun permission(sessionTitle: String, request: PermissionRequest) { log += "permission $sessionTitle ${request.id}" }
    override fun question(sessionTitle: String, form: Form) { log += "question $sessionTitle ${form.id}" }
    override fun cancelAttention(id: String) { log += "cancel $id" }
    override fun finished(sessionId: String, title: String, outcome: SessionOutcome) { log += "finished $sessionId $title $outcome" }
    override fun cancelFinished(sessionId: String) { log += "cancelFinished $sessionId" }
    override fun replySent(sessionId: String, sessionTitle: String?) { log += "replySent $sessionId $sessionTitle" }
    override fun showReplyFailed(id: String) { log += "showReplyFailed $id" }
}

private class FakeEvents : EventRepository {
    val flow = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 2)
    override val connection = MutableStateFlow(ConnectionState.Connected)
    override val events = flow
}

private class FakeSessions : SessionRepository {
    private val byId = mutableMapOf<String, Session>()
    var activeIds: Set<String> = emptySet()
    var unreadable: Set<String> = emptySet()
    fun add(session: Session) { byId[session.id] = session }
    fun remove(id: String) { byId.remove(id) }
    var uncached = false
    override fun cached(sessionId: String) = if (uncached) null else byId[sessionId]
    override suspend fun list(search: String?, directory: String?, limit: Int, archived: Boolean?) = Result.success(byId.values.toList())
    override suspend fun active() = Result.success(activeIds)
    var getGate: CompletableDeferred<Unit>? = null
    override suspend fun get(sessionId: String): Result<Session> {
        val answer = read(sessionId)
        getGate?.await()
        return answer
    }

    private fun read(sessionId: String): Result<Session> = when {
        sessionId in unreadable -> Result.failure(OpenCodeError.Unreachable("offline"))
        else -> byId[sessionId]?.let { Result.success(it) } ?: Result.failure(OpenCodeError.NotFound(sessionId))
    }
    override suspend fun create(directory: String, agent: String?, model: ModelRef?) = error("unused")
    override suspend fun rename(sessionId: String, title: String) = Result.success(Unit)
    override suspend fun delete(sessionId: String) = Result.success(Unit)
    override suspend fun fork(sessionId: String, beforeMessageId: String?) = error("unused")
    override suspend fun projects() = Result.success(emptyList<Project>())
    override suspend fun export(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit) = error("unused")
    override suspend fun exportJson(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit) = error("unused")
}

private class FakeChat : ChatRepository {
    val permissions = mutableMapOf<String, List<PermissionRequest>>()
    val forms = mutableMapOf<String, List<Form>>()
    val formReads = mutableListOf<String>()
    override suspend fun messages(sessionId: String, updatedAt: Long?, running: Boolean?) = Result.success(emptyList<Message>())
    override suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: io.github.beppe2880.opencodemobile.core.domain.PromptDelivery,
        attachments: List<io.github.beppe2880.opencodemobile.core.domain.PromptAttachment>,
    ) = Result.success(Unit)
    override suspend fun interrupt(sessionId: String) = Result.success(Unit)
    override suspend fun switchAgent(sessionId: String, agent: String) = Result.success(Unit)
    override suspend fun switchModel(sessionId: String, model: ModelRef) = Result.success(Unit)
    override suspend fun permissions(sessionId: String) = Result.success(permissions[sessionId].orEmpty())
    override suspend fun forms(sessionId: String): Result<List<Form>> {
        formReads += sessionId
        return Result.success(forms[sessionId].orEmpty())
    }
    override suspend fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision, message: String?) =
        Result.success(Unit)
}

private class FakeSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings(notifications = true))
    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        settings.value = transform(settings.value)
    }
}

private class FakeServers : ServerRepository {
    private val profile = ServerProfile("srv", "Desktop", "http://localhost:4096", secret = "x", credential = CredentialKind.Password, addedAt = 0)
    override val servers = MutableStateFlow(listOf(profile))
    override val activeServer = MutableStateFlow<ServerProfile?>(profile)
    override suspend fun probe(baseUrl: String, password: String?) = Result.success(ServerInfo("2", emptyList()))
    override suspend fun pair(baseUrl: String, code: String, name: String?) = Result.success(profile)
    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?) = Result.success(profile)
    override suspend fun activate(serverId: String) = Unit
    override suspend fun rename(serverId: String, name: String) = Unit
    override suspend fun remove(serverId: String) = Unit
}
