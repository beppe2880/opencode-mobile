package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FolderListing
import io.github.beppe2880.opencodemobile.core.domain.FolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.InMemoryMutedSessions
import io.github.beppe2880.opencodemobile.core.domain.InMemoryPinnedSessions
import io.github.beppe2880.opencodemobile.core.domain.InMemoryUnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PendingShare
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ProjectIcon
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.RECENT_FOLDERS
import io.github.beppe2880.opencodemobile.core.domain.ReadClaim
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.RunningCommand
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerLink
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionDates
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionListView
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareOpens
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SharedContent
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.UnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.projectListOptions
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class SessionsViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val zone = TimeZone.UTC
    private val now = LocalDateTime.of(2026, 10, 13, 15, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val hour = 3_600_000L
    private val sessions = FakeSessionRepository(
        listOf(
            session("today", now - hour),
            session("yesterday", now - 20 * hour),
            session("week", now - 3 * 24 * hour),
            session("old", now - 30 * 24 * hour),
        ),
    )
    private val events = FakeEventRepository()
    private val chat = FakeChat()
    private val servers = FakeServers()
    private val settings = FakeSettings()
    private val recents = FakeRecents()
    private var catalog = FakeCatalog()
    private val shares = FakeShares()
    private val folders = FakeFolderPreferences()

    private val pins = InMemoryPinnedSessions()
    private val unread = InMemoryUnreadSessions()
    private val mutes = InMemoryMutedSessions()

    private fun vm(repository: FakeSessionRepository = sessions) =
        SessionsViewModel(
            repository, catalog, events, servers, chat, settings, recents, shares, folders, pins,
            mutes = mutes, unreadStore = unread, clock = { now }, zone = zone,
        )

    private val live = FakeLive()

    /** A list that shares its state with the chats, the notification monitor and the widget. */
    private fun sharedVm() =
        SessionsViewModel(
            sessions, catalog, events, servers, chat, settings, recents, shares, folders, pins,
            mutes = mutes, unreadStore = unread, clock = { now }, zone = zone, live = live,
        )

    private fun liveState(serverId: String = "s1", change: (ServerSessionState) -> ServerSessionState) {
        live.state(serverId).value = change(live.state(serverId).value)
    }

    /** What the repositories leave in the shared state after the list and a scan of every folder were read. */
    private fun listRead(vm: SessionsViewModel, running: Set<String> = emptySet(), work: Map<String, RunningWork> = emptyMap()) = liveState {
        val rows = vm.state.value.groups.flatMap { it.sessions }
        ServerSessionState(
            serverId = "s1",
            sessions = rows.associateBy { session -> session.id },
            running = Tracked.Known(running),
            shells = rows.associate { session -> session.directory to Tracked.Known(work[session.id]?.commands.orEmpty()) },
            work = work,
        )
    }

    private fun command(id: String, owner: String) = RunningCommand(id, "sleep 60", "/p/$owner", 1, sessionId = owner)

    @Test
    fun `a command stopped in a chat clears its row at once while the list is hidden and without asking the server`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        chat.commands = listOf(command("sh", "today"))
        val vm = sharedVm()
        advanceUntilIdle()
        shown(vm) { advanceTimeBy(2_000) }
        listRead(vm, work = mapOf("today" to RunningWork(commands = chat.commands)))
        runCurrent()
        assertEquals(1, vm.state.value.work["today"]?.commands?.size)
        val shells = chat.shellReads
        val active = sessions.activeCalls
        val lists = sessions.listCalls

        // The chat is over the list. The command ends there: the shared state says zero, confirmed.
        liveState { it.copy(shells = it.shells + ("/p/today" to Tracked.Known(emptyList())), work = emptyMap()) }
        runCurrent()

        assertNull(vm.state.value.work["today"])
        // No poll was waited for and nothing was read.
        assertEquals(shells, chat.shellReads)
        assertEquals(active, sessions.activeCalls)
        assertEquals(lists, sessions.listCalls)
    }

    @Test
    fun `unknown or unread running work never clears what a row shows`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        chat.commands = listOf(command("sh", "today"), command("other", "week"))
        val vm = sharedVm()
        advanceUntilIdle()
        shown(vm) { advanceTimeBy(2_000) }
        val work = mapOf("today" to RunningWork(commands = listOf(command("sh", "today"))), "week" to RunningWork(commands = listOf(command("other", "week"))))
        listRead(vm, work = work)
        runCurrent()

        // Nothing is known of the running sessions any more, as after memory was trimmed.
        liveState { it.copy(running = Tracked.Unknown, work = emptyMap()) }
        runCurrent()
        assertEquals(setOf("today", "week"), vm.state.value.work.keys)

        // The folder of `week` could not be listed: only `today` has an answer, and it is zero.
        liveState { it.copy(running = Tracked.Known(emptySet()), shells = mapOf("/p/today" to Tracked.Known(emptyList())), work = emptyMap()) }
        runCurrent()
        assertEquals(setOf("week"), vm.state.value.work.keys)

        // Another server's state is not about these rows.
        liveState("s2") { ServerSessionState("s2", running = Tracked.Known(setOf("week")), shells = mapOf("/p/week" to Tracked.Known(emptyList()))) }
        liveState { it.copy(serverId = "s2", shells = mapOf("/p/week" to Tracked.Known(emptyList()))) }
        runCurrent()
        assertEquals(setOf("week"), vm.state.value.work.keys)
    }

    @Test
    fun `running work that stays unconfirmed is dimmed after a while, never in a flash at the return`() = runTest(main.testDispatcher) {
        sessions.activeIds = setOf("today")
        val vm = sharedVm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        // Off screen again however the test ends: a failed assertion must not leave the work timer running.
        try {
            advanceTimeBy(2_000)
            listRead(vm, running = setOf("today"))
            runCurrent()
            assertFalse(vm.state.value.provisional)

            // The app came back: the same values, not confirmed yet. The reconciliation is on its way.
            liveState { it.copy(running = Tracked.Known(setOf("today"), stale = true)) }
            runCurrent()
            assertEquals(setOf("today"), vm.state.value.running)
            advanceTimeBy(600)
            assertFalse(vm.state.value.provisional)
            // It answers: nothing was ever dimmed.
            liveState { it.copy(running = Tracked.Known(setOf("today"))) }
            advanceTimeBy(5_000)
            assertFalse(vm.state.value.provisional)

            // The stream drops and nothing confirms the values: after a while they show as last known.
            liveState { it.copy(running = Tracked.Known(setOf("today"), stale = true)) }
            advanceTimeBy(1_900)
            assertFalse(vm.state.value.provisional)
            advanceTimeBy(200)
            assertTrue(vm.state.value.provisional)

            // The server answers although the stream is still down: confirmed is confirmed.
            liveState { it.copy(running = Tracked.Known(emptySet())) }
            runCurrent()
            assertFalse(vm.state.value.provisional)
            assertTrue(vm.state.value.running.isEmpty())

            // Dimmed while the list was away, it comes back undimmed and waits again.
            liveState { it.copy(running = Tracked.Known(emptySet(), stale = true)) }
            vm.onEvent(SessionsEvent.Visible(false))
            advanceTimeBy(10_000)
            assertFalse(vm.state.value.provisional)
            vm.onEvent(SessionsEvent.Visible(true))
            advanceTimeBy(1_000)
            assertFalse(vm.state.value.provisional)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a slow read of the pending requests does not bring back one answered while it was read`() = runTest(main.testDispatcher) {
        sessions.activeIds = setOf("today")
        val request = PermissionRequest("per", "today", "edit", emptyList(), null, canSave = false)
        chat.pendingPermissions = mapOf("today" to listOf(request))
        val vm = sharedVm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        // Off screen again however the test ends: a failed assertion must not leave the work timer running.
        try {
            advanceTimeBy(2_000)
            assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])
            listRead(vm, running = setOf("today"))
            liveState { it.copy(permissions = mapOf("today" to Tracked.Known(listOf(request))), forms = mapOf("today" to Tracked.Known(emptyList()))) }
            runCurrent()

            // Another read starts (an event that does not say what changed) and its answer is slow.
            chat.permissionsGate = CompletableDeferred()
            events.flow.emit(ServerEvent.PermissionChanged("today"))
            advanceTimeBy(400)
            // The request is answered in the chat meanwhile.
            liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList()))) }
            runCurrent()
            assertNull(vm.state.value.waiting["today"])

            chat.permissionsGate!!.complete(Unit)
            chat.permissionsGate = null
            advanceTimeBy(1_000)

            // The answer that still listed it arrives last, and changes nothing.
            assertNull(vm.state.value.waiting["today"])
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `requests told completely by their events are not read again while what the row waits for is confirmed`() = runTest(main.testDispatcher) {
        sessions.activeIds = setOf("today")
        val vm = sharedVm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        // Off screen again however the test ends: a failed assertion must not leave the work timer running.
        try {
            advanceTimeBy(2_000)
            listRead(vm, running = setOf("today"))
            liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList())), forms = mapOf("today" to Tracked.Known(emptyList()))) }
            runCurrent()
            val reads = chat.permissionReads.size
            val request = PermissionRequest("per", "today", "edit", emptyList(), null, canSave = false)

            // Asked, then answered: the stream updated the shared state before the list saw either event.
            liveState { it.copy(permissions = mapOf("today" to Tracked.Known(listOf(request)))) }
            events.flow.emit(ServerEvent.PermissionChanged("today", asked = request))
            advanceTimeBy(1_000)
            assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])
            liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList()))) }
            events.flow.emit(ServerEvent.PermissionChanged("today", repliedId = "per"))
            advanceTimeBy(1_000)
            assertNull(vm.state.value.waiting["today"])
            assertEquals(reads, chat.permissionReads.size)

            // Read as before when the event does not say what changed, the lists are in doubt, or the
            // session is under no known row (a subagent not found yet).
            events.flow.emit(ServerEvent.PermissionChanged("today"))
            advanceTimeBy(1_000)
            assertEquals(reads + 1, chat.permissionReads.size)
            liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList(), stale = true))) }
            events.flow.emit(ServerEvent.PermissionChanged("today", repliedId = "other"))
            advanceTimeBy(1_000)
            assertEquals(reads + 2, chat.permissionReads.size)
            liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList()))) }
            events.flow.emit(ServerEvent.FormsChanged("stranger", removedId = "frm"))
            advanceTimeBy(1_000)
            assertEquals(reads + 3, chat.permissionReads.size)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `the folders of the rows are the list's to scan from the load of a return or a reconnect until the scan ends`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        val folders = setOf("/p/today", "/p/yesterday", "/p/week", "/p/old")
        val vm = sharedVm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        // Off screen again however the test ends: a failed assertion must not leave the work timer running.
        try {
            advanceTimeBy(2_000)
            // The first scan is over: nothing is held.
            assertTrue(live.held.isEmpty())
            val taken = live.taken

            // The stream reconnects. The list is read again, slowly, and its rows scanned after it.
            val listGate = CompletableDeferred<Unit>()
            sessions.gate = listGate
            events.flow.emit(ServerEvent.Connected)
            runCurrent()
            // From before the list was even asked: the reconciliation that starts now leaves these folders alone.
            assertEquals(listOf(folders), live.held.map { it.directories })
            chat.shellGate = CompletableDeferred()
            listGate.complete(Unit)
            sessions.gate = null
            runCurrent()
            // The scan took over without a moment in which the folders were nobody's.
            assertEquals(listOf(folders), live.held.map { it.directories })
            assertTrue(live.mostHeld <= 2)
            chat.shellGate!!.complete(Unit)
            chat.shellGate = null
            advanceTimeBy(1_000)
            // Given back once every folder was listed.
            assertTrue(live.held.isEmpty())
            assertTrue(live.taken > taken)

            // A list that cannot be read is followed by no scan: the folders go back at once, for whoever reads them.
            sessions.listResult = Result.failure(OpenCodeError.Unreachable("down"))
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(2_000)
            assertTrue(live.held.isEmpty())

            // A scan that is cut short (the list leaves the screen) gives back what it held.
            sessions.listResult = Result.success(listOf(session("today", now - hour), session("old", now - 30 * 24 * hour)))
            chat.shellGate = CompletableDeferred()
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(500)
            assertEquals(listOf(setOf("/p/today", "/p/old")), live.held.map { it.directories })
            vm.onEvent(SessionsEvent.Visible(false))
            runCurrent()
            assertTrue(live.held.isEmpty())
            chat.shellGate = null

            // Away from the screen the list scans nothing and holds nothing: the shared state reads by itself.
            val away = live.taken
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(2_000)
            assertEquals(away, live.taken)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `several rows changed at once are placed in one step`() = runTest(main.testDispatcher) {
        val vm = sharedVm()
        advanceUntilIdle()
        listRead(vm)
        runCurrent()
        advanceTimeBy(2_000)
        val stored = sessions.keptLists.size
        val emissions = mutableListOf<List<String>>()
        val collecting = launch { vm.state.collect { state -> emissions += state.groups.flatMap { group -> group.sessions.map { it.id } } } }
        runCurrent()
        emissions.clear()

        // A reconnect read the list again: two rows renamed, one moved to the top, one deleted.
        liveState { shared ->
            shared.copy(
                sessions = shared.sessions - "yesterday" +
                    ("today" to row(vm, "today").copy(title = "Renamed")) +
                    ("week" to row(vm, "week").copy(title = "Also renamed")) +
                    ("old" to row(vm, "old").copy(updatedAt = now + 1)),
                deleted = setOf("yesterday"),
            )
        }
        runCurrent()
        advanceTimeBy(2_000)

        assertEquals(listOf("old", "today", "week"), vm.state.value.ids())
        assertEquals("Renamed", row(vm, "today").title)
        assertEquals("Also renamed", row(vm, "week").title)
        // The list was never shown half way: one deletion, then all the changed rows together.
        assertTrue(emissions.distinct().none { "yesterday" in it && it.first() == "old" })
        assertTrue(emissions.distinct().size <= 2)
        assertEquals(stored + 1, sessions.keptLists.size)
        collecting.cancel()
    }

    @Test
    fun `a request answered in a chat or by another screen leaves the row and one asked shows without a read`() = runTest(main.testDispatcher) {
        sessions.activeIds = setOf("today")
        val request = PermissionRequest("per", "today", "edit", emptyList(), null, canSave = false)
        chat.pendingPermissions = mapOf("today" to listOf(request))
        val vm = sharedVm()
        advanceUntilIdle()
        shown(vm) { advanceTimeBy(2_000) }
        assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])
        listRead(vm, running = setOf("today"))
        liveState { it.copy(permissions = mapOf("today" to Tracked.Known(listOf(request))), forms = mapOf("today" to Tracked.Known(emptyList()))) }
        runCurrent()
        val reads = chat.permissionReads.size

        liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList()))) }
        runCurrent()
        assertNull(vm.state.value.waiting["today"])

        // Asked again while the list is away: known from the event alone, so provisional but shown.
        liveState { it.copy(permissions = mapOf("today" to Tracked.Known(listOf(request), stale = true))) }
        runCurrent()
        assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])

        // The forms were never read: "nothing" cannot be concluded, the badge stays.
        liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList())), forms = emptyMap()) }
        runCurrent()
        assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])
        // Nor from lists that were not read again since they may have changed.
        liveState { it.copy(permissions = mapOf("today" to Tracked.Known(emptyList(), stale = true)), forms = mapOf("today" to Tracked.Known(emptyList()))) }
        runCurrent()
        assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])
        assertEquals(reads, chat.permissionReads.size)
    }

    @Test
    fun `a session renamed, read or deleted elsewhere changes its row, and usage alone moves and stores nothing`() = runTest(main.testDispatcher) {
        val vm = sharedVm()
        advanceUntilIdle()
        listRead(vm)
        runCurrent()
        advanceTimeBy(2_000)
        val stored = sessions.keptLists.size
        val gets = sessions.getCalls.size
        val today = row(vm, "today")

        // Every step of a turn changes cost and tokens.
        repeat(5) { i -> liveState { it.copy(sessions = it.sessions + ("today" to today.copy(cost = i + 1.0, tokens = TokenUsage(input = i + 1L)))) } }
        runCurrent()
        advanceTimeBy(2_000)
        assertEquals(today, row(vm, "today"))
        assertEquals(stored, sessions.keptLists.size)

        // Renamed in the chat, and its turn ended: the chat read the session.
        val renamed = today.copy(title = "Renamed in the chat", updatedAt = now, idleAt = now, cost = 9.0)
        liveState { it.copy(sessions = it.sessions + ("today" to renamed)) }
        runCurrent()
        advanceTimeBy(2_000)
        assertEquals(renamed, row(vm, "today"))
        assertEquals("Renamed in the chat", sessions.keptLists.last().second.first { it.id == "today" }.title)

        // Deleted from the chat: gone before its event.
        liveState { it.copy(sessions = it.sessions - "week", deleted = setOf("week")) }
        runCurrent()
        assertFalse("week" in vm.state.value.ids())
        assertEquals(gets, sessions.getCalls.size)
    }

    @Test
    fun `a rename made here and not confirmed yet is not undone by the shared state`() = runTest(main.testDispatcher) {
        val vm = sharedVm()
        advanceUntilIdle()
        listRead(vm)
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        sessions.renameGate = gate

        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.RenameSelected)
        vm.onEvent(SessionsEvent.ConfirmRename("Typed here"))
        runCurrent()
        // Something else changes in the shared state while the rename is on its way.
        liveState { it.copy(running = Tracked.Known(setOf("old"))) }
        liveState { it.copy(sessions = it.sessions + ("old" to row(vm, "old").copy(title = "Other row"))) }
        runCurrent()

        assertEquals("Typed here", row(vm, "today").title)
        assertEquals("Other row", row(vm, "old").title)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals("Typed here", row(vm, "today").title)
    }

    @Test
    fun `drafts follow what the chats save and the active server`() = runTest(main.testDispatcher) {
        val drafts = ServerDrafts { servers.activeServer.value?.id }
        drafts.save("a", "Half a thought")
        val vm = SessionsViewModel(
            sessions, catalog, events, servers, chat, settings, recents, shares, folders, pins,
            mutes = mutes, unreadStore = unread, drafts = drafts, clock = { now }, zone = zone,
        )
        advanceUntilIdle()
        assertEquals(mapOf("a" to "Half a thought"), vm.state.value.drafts)

        drafts.save("b", "Another")
        drafts.save("a", " ")
        advanceUntilIdle()
        assertEquals(mapOf("b" to "Another"), vm.state.value.drafts)

        servers.activate("s2")
        advanceUntilIdle()
        assertEquals(emptyMap<String, String>(), vm.state.value.drafts)
    }

    @Test
    fun `server picker distinguishes aliases without repeating names or exposing private URL parts`() = runTest(main.testDispatcher) {
        val (desk, laptop) = servers.servers.value
        servers.servers.value = listOf(
            desk.copy(name = "Studio", baseUrl = "https://user@example.com:4096/private?query#fragment"),
            laptop.copy(name = "Studio", baseUrl = "http://[::1]:4096"),
            desk.copy(id = "s3", name = "Home.local:4096", baseUrl = "http://home.local:4096"),
        )
        val vm = vm()
        advanceUntilIdle()

        assertEquals(listOf("example.com:4096", "[::1]:4096", null), vm.state.value.savedServers.map { it.host })
    }

    @Test
    fun `other connected servers show their version and what runs and waits there`() = runTest(main.testDispatcher) {
        val vm = sharedVm()
        advanceUntilIdle()
        assertTrue(vm.state.value.busyServers.isEmpty())

        events.links.value = mapOf(
            "s1" to ServerLink(ConnectionState.Connected, "2.3.0"),
            "s2" to ServerLink(ConnectionState.Connected, "1.14.0"),
        )
        val request = PermissionRequest("per_far", "ses_far", "edit", emptyList(), null, canSave = false)
        liveState("s2") { it.copy(running = Tracked.Known(setOf("ses_far")), permissions = mapOf("ses_far" to Tracked.Known(listOf(request)))) }
        advanceUntilIdle()

        assertEquals(ServerActivity(ConnectionState.Connected, "1.14.0", running = 1, waiting = 1), vm.state.value.serverActivity["s2"])
        assertEquals("2.3.0", vm.state.value.serverActivity["s1"]?.version)
        assertEquals(listOf("s2"), vm.state.value.busyServers.map { it.id })
        assertTrue(vm.state.value.otherServerWaiting)

        // The other server stops being kept: it leaves the header and the picker.
        events.links.value = mapOf("s1" to ServerLink(ConnectionState.Connected, "2.3.0"))
        advanceUntilIdle()
        assertEquals(setOf("s1"), vm.state.value.serverActivity.keys)
        assertTrue(vm.state.value.busyServers.isEmpty())
    }

    @Test
    fun `server switching follows saved order and wraps in both directions`() = runTest(main.testDispatcher) {
        val third = servers.servers.value.first().copy(id = "s3", name = "Studio")
        servers.servers.value += third
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.canSwitchServers)

        for ((direction, expected) in listOf(
            ServerSwitchDirection.Previous to "Studio",
            ServerSwitchDirection.Next to "Desk",
            ServerSwitchDirection.Next to "Laptop",
            ServerSwitchDirection.Previous to "Desk",
        )) {
            val state = vm.state.value
            val target = checkNotNull(state.adjacentServer(direction))
            assertEquals(expected, target.name)
            vm.onEvent(SessionsEvent.SwitchServer(checkNotNull(state.serverId), target.id))
            advanceUntilIdle()
            assertEquals(expected, servers.activeServer.value?.name)
            assertEquals(expected, vm.state.value.serverName)
        }
    }

    @Test
    fun `server switching activates the previewed server even if saved order changes`() = runTest(main.testDispatcher) {
        val (desk, laptop) = servers.servers.value
        val studio = desk.copy(id = "s3", name = "Studio")
        servers.servers.value = listOf(desk, laptop, studio)
        val vm = vm()
        advanceUntilIdle()
        val preview = checkNotNull(vm.state.value.adjacentServer(ServerSwitchDirection.Next))

        servers.servers.value = listOf(desk, studio, laptop)
        advanceUntilIdle()
        assertEquals(studio.id, vm.state.value.adjacentServer(ServerSwitchDirection.Next)?.id)

        vm.onEvent(SessionsEvent.SwitchServer(desk.id, preview.id))
        advanceUntilIdle()
        assertEquals(laptop, servers.activeServer.value)
    }

    @Test
    fun `server switching is unavailable with only one server`() = runTest(main.testDispatcher) {
        val onlyServer = servers.servers.value.first()
        servers.servers.value = listOf(onlyServer)
        val vm = vm()
        advanceUntilIdle()

        assertFalse(vm.state.value.canSwitchServers)
        vm.onEvent(SessionsEvent.SwitchServer(onlyServer.id, "removed"))
        advanceUntilIdle()
        assertEquals(onlyServer, servers.activeServer.value)
        assertEquals(1, vm.state.value.failedServerSwitches)
    }

    @Test
    fun `pinning from the row actions moves the session to the pinned group and back`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val old = vm.state.value.groups.last().sessions.single()
        vm.onEvent(SessionsEvent.StartSelection(old.id))
        vm.onEvent(SessionsEvent.SetSelectedPinned(true))

        val state = vm.state.value
        assertEquals(setOf("old"), state.selection)
        assertEquals(setOf("old"), state.pinned)
        assertEquals(setOf("old"), pins.pinned())
        assertEquals(listOf(DayBucket.Pinned, DayBucket.Today, DayBucket.Yesterday, DayBucket.ThisWeek), state.groups.map { it.bucket })
        assertEquals(listOf("old", "today", "yesterday", "week"), state.ids())

        // The pinned group survives a reload, and a pin set in a chat shows here too.
        pins.setPinned("week", true)
        vm.onEvent(SessionsEvent.Refresh)
        advanceUntilIdle()
        assertEquals(listOf("week", "old"), vm.state.value.groups.first().sessions.map { it.id })

        vm.onEvent(SessionsEvent.SetPinned("old", false))
        vm.onEvent(SessionsEvent.SetPinned("week", false))
        assertEquals(listOf(DayBucket.Today, DayBucket.Yesterday, DayBucket.ThisWeek, DayBucket.Older), vm.state.value.groups.map { it.bucket })
        assertEquals(emptySet<String>(), pins.pinned())
    }

    @Test
    fun `the filter sheet opens and closes`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertFalse(vm.state.value.filterSheetOpen)

        vm.onEvent(SessionsEvent.OpenFilters)
        assertTrue(vm.state.value.filterSheetOpen)

        vm.onEvent(SessionsEvent.DismissFilters)
        assertFalse(vm.state.value.filterSheetOpen)
    }

    @Test
    fun `the archived status loads the archived list and returns to active sessions`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.archivedResult = Result.success(listOf(session("archived", now - hour, archivedAt = now)))

        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Active))
        advanceUntilIdle()

        assertEquals(setOf(SessionStatus.Archived), vm.state.value.filters.statuses)
        assertEquals(true, sessions.lastArchived)
        assertEquals(listOf("archived"), vm.state.value.ids())

        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        advanceUntilIdle()

        assertEquals(setOf(SessionStatus.Active), vm.state.value.filters.statuses)
        assertEquals(false, sessions.lastArchived)
        assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())
    }

    @Test
    fun `selecting both statuses merges active and archived sessions`() = runTest(main.testDispatcher) {
        sessions.archivedResult = Result.success(listOf(session("archived", now - 2 * hour, archivedAt = now)))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        advanceUntilIdle()

        assertEquals(setOf(SessionStatus.Active, SessionStatus.Archived), vm.state.value.filters.statuses)
        assertTrue("archived" in vm.state.value.ids())
        assertTrue("today" in vm.state.value.ids())
    }

    @Test
    fun `a date filter reloads the list and the outcome narrows it without loading again`() = runTest(main.testDispatcher) {
        sessions.listResult = Result.success(
            listOf(
                session("failed-today", now - hour, outcome = SessionOutcome.Failed),
                session("succeeded-today", now - 2 * hour, outcome = SessionOutcome.Succeeded),
                session("failed-yesterday", now - 20 * hour, outcome = SessionOutcome.Failed),
            ),
        )
        val vm = vm()
        advanceUntilIdle()
        assertTrue(sessions.untilCalls.isEmpty())

        vm.onEvent(SessionsEvent.SetDateFilter(SessionDateFilter.Today))
        advanceUntilIdle()
        assertEquals(listOf("failed-today", "succeeded-today"), vm.state.value.ids())
        assertEquals(1, sessions.untilCalls.size)
        val loads = sessions.listCalls

        vm.onEvent(SessionsEvent.ToggleOutcome(SessionOutcome.Failed))
        assertEquals(listOf("failed-today"), vm.state.value.ids())
        assertEquals(loads, sessions.listCalls)
    }

    @Test
    fun `a date range is read down to the start of its first day`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(listOf(session("today", now - hour)))
        val vm = vm(repository)
        advanceUntilIdle()
        assertTrue(repository.untilCalls.isEmpty())

        vm.onEvent(SessionsEvent.SetDateFilter(SessionDateFilter.Last7Days))
        advanceUntilIdle()

        val start = LocalDateTime.of(2026, 10, 7, 0, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(listOf(start), repository.untilCalls)

        vm.onEvent(SessionsEvent.SetDateFilter(SessionDateFilter.AnyTime))
        advanceUntilIdle()

        assertEquals(1, repository.untilCalls.size)
    }

    @Test
    fun `resetting filters clears them and reloads active sessions`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.archivedResult = Result.success(emptyList())
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Active))
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.SetDateFilter(SessionDateFilter.Today))
        vm.onEvent(SessionsEvent.ToggleOutcome(SessionOutcome.Failed))

        vm.onEvent(SessionsEvent.ResetFilters)
        advanceUntilIdle()

        assertEquals(SessionFilters(), vm.state.value.filters)
        assertEquals(false, sessions.lastArchived)
        assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())
    }

    @Test
    fun `archiving removes the row and offers an undo`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val target = vm.state.value.groups.first().sessions.first()
        val effect = async { vm.effect.first() }

        vm.onEvent(SessionsEvent.SetArchived(target, true))
        advanceUntilIdle()

        assertEquals(SessionsEffect.ShowArchiveUndo(target, true), effect.await())
        assertFalse(target.id in vm.state.value.ids())
        assertEquals(listOf(target.id to true), sessions.archivedCalls)
    }

    @Test
    fun `unarchiving removes the row from the archived list and offers an undo`() = runTest(main.testDispatcher) {
        sessions.archivedResult = Result.success(listOf(session("archived", now - hour, archivedAt = now)))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Active))
        advanceUntilIdle()
        val target = vm.state.value.groups.first().sessions.single()
        val effect = async { vm.effect.first() }

        vm.onEvent(SessionsEvent.SetArchived(target, false))
        advanceUntilIdle()

        assertEquals(SessionsEffect.ShowArchiveUndo(target, false), effect.await())
        assertTrue(vm.state.value.groups.isEmpty())
        assertEquals(listOf(target.id to false), sessions.archivedCalls)
    }

    @Test
    fun `a failed archive restores the row and shows the error`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val target = vm.state.value.groups.first().sessions.first()
        sessions.setArchivedResult = Result.failure(OpenCodeError.Unreachable("offline"))
        val effect = async { vm.effect.first() }

        vm.onEvent(SessionsEvent.SetArchived(target, true))
        advanceUntilIdle()

        assertTrue(target.id in vm.state.value.ids())
        assertTrue(effect.await() is SessionsEffect.ShowMessage)
    }

    @Test
    fun `archiving stays hidden on a server that ignores it`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(listOf(session("today", now - hour)))
        repository.archiveSupported = false
        val vm = vm(repository)
        advanceUntilIdle()

        assertFalse(vm.state.value.archiveSupported)

        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))

        assertEquals(setOf(SessionStatus.Active), vm.state.value.filters.effectiveStatuses)
        assertEquals(listOf("today"), vm.state.value.ids())
    }

    @Test
    fun `a pinned session the server no longer lists is read on its own unless filtered out`() = runTest(main.testDispatcher) {
        sessions.byId["ancient"] = session("ancient", now - 400 * 24 * hour)
        pins.setPinned("ancient", true)
        val vm = vm()
        advanceUntilIdle()
        assertEquals(DayBucket.Pinned, vm.state.value.groups.first().bucket)
        assertEquals(listOf("ancient"), vm.state.value.groups.first().sessions.map { it.id })

        // The project filter and the search apply to it as to any other session.
        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        advanceUntilIdle()
        assertFalse("ancient" in vm.state.value.ids())
        vm.onEvent(SessionsEvent.FilterChanged(null))
        vm.onEvent(SessionsEvent.QueryChanged("nothing like it"))
        advanceUntilIdle()
        assertFalse("ancient" in vm.state.value.ids())
        vm.onEvent(SessionsEvent.QueryChanged("title anc"))
        advanceUntilIdle()
        assertEquals(DayBucket.Pinned, vm.state.value.groups.first().bucket)
        assertEquals(setOf("ancient"), pins.pinned())

        // Unpinned, it is no longer one of the listed sessions.
        vm.onEvent(SessionsEvent.SetPinned("ancient", false))
        assertFalse("ancient" in vm.state.value.ids())
    }

    @Test
    fun `pins of deleted sessions are forgotten`() = runTest(main.testDispatcher) {
        listOf("today", "week", "gone").forEach { pins.setPinned(it, true) }
        val vm = vm()
        advanceUntilIdle()
        // Deleted while the app was not looking: the server no longer knows it.
        assertEquals(setOf("today", "week"), pins.pinned())

        vm.onEvent(SessionsEvent.RequestDelete(vm.state.value.groups.first().sessions.first()))
        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()
        assertEquals(setOf("week"), pins.pinned())

        events.flow.emit(ServerEvent.SessionChanged("week", deleted = true))
        runCurrent()
        assertEquals(emptySet<String>(), pins.pinned())
        assertEquals(emptySet<String>(), vm.state.value.pinned)
        assertFalse(DayBucket.Pinned in vm.state.value.groups.map { it.bucket })
    }

    @Test
    fun `a failed delete keeps the pin`() = runTest(main.testDispatcher) {
        sessions.deleteResult = Result.failure(OpenCodeError.Unreachable("down"))
        pins.setPinned("today", true)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.RequestDelete(vm.state.value.groups.first().sessions.single()))
        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()

        assertEquals(setOf("today"), pins.pinned())
        assertEquals(DayBucket.Pinned, vm.state.value.groups.first().bucket)
    }

    private fun SessionsState.ids() = groups.flatMap { g -> g.sessions.map { it.id } }

    @Test
    fun `switching server shows its stored lists at once, then refreshes them`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        advanceUntilIdle()
        sessions.storedLists["s2" to null] = listOf(session("stored", now - hour))
        sessions.storedProjects["s2"] = listOf(Project("q", "/q", null, null, 0))
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate

        servers.activate("s2")
        runCurrent()

        val shown = vm.state.value
        assertEquals("Laptop", shown.serverName)
        assertEquals(listOf("stored"), shown.ids())
        assertEquals(listOf("/q"), shown.projects.map { it.directory })
        assertEquals(null, shown.directoryFilter)
        assertEquals(emptySet<String>(), shown.running)
        assertFalse(shown.loading)

        sessions.listResult = Result.success(listOf(session("fresh", now)))
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("fresh"), vm.state.value.ids())
        assertEquals(listOf("/p/today"), vm.state.value.projects.map { it.directory })

        // Going back restores the filter chosen on the first server.
        servers.activate("s1")
        advanceUntilIdle()
        assertEquals("/p/today", vm.state.value.directoryFilter)
        assertEquals("/p/today", sessions.lastDirectory)
    }

    @Test
    fun `an unreachable server keeps showing its stored list`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.storedLists["s2" to null] = listOf(session("stored", now - hour))
        sessions.listResult = Result.failure(OpenCodeError.Unreachable("down"))

        servers.activate("s2")
        advanceUntilIdle()

        assertEquals(listOf("stored"), vm.state.value.ids())
        assertEquals(null, vm.state.value.error)
        assertFalse(vm.state.value.loading)
        assertEquals(null, withTimeoutOrNull(1_000) { vm.effect.first() })
    }

    @Test
    fun `removing the server never shows its sessions under the next one`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate

        servers.remove("s1")
        runCurrent()

        assertEquals("Laptop", vm.state.value.serverName)
        assertTrue(vm.state.value.groups.isEmpty())
        assertTrue(vm.state.value.loading)

        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.state.value.loading)
        assertEquals(4, vm.state.value.ids().size)
    }

    @Test
    fun `the chats on screen are read ahead once per change and nothing marks them viewed`() = runTest(main.testDispatcher) {
        sessions.listResult = Result.success((1..14).map { session("s$it", now - it * hour) })
        val vm = vm()
        vm.onEvent(SessionsEvent.Visible(true))
        try {
            vm.onEvent(SessionsEvent.RowsShown((2..14).map { "s$it" }))
            advanceTimeBy(5_000)
            // Ten at most, those at the top, two at a time.
            assertEquals((2..11).map { "s$it" to now - it * hour }, chat.ahead)
            assertEquals(2, chat.maxReadingAhead)

            chat.ahead.clear()
            events.flow.emit(renamed("s3", "Again").copy(at = now + 1))
            events.flow.emit(renamed("s14", "Out of sight").copy(at = now + 1))
            vm.onEvent(SessionsEvent.RowsShown((2..11).map { "s$it" }))
            advanceTimeBy(5_000)
            assertEquals(listOf("s3" to now + 1), chat.ahead)
            assertTrue(sessions.viewedCalls.isEmpty())
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `reading ahead stops for rows that scroll away and when the list is left`() = runTest(main.testDispatcher) {
        sessions.listResult = Result.success((1..6).map { session("s$it", now - it * hour) })
        val vm = vm()
        vm.onEvent(SessionsEvent.Visible(true))
        advanceTimeBy(2_000)
        try {
            // Passing by while scrolling asks for nothing.
            vm.onEvent(SessionsEvent.RowsShown(listOf("s1")))
            advanceTimeBy(100)
            chat.aheadGate = CompletableDeferred()
            vm.onEvent(SessionsEvent.RowsShown(listOf("s2", "s3")))
            advanceTimeBy(1_000)
            assertEquals(listOf("s2", "s3"), chat.ahead.map { it.first })

            vm.onEvent(SessionsEvent.RowsShown(listOf("s3")))
            runCurrent()
            assertEquals(listOf("s2"), chat.aheadCancelled)
            vm.onEvent(SessionsEvent.Visible(false))
            runCurrent()
            assertEquals(listOf("s2", "s3"), chat.aheadCancelled)
            advanceTimeBy(60_000)
            assertEquals(2, chat.ahead.size)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `groups sessions by day bucket`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals(listOf(DayBucket.Today, DayBucket.Yesterday, DayBucket.ThisWeek, DayBucket.Older), state.groups.map { it.bucket })
        assertEquals("Desk", state.serverName)
        assertEquals(setOf("today"), state.running)
    }

    @Test
    fun `execution events toggle the running indicator`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        events.flow.emit(ServerEvent.ExecutionStarted("old"))
        runCurrent()
        assertTrue("old" in vm.state.value.running)

        events.flow.emit(ServerEvent.ExecutionEnded("old", SessionOutcome.Succeeded))
        runCurrent()
        assertFalse("old" in vm.state.value.running)
    }

    @Test
    fun `search is debounced and sent to the repository`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.QueryChanged("a"))
        vm.onEvent(SessionsEvent.QueryChanged("ab"))
        advanceTimeBy(100)
        assertEquals(null, sessions.lastSearch)
        advanceUntilIdle()
        assertEquals("ab", sessions.lastSearch)
    }

    @Test
    fun `failed delete restores the session and reports an error`() = runTest(main.testDispatcher) {
        sessions.deleteResult = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()
        val target = vm.state.value.groups.first().sessions.first()

        vm.onEvent(SessionsEvent.RequestDelete(target))
        vm.onEvent(SessionsEvent.ConfirmDelete)
        assertTrue(vm.state.value.groups.none { g -> g.sessions.any { it.id == target.id } })
        advanceUntilIdle()

        assertTrue(vm.state.value.groups.any { g -> g.sessions.any { it.id == target.id } })
        assertTrue(vm.effect.first() is SessionsEffect.ShowMessage)
    }

    private fun goOffline(error: OpenCodeError = OpenCodeError.Unreachable("down")) {
        sessions.listResult = Result.failure(error)
        sessions.searchResults.clear()
        events.state.value = ConnectionState.Reconnecting
    }

    private fun TestScope.search(vm: SessionsViewModel, query: String) {
        vm.onEvent(SessionsEvent.QueryChanged(query))
        advanceUntilIdle()
    }

    @Test
    fun `the same search finds the same sessions before and after the server goes away`() = runTest(main.testDispatcher) {
        val all = sessions.listResult
        sessions.searchResults["TITLE y"] = Result.success(listOf(session("yesterday", now - 20 * hour)))
        sessions.searchResults["nowhere"] = Result.success(emptyList())
        val vm = vm()
        advanceUntilIdle()

        search(vm, "TITLE y")
        assertEquals(listOf("yesterday"), vm.state.value.ids())
        assertFalse(vm.state.value.localSearch)
        search(vm, "nowhere")
        assertTrue(vm.state.value.isEmpty)
        assertFalse(vm.state.value.localSearch)
        search(vm, "")

        goOffline()
        search(vm, "TITLE y")
        assertEquals(listOf("yesterday"), vm.state.value.ids())
        assertTrue(vm.state.value.localSearch)
        search(vm, "nowhere")
        assertTrue(vm.state.value.isEmpty)
        assertTrue(vm.state.value.localSearch)
        // No match is not a failure to load.
        assertNull(vm.state.value.error)

        // A shorter query and none bring back what the longer one left out.
        search(vm, "TITLE")
        assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())
        search(vm, "")
        assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())
        assertFalse(vm.state.value.localSearch)
        assertEquals(all.getOrThrow().map { it.id }.toSet(), vm.state.value.ids().toSet())
    }

    @Test
    fun `going offline after a search answered by the server searches every known session`() = runTest(main.testDispatcher) {
        sessions.searchResults["week"] = Result.success(listOf(session("week", now - 3 * 24 * hour)))
        val vm = vm()
        advanceUntilIdle()
        search(vm, "week")
        assertEquals(listOf("week"), vm.state.value.ids())

        goOffline()
        search(vm, "old")
        assertEquals(listOf("old"), vm.state.value.ids())
        search(vm, "")
        assertEquals(4, vm.state.value.ids().size)
    }

    @Test
    fun `while the stream is down the known matches show before the server is given up`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        goOffline()
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate

        search(vm, "week")

        assertEquals(listOf("week"), vm.state.value.ids())
        assertTrue(vm.state.value.localSearch)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("week"), vm.state.value.ids())
    }

    @Test
    fun `an offline search keeps the project and the filters and never another server's sessions`() = runTest(main.testDispatcher) {
        sessions.listResult = Result.success(
            listOf(
                session("a", now - hour, directory = "/p/one", outcome = SessionOutcome.Failed),
                session("b", now - 2 * hour, directory = "/p/two", outcome = SessionOutcome.Failed),
                session("c", now - 3 * hour, directory = "/p/one"),
            ),
        )
        sessions.storedLists["s2" to null] = listOf(session("laptop", now - hour))
        pins.setPinned("c", true)
        val vm = vm()
        advanceUntilIdle()
        goOffline()

        search(vm, "title")
        assertEquals(listOf("c", "a", "b"), vm.state.value.ids())
        assertEquals(DayBucket.Pinned, vm.state.value.groups.first().bucket)
        vm.onEvent(SessionsEvent.FilterChanged("/p/one"))
        advanceUntilIdle()
        assertEquals(listOf("c", "a"), vm.state.value.ids())
        vm.onEvent(SessionsEvent.ToggleOutcome(SessionOutcome.Failed))
        advanceUntilIdle()
        assertEquals(listOf("a"), vm.state.value.ids())

        servers.activate("s2")
        advanceUntilIdle()
        search(vm, "title")
        assertEquals(listOf("laptop"), vm.state.value.ids())
    }

    @Test
    fun `an offline search with nothing stored says the list could not be read`() = runTest(main.testDispatcher) {
        goOffline()
        val vm = vm()
        advanceUntilIdle()

        search(vm, "today")

        assertNotNull(vm.state.value.error)
        assertFalse(vm.state.value.localSearch)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `an offline search of archived sessions does not pass active ones off as the answer`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.storedLists["s1" to null] = listOf(session("today", now - hour))
        goOffline()
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Active))
        advanceUntilIdle()

        search(vm, "today")

        assertTrue(vm.state.value.isEmpty)
        assertFalse(vm.state.value.localSearch)
        assertNotNull(vm.state.value.error)
    }

    @Test
    fun `a reconnect replaces the offline matches with the server's answer to the query in the field`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        goOffline()
        search(vm, "week")
        assertTrue(vm.state.value.localSearch)

        val older = session("week-older", now - 90 * 24 * hour)
        sessions.searchResults["week"] = Result.success(listOf(session("week", now - 3 * 24 * hour), older))
        events.state.value = ConnectionState.Connected
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()

        assertEquals("week", sessions.lastSearch)
        assertEquals(listOf("week", "week-older"), vm.state.value.ids())
        assertFalse(vm.state.value.localSearch)
    }

    @Test
    fun `a late answer to an earlier query never shows under the query typed since`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val late = CompletableDeferred<Unit>()
        sessions.searchGates["old"] = late
        sessions.searchResults["old"] = Result.success(listOf(session("old", now - 30 * 24 * hour)))
        sessions.searchResults["week"] = Result.success(listOf(session("week", now - 3 * 24 * hour)))
        search(vm, "old")

        vm.onEvent(SessionsEvent.QueryChanged("week"))
        // It arrives before the new query is even asked.
        late.complete(Unit)
        runCurrent()
        assertFalse(vm.state.value.ids() == listOf("old"))

        advanceUntilIdle()
        assertEquals(listOf("week"), vm.state.value.ids())
    }

    @Test
    fun `an offline search follows what was deleted, archived or renamed since the list was read`() = runTest(main.testDispatcher) {
        val vm = sharedVm()
        advanceUntilIdle()
        listRead(vm)
        runCurrent()
        // Narrowed to one row: the others change while they are not listed.
        sessions.searchResults["today"] = Result.success(listOf(session("today", now - hour)))
        search(vm, "today")
        liveState { state ->
            val week = state.sessions.getValue("week").copy(archivedAt = now, updatedAt = now)
            val old = state.sessions.getValue("old").copy(title = "Renamed", updatedAt = now)
            state.copy(
                sessions = state.sessions - "yesterday" + ("week" to week) + ("old" to old),
                deleted = setOf("yesterday"),
            )
        }
        runCurrent()

        goOffline()
        search(vm, "title")
        assertEquals(listOf("today"), vm.state.value.ids())
        search(vm, "renamed")
        assertEquals(listOf("old"), vm.state.value.ids())
        search(vm, "")
        assertEquals(listOf("old", "today"), vm.state.value.ids())
    }

    @Test
    fun `initial failure shows the error state`() = runTest(main.testDispatcher) {
        sessions.listResult = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()

        assertNotNull(vm.state.value.error)
        assertTrue(vm.state.value.groups.isEmpty())
    }

    @Test
    fun `a share opens the new session sheet and goes to the created chat`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        shares.offer(shared)
        advanceUntilIdle()
        val sheet = vm.state.value.newSession!!
        assertEquals(shared, sheet.shared)
        assertEquals("/p/today", sheet.directory)
        assertEquals("build", sheet.agent)
        assertEquals(null, vm.state.value.sharing)

        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()

        assertEquals("/p/today", sessions.created.single())
        assertEquals("new" to "s1", shares.pending.value!!.sessionId to shares.pending.value!!.serverId)
        assertEquals(SessionsEffect.OpenChat("new"), vm.effect.first())
        // Handed over here: no second chat opens for it.
        assertEquals(null, withTimeoutOrNull(1_000) { vm.effect.first() })
    }

    @Test
    fun `closing the sheet opened by a share discards it`() = runTest(main.testDispatcher) {
        shares.offer(shared)
        val vm = vm()
        advanceUntilIdle()
        assertEquals(shared, vm.state.value.newSession?.shared)

        vm.onEvent(SessionsEvent.DismissNewSession)
        advanceUntilIdle()

        assertEquals(null, shares.pending.value)
        assertEquals(null, vm.state.value.newSession)
        assertTrue(vm.effect.first() is SessionsEffect.ShowMessage)
    }

    @Test
    fun `a new session started from the button carries no share`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()
        assertEquals(null, vm.state.value.newSession!!.shared)
    }

    @Test
    fun `choosing a chat for a share puts it in the tapped session or a new one`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionListView = SessionListView.All, shareOpens = ShareOpens.ChooseChat)
        val vm = vm()
        advanceUntilIdle()
        shares.offer(shared)
        advanceUntilIdle()
        assertEquals(shared, vm.state.value.sharing)
        assertEquals(null, vm.state.value.newSession)

        // A new session sheet from the choice takes the share; closing it goes back to the choice.
        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()
        assertEquals(shared, vm.state.value.newSession!!.shared)
        vm.onEvent(SessionsEvent.DismissNewSession)
        advanceUntilIdle()
        assertEquals(shared, vm.state.value.sharing)
        assertNotNull(shares.pending.value)

        vm.onEvent(SessionsEvent.Open("week"))
        advanceUntilIdle()
        assertEquals(SessionsEffect.OpenChat("week"), vm.effect.first())
        assertEquals("week", shares.pending.value!!.sessionId)
        assertEquals(null, vm.state.value.sharing)

        // Without a share, tapping a session only opens it.
        shares.discard()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Open("old"))
        assertEquals(SessionsEffect.OpenChat("old"), vm.effect.first())
    }

    @Test
    fun `discarding the share closes the choice`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionListView = SessionListView.All, shareOpens = ShareOpens.ChooseChat)
        shares.offer(shared)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.DiscardShare)
        advanceUntilIdle()
        assertEquals(null, vm.state.value.sharing)
        assertEquals(null, shares.pending.value)
    }

    @Test
    fun `a share handed to a chat before a restart opens that chat`() = runTest(main.testDispatcher) {
        shares.offer(shared)
        shares.assign("week", "s1")
        val vm = vm()
        advanceUntilIdle()
        assertEquals(SessionsEffect.OpenChat("week"), vm.effect.first())
        assertEquals(null, vm.state.value.newSession)
    }

    @Test
    fun `a share waiting for a chat opens again on another server`() = runTest(main.testDispatcher) {
        shares.offer(shared)
        shares.assign("week", "s1")
        val vm = vm()
        advanceUntilIdle()
        vm.effect.first()

        servers.activate("s2")
        advanceUntilIdle()
        assertEquals(shared, vm.state.value.newSession!!.shared)
    }

    @Test
    fun `creating a session opens its chat`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()
        val sheet = vm.state.value.newSession!!
        assertEquals("/p/today", sheet.directory)
        assertEquals("build", sheet.agent)
        assertEquals(listOf("build"), sheet.agents.map { it.id })

        vm.onEvent(SessionsEvent.NewSessionDirectory("/tmp/x", custom = true))
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()

        assertEquals("/tmp/x", sessions.created.single())
        assertEquals(null, vm.state.value.newSession)
        assertEquals(SessionsEffect.OpenChat("new"), vm.effect.first())
    }

    @Test
    fun `a new session sheet opened before the list loads gets the directory of the latest session`() = runTest(main.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate
        val vm = vm()
        runCurrent()
        vm.onEvent(SessionsEvent.StartNewSession)
        runCurrent()
        assertEquals("", vm.state.value.newSession!!.directory)

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("/p/today", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `the first session on this phone starts where its server runs`() = runTest(main.testDispatcher) {
        servers.activeServer.value = thisPhone
        catalog = FakeCatalog(ownDirectory = "/srv/workspace")
        val vm = vm(noProjects())
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()

        assertEquals("/srv/workspace", vm.state.value.newSession!!.directory)
        assertEquals(false, vm.state.value.newSession!!.customDirectory)
        assertTrue(vm.state.value.newSession!!.canCreate)
    }

    @Test
    fun `a project on this phone keeps its place over the server folder`() = runTest(main.testDispatcher) {
        servers.activeServer.value = thisPhone
        catalog = FakeCatalog(ownDirectory = "/srv/workspace")
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()

        assertEquals("/p/today", vm.state.value.newSession!!.directory)
        assertEquals(0, catalog.serverDirectoryRequests)
    }

    @Test
    fun `a folder chosen on this phone before the server answers is kept`() = runTest(main.testDispatcher) {
        servers.activeServer.value = thisPhone
        catalog = FakeCatalog(ownDirectory = "/srv/workspace")
        val vm = vm(noProjects())
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartNewSession)
        vm.onEvent(SessionsEvent.NewSessionDirectory("", custom = true))
        advanceUntilIdle()

        assertEquals("", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `a remote server without projects still asks for the folder`() = runTest(main.testDispatcher) {
        catalog = FakeCatalog(ownDirectory = "/home/dev")
        val vm = vm(noProjects())
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()

        assertEquals("", vm.state.value.newSession!!.directory)
        assertEquals(0, catalog.serverDirectoryRequests)
    }

    @Test
    fun `a directory typed before the list loads is kept`() = runTest(main.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate
        val vm = vm()
        runCurrent()
        vm.onEvent(SessionsEvent.StartNewSession)
        vm.onEvent(SessionsEvent.NewSessionDirectory("/tmp/x", custom = true))

        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals("/tmp/x", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `hiding and unhiding project directories persists while keeping the complete project list`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val projects = vm.state.value.projects

        vm.onEvent(SessionsEvent.HideProject("/p/today"))

        assertEquals(setOf("/p/today"), folders.hiddenDirectories("s1"))
        assertEquals(setOf("/p/today"), vm.state.value.hiddenDirectories)
        assertEquals(projects, vm.state.value.projects)
        assertTrue(vm.state.value.visibleProjects.isEmpty())
        val restored = vm()
        advanceUntilIdle()
        assertEquals(setOf("/p/today"), restored.state.value.hiddenDirectories)

        vm.onEvent(SessionsEvent.UnhideProject("/p/today"))

        assertEquals(emptySet<String>(), folders.hiddenDirectories("s1"))
        assertEquals(emptySet<String>(), vm.state.value.hiddenDirectories)
        assertEquals(projects, vm.state.value.visibleProjects)
    }

    @Test
    fun `project list options are one setting for every server`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertEquals(ProjectListOptions(), vm.state.value.projectListOptions)

        val chosen = ProjectListOptions(sort = ProjectSort.Name, showTemporary = true)
        vm.onEvent(SessionsEvent.SetProjectListOptions(chosen))
        advanceUntilIdle()
        assertEquals(chosen, vm.state.value.projectListOptions)
        assertEquals(chosen, settings.settings.value.projectListOptions)

        servers.activate("s2")
        advanceUntilIdle()
        assertEquals(chosen, vm.state.value.projectListOptions)
    }

    @Test
    fun `the list starts with the filters of the settings and follows them`() = runTest(main.testDispatcher) {
        settings.update { it.copy(sessionDates = SessionDates.Last7Days, archivedSessionsToo = true, onlyUnreadSessions = true) }
        val vm = vm()
        advanceUntilIdle()
        val started = SessionFilters(SessionStatus.entries.toSet(), SessionDateFilter.Last7Days, readState = SessionRead.Unread)
        assertEquals(started, vm.state.value.filters)

        vm.onEvent(SessionsEvent.ResetFilters)
        advanceUntilIdle()
        assertEquals(SessionFilters(), vm.state.value.filters)
        servers.activate("s2")
        advanceUntilIdle()
        assertEquals(started, vm.state.value.filters)

        settings.update { it.copy(sessionDates = SessionDates.AnyTime, archivedSessionsToo = false, onlyUnreadSessions = false) }
        advanceUntilIdle()
        assertEquals(SessionFilters(), vm.state.value.filters)
    }

    @Test
    fun `the server temp folder is read when the server changes`() = runTest(main.testDispatcher) {
        sessions.temporary = "/var/folders/xy/T/opencode"
        val vm = vm()
        advanceUntilIdle()
        assertEquals("/var/folders/xy/T/opencode", vm.state.value.temporaryDirectory)

        sessions.temporary = null
        servers.activate("s2")
        advanceUntilIdle()
        assertNull(vm.state.value.temporaryDirectory)
    }

    @Test
    fun `the new session sheet counts a week of use from the loaded list without asking the server`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        val use = newSession(vm).projectUse
        assertEquals(ProjectUse(1, now - hour), use["/p/today"])
        assertEquals(ProjectUse(1, now - 3 * 24 * hour), use["/p/week"])
        // Older than a week: known, but no recent use.
        assertEquals(ProjectUse(0, now - 30 * 24 * hour), use["/p/old"])
        assertTrue(sessions.untilCalls.isEmpty())
    }

    @Test
    fun `a full page inside the week makes each opening read the week once`() = runTest(main.testDispatcher) {
        val page = (1..100).map { session("s$it", now - it * 60_000L, directory = "/p/busy") }
        val repository = FakeSessionRepository(page)
        repository.untilResult = Result.success(page + (1..30).map { session("w$it", now - 2 * 24 * hour - it, directory = "/p/other") })
        val vm = vm(repository)
        advanceUntilIdle()

        val use = newSession(vm).projectUse
        assertEquals(listOf(now - 7 * 24 * hour), repository.untilCalls)
        assertEquals(100, use["/p/busy"]?.recentSessions)
        assertEquals(30, use["/p/other"]?.recentSessions)

        vm.onEvent(SessionsEvent.DismissNewSession)
        newSession(vm)
        assertEquals(2, repository.untilCalls.size)
    }

    @Test
    fun `a failed week read keeps the use counted on the loaded list`() = runTest(main.testDispatcher) {
        val page = (1..100).map { session("s$it", now - it * 60_000L, directory = "/p/busy") }
        val repository = FakeSessionRepository(page)
        repository.untilResult = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm(repository)
        advanceUntilIdle()

        assertEquals(100, newSession(vm).projectUse["/p/busy"]?.recentSessions)
        assertEquals(1, repository.untilCalls.size)
    }

    @Test
    fun `hiding the filtered project clears the filter and reloads the current search`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.QueryChanged("work"))
        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        advanceUntilIdle()
        assertEquals("/p/today", sessions.lastDirectory)

        vm.onEvent(SessionsEvent.HideProject("/p/today"))
        advanceUntilIdle()

        assertEquals(null, vm.state.value.directoryFilter)
        assertEquals(null, sessions.lastDirectory)
        assertEquals("work", sessions.lastSearch)
        assertEquals("work", vm.state.value.query)
    }

    @Test
    fun `hiding the selected project clears the new session selection through reloads`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        advanceUntilIdle()
        assertEquals("/p/today", newSession(vm).directory)

        vm.onEvent(SessionsEvent.HideProject("/p/today"))
        advanceUntilIdle()

        assertEquals("", vm.state.value.newSession!!.directory)
        assertFalse(vm.state.value.newSession!!.customDirectory)
        vm.onEvent(SessionsEvent.Refresh)
        advanceUntilIdle()
        assertEquals("", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `projects skip the global project and list each directory once, most recent first`() = runTest(main.testDispatcher) {
        sessions.serverProjects = listOf(
            Project("global", "/", null, null, 9),
            Project("old", "/same", null, null, 1),
            Project("new", "/same", null, null, 5),
            Project("p", "/p/today", null, null, 3),
        )
        val vm = vm()
        advanceUntilIdle()

        assertEquals(listOf("new", "p"), vm.state.value.projects.map { it.id })
    }

    private fun cardProjects() = listOf(
        Project("old", "/p/old", null, null, 50),
        Project("today", "/p/today/", null, null, 10),
        Project("week", "/p/week", null, null, 30),
        Project("none", "/p/none", null, null, 40),
    )

    private fun SessionsViewModel.cards() = state.value.projectCards.map { it.id }

    @Test
    fun `project cards put the project with the latest session first and skip hidden projects`() = runTest(main.testDispatcher) {
        sessions.serverProjects = cardProjects()
        val vm = vm()
        advanceUntilIdle()

        // Sessions decide; a project without listed sessions falls back to its own update time.
        assertEquals(listOf("today", "week", "old", "none"), vm.cards())

        vm.onEvent(SessionsEvent.HideProject("/p/week"))
        assertEquals(listOf("today", "old", "none"), vm.cards())
    }

    @Test
    fun `live updates keep the card order until a refresh or the list shows again`() = runTest(main.testDispatcher) {
        sessions.serverProjects = cardProjects()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        try {
            sessions.listResult = Result.success(listOf(session("old", now), session("today", now - hour)))

            events.flow.emit(ServerEvent.SessionChanged("old"))
            advanceTimeBy(2_000)
            // Only the changed row is read: it moves up, the others stay.
            assertEquals(listOf("old", "today", "yesterday", "week"), vm.state.value.ids())
            assertEquals(listOf("today", "week", "old", "none"), vm.cards())

            // Showing the list again reads it whole, and that list orders the cards.
            vm.onEvent(SessionsEvent.Visible(false))
            vm.onEvent(SessionsEvent.Visible(true))
            advanceTimeBy(2_000)
            assertEquals(listOf("old", "today"), vm.state.value.ids())
            assertEquals(listOf("old", "today", "none", "week"), vm.cards())

            sessions.listResult = Result.success(listOf(session("week", now + hour)))
            vm.onEvent(SessionsEvent.Refresh)
            advanceTimeBy(2_000)
            assertEquals(listOf("week", "old", "none", "today"), vm.cards())
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a card filters the list like the menu and a filtered list keeps the card order`() = runTest(main.testDispatcher) {
        sessions.serverProjects = cardProjects()
        val vm = vm()
        advanceUntilIdle()
        sessions.listResult = Result.success(listOf(session("old", now)))

        vm.onEvent(SessionsEvent.FilterChanged("/p/old"))
        advanceUntilIdle()
        assertEquals("/p/old", vm.state.value.directoryFilter)
        assertEquals("/p/old", sessions.lastDirectory)
        assertEquals(listOf("today", "week", "old", "none"), vm.cards())

        // Coming back while filtered does not reorder either: only the project's sessions are listed.
        vm.onEvent(SessionsEvent.Visible(true))
        assertEquals(listOf("today", "week", "old", "none"), vm.cards())
        // The session running in another project still marks its card.
        assertEquals(mapOf("/p/today" to ProjectBusy.Working), vm.state.value.projectBusy)

        vm.onEvent(SessionsEvent.FilterChanged(null))
        advanceTimeBy(2_000)
        assertNull(vm.state.value.directoryFilter)
        assertNull(sessions.lastDirectory)
        assertEquals(listOf("today", "week", "old", "none"), vm.cards())
        vm.onEvent(SessionsEvent.Visible(false))
    }

    @Test
    fun `the projects picker searches, lists the filtered project first and closes on a pick`() = runTest(main.testDispatcher) {
        sessions.serverProjects = cardProjects()
        folders.setDirectoryHidden("s1", "/p/none", true)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.OpenProjectPicker)
        assertEquals(ProjectPickerState(), vm.state.value.projectPicker)
        assertEquals(listOf("today", "week", "old"), vm.state.value.projectPickerRows.map { it.project?.id })

        vm.onEvent(SessionsEvent.FilterChanged("/p/old"))
        advanceUntilIdle()
        assertNull(vm.state.value.projectPicker)
        assertEquals("/p/old", sessions.lastDirectory)

        vm.onEvent(SessionsEvent.OpenProjectPicker)
        assertEquals(listOf("old", "today", "week"), vm.state.value.projectPickerRows.map { it.project?.id })
        vm.onEvent(SessionsEvent.ProjectPickerQuery("WEE"))
        assertEquals(listOf("week"), vm.state.value.projectPickerRows.map { it.project?.id })

        // All projects clears the filter.
        vm.onEvent(SessionsEvent.FilterChanged(null))
        advanceUntilIdle()
        assertNull(vm.state.value.directoryFilter)
        assertNull(vm.state.value.projectPicker)
        assertNull(sessions.lastDirectory)

        vm.onEvent(SessionsEvent.OpenProjectPicker)
        vm.onEvent(SessionsEvent.ProjectPickerQuery("old"))
        vm.onEvent(SessionsEvent.DismissProjectPicker)
        assertNull(vm.state.value.projectPicker)
        vm.onEvent(SessionsEvent.OpenProjectPicker)
        assertEquals("", vm.state.value.projectPicker!!.query)
    }

    @Test
    fun `choose folder in the projects picker filters the list to the browsed folder`() = runTest(main.testDispatcher) {
        sessions.serverProjects = cardProjects()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.OpenProjectPicker)

        vm.onEvent(SessionsEvent.ChooseFilterFolder)
        advanceUntilIdle()
        assertEquals(serverFolder.path, vm.state.value.projectPicker!!.browser!!.path)
        assertNull(vm.state.value.newSession)
        // Back from the start folder returns to the list.
        vm.onEvent(SessionsEvent.CloseFolderBrowser)
        assertEquals(ProjectPickerState(), vm.state.value.projectPicker)

        vm.onEvent(SessionsEvent.ChooseFilterFolder)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.PickBrowsedFolder)
        advanceUntilIdle()

        assertNull(vm.state.value.projectPicker)
        assertEquals(serverFolder.path, vm.state.value.directoryFilter)
        assertEquals(serverFolder.path, sessions.lastDirectory)
        assertEquals("dev", vm.state.value.filterLabel)
        assertEquals(listOf(serverFolder.path), folders.recentFolders("s1"))

        // A folder that is a project's directory selects the project.
        vm.onEvent(SessionsEvent.OpenProjectPicker)
        vm.onEvent(SessionsEvent.ChooseFilterFolder)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.PickFolder("/p/today"))
        advanceUntilIdle()
        assertEquals("/p/today/", vm.state.value.directoryFilter)
        assertEquals("today", vm.state.value.projectPickerRows.first().project?.id)
    }

    @Test
    fun `a project card keeps showing a session waiting for the user while another project is filtered`() = runTest(main.testDispatcher) {
        sessions.serverProjects = cardProjects()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        chat.pendingForms = mapOf("today" to listOf(Form("f1", "today", "Which one?", emptyList())))
        events.flow.emit(ServerEvent.FormsChanged("today"))
        advanceTimeBy(1_000)
        assertEquals(mapOf("/p/today" to ProjectBusy.Answer), vm.state.value.projectBusy)

        sessions.listResult = Result.success(listOf(session("old", now)))
        vm.onEvent(SessionsEvent.FilterChanged("/p/old"))
        advanceTimeBy(2_000)
        assertEquals(listOf("old"), vm.state.value.ids())
        assertEquals(mapOf("/p/today" to ProjectBusy.Answer), vm.state.value.projectBusy)

        // Its execution ending clears it.
        events.flow.emit(ServerEvent.ExecutionEnded("today", SessionOutcome.Succeeded))
        runCurrent()
        assertTrue(vm.state.value.projectBusy.isEmpty())
        vm.onEvent(SessionsEvent.Visible(false))
    }

    @Test
    fun `a live connection during a server switch does not skip the cached sessions`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        val cache = CompletableDeferred<Unit>()
        val network = CompletableDeferred<Unit>()
        sessions.cacheGate = cache
        sessions.gate = network
        sessions.storedLists["s2" to null] = listOf(session("cached", now))
        sessions.listResult = Result.success(listOf(session("fresh", now)))

        servers.activate("s2")
        runCurrent()
        events.flow.emit(ServerEvent.Connected)
        runCurrent()
        assertTrue(vm.state.value.loading)

        cache.complete(Unit)
        runCurrent()
        assertEquals(listOf("cached"), vm.state.value.ids())
        assertFalse(vm.state.value.loading)

        network.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("fresh"), vm.state.value.ids())
    }

    @Test
    fun `a project filter shows its sessions from the list of every project at once, then the server's`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        sessions.directoryGates["/p/today"] = gate
        sessions.directoryResults["/p/today"] = Result.success(
            listOf(session("newer", now, directory = "/p/today"), session("today", now - hour)),
        )

        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        runCurrent()
        // No stored list for the project: the list of every project, narrowed here, without waiting.
        assertEquals(listOf("today"), vm.state.value.ids())
        assertFalse(vm.state.value.loading)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("newer", "today"), vm.state.value.ids())

        // Every project again: the list in memory at once, before the server answers.
        sessions.gate = CompletableDeferred()
        vm.onEvent(SessionsEvent.FilterChanged(null))
        runCurrent()
        assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())
        sessions.gate!!.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun `the answer for a project tapped before another never replaces the newer one`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val first = CompletableDeferred<Unit>()
        val second = CompletableDeferred<Unit>()
        sessions.directoryGates["/p/today"] = first
        sessions.directoryGates["/p/week"] = second
        sessions.directoryResults["/p/today"] = Result.success(listOf(session("stale", now, directory = "/p/today")))
        sessions.directoryResults["/p/week"] = Result.success(listOf(session("fresh", now, directory = "/p/week")))

        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        runCurrent()
        vm.onEvent(SessionsEvent.FilterChanged("/p/week"))
        runCurrent()
        assertEquals(listOf("week"), vm.state.value.ids())

        first.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("week"), vm.state.value.ids())

        second.complete(Unit)
        advanceUntilIdle()
        assertEquals("/p/week", vm.state.value.directoryFilter)
        assertEquals(listOf("fresh"), vm.state.value.ids())
    }

    @Test
    fun `an unreachable server keeps the project's sessions narrowed from the list of every project`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.listResult = Result.failure(OpenCodeError.Unreachable("down"))

        vm.onEvent(SessionsEvent.FilterChanged("/p/week"))
        advanceUntilIdle()

        assertEquals(listOf("week"), vm.state.value.ids())
        assertNull(vm.state.value.error)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun `a project missing from the list of every project loads once, then shows its stored list at once`() = runTest(main.testDispatcher) {
        sessions.storesLists = true
        val vm = vm()
        advanceUntilIdle()
        sessions.directoryResults["/p/far"] = Result.success(listOf(session("far", now - 90 * 24 * hour, directory = "/p/far")))
        sessions.directoryGates["/p/far"] = CompletableDeferred()

        vm.onEvent(SessionsEvent.FilterChanged("/p/far"))
        runCurrent()
        // Nothing known: loading, not the sessions of every project.
        assertTrue(vm.state.value.loading)
        assertTrue(vm.state.value.groups.isEmpty())
        sessions.directoryGates.remove("/p/far")!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("far"), vm.state.value.ids())

        vm.onEvent(SessionsEvent.FilterChanged(null))
        advanceUntilIdle()
        sessions.directoryGates["/p/far"] = CompletableDeferred()
        vm.onEvent(SessionsEvent.FilterChanged("/p/far"))
        runCurrent()
        assertFalse(vm.state.value.loading)
        assertEquals(listOf("far"), vm.state.value.ids())
        sessions.directoryGates["/p/far"]!!.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun `opening a new session reloads projects`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.serverProjects = sessions.serverProjects + Project("bin", "/home/u/bin", null, null, 10)

        newSession(vm)

        assertEquals("bin", vm.state.value.projects.first().id)
    }

    @Test
    fun `an icon changed on the server is shown without a reload`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val before = vm.state.value.projectsById.getValue("p")
        assertNull(vm.state.value.iconOf(before))

        val changed = before.copy(updatedAt = 9, icon = ProjectIcon("data:image/png,a"))
        sessions.serverProjects = listOf(changed)
        events.flow.emit(ServerEvent.ProjectChanged(changed))
        advanceUntilIdle()
        assertEquals(changed.icon, vm.state.value.iconOf(vm.state.value.projectsById["p"]))

        // Only used again: nothing to read.
        sessions.serverProjects = emptyList()
        events.flow.emit(ServerEvent.ProjectChanged(changed.copy(updatedAt = 10)))
        advanceUntilIdle()
        assertEquals(setOf("p"), vm.state.value.projectsById.keys)
    }

    @Test
    fun `a new session never defaults to the directory of a hidden project`() = runTest(main.testDispatcher) {
        folders.setDirectoryHidden("s1", "/p/today", true)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()

        // Every session and project belongs to the hidden project "p": nothing is preselected.
        assertEquals("", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `hiding a directory hides every project in it and never defaults to it`() = runTest(main.testDispatcher) {
        sessions.serverProjects = listOf(
            Project("old", "/same", null, null, 1),
            Project("new", "/same", null, null, 5),
            Project("other", "/p/today", null, null, 3),
        )
        sessions.listResult = Result.success(
            listOf(
                session("new", now - hour).copy(projectId = "new", directory = "/same"),
                session("old", now - 2 * hour).copy(projectId = "old", directory = "/same"),
            ),
        )
        val vm = vm()
        advanceUntilIdle()
        assertEquals(listOf("new", "other"), vm.state.value.projects.map { it.id })

        vm.onEvent(SessionsEvent.HideProject("/same"))
        advanceUntilIdle()

        assertEquals(setOf("/same"), vm.state.value.hiddenDirectories)
        // Both projects of the directory are hidden although only one of them is listed.
        assertEquals(listOf("other"), vm.state.value.visibleProjects.map { it.id })
        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()

        // The session of the dropped duplicate "old" is skipped like the listed one.
        assertEquals("/p/today", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `a session in a subfolder of a hidden project is never the default directory`() = runTest(main.testDispatcher) {
        sessions.serverProjects = listOf(
            Project("same", "/same", null, null, 5),
            Project("other", "/p/today", null, null, 3),
        )
        sessions.listResult = Result.success(listOf(session("sub", now).copy(projectId = "same", directory = "/same/sub")))
        folders.setDirectoryHidden("s1", "/same", true)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()

        assertEquals("/p/today", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `hiding a project keeps custom directories and other selected directories`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionDirectory("/p/today", custom = true))

        vm.onEvent(SessionsEvent.HideProject("/p/today"))
        assertEquals("/p/today", vm.state.value.newSession!!.directory)
        assertTrue(vm.state.value.newSession!!.customDirectory)

        vm.onEvent(SessionsEvent.UnhideProject("/p/today"))
        vm.onEvent(SessionsEvent.NewSessionDirectory("/other", custom = false))
        vm.onEvent(SessionsEvent.HideProject("/p/today"))
        assertEquals("/other", vm.state.value.newSession!!.directory)
    }

    @Test
    fun `switching servers reloads hidden directories and keeps their preferences separate`() = runTest(main.testDispatcher) {
        folders.setDirectoryHidden("s1", "/p/today", true)
        folders.setDirectoryHidden("s2", "/q", true)
        val vm = vm()
        advanceUntilIdle()
        assertEquals(setOf("/p/today"), vm.state.value.hiddenDirectories)

        servers.activate("s2")
        advanceUntilIdle()
        assertEquals(setOf("/q"), vm.state.value.hiddenDirectories)
        assertEquals(listOf("p"), vm.state.value.visibleProjects.map { it.id })
        vm.onEvent(SessionsEvent.HideProject("/p/today"))
        assertEquals(setOf("/p/today", "/q"), folders.hiddenDirectories("s2"))
        assertEquals(setOf("/p/today"), folders.hiddenDirectories("s1"))
        vm.onEvent(SessionsEvent.UnhideProject("/p/today"))
        assertEquals(setOf("/q"), folders.hiddenDirectories("s2"))

        servers.activate("s1")
        advanceUntilIdle()
        assertEquals(setOf("/p/today"), vm.state.value.hiddenDirectories)
    }

    @Test
    fun `the folder browser keeps current server recents while navigating`() = runTest(main.testDispatcher) {
        folders.folderPicked("s1", "/first")
        folders.folderPicked("s1", "/second")
        folders.folderPicked("s2", "/other")
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)

        vm.onEvent(SessionsEvent.BrowseFolders)
        assertEquals(listOf("/second", "/first"), vm.state.value.newSession!!.browser!!.recent)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.BrowseTo("/another"))
        advanceUntilIdle()
        assertEquals(listOf("/second", "/first"), vm.state.value.newSession!!.browser!!.recent)
        assertEquals(listOf("/second", "/first"), folders.recentFolders("s1"))

        servers.activate("s2")
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        assertEquals(listOf("/other"), vm.state.value.newSession!!.browser!!.recent)
    }

    @Test
    fun `picking a browsed folder moves it to the current server recents`() = runTest(main.testDispatcher) {
        folders.folderPicked("s1", serverFolder.path)
        folders.folderPicked("s1", "/older")
        folders.folderPicked("s2", "/other")
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.PickBrowsedFolder)

        assertEquals(null, vm.state.value.newSession!!.browser)
        assertEquals(listOf(serverFolder.path, "/older"), folders.recentFolders("s1"))
        assertEquals(listOf("/other"), folders.recentFolders("s2"))
        vm.onEvent(SessionsEvent.BrowseFolders)
        assertEquals(listOf(serverFolder.path, "/older"), vm.state.value.newSession!!.browser!!.recent)
        advanceUntilIdle()
    }

    @Test
    fun `without an active server folder preferences are unchanged and browser recents are empty`() = runTest(main.testDispatcher) {
        folders.setDirectoryHidden("s1", "/p/today", true)
        folders.folderPicked("s1", "/work")
        servers.activeServer.value = null
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        val new = vm.state.value.newSession
        assertEquals(emptyList<String>(), new!!.browser!!.recent)

        vm.onEvent(SessionsEvent.HideProject("/q"))
        vm.onEvent(SessionsEvent.UnhideProject("/p/today"))
        vm.onEvent(SessionsEvent.PickBrowsedFolder)

        assertEquals(emptySet<String>(), vm.state.value.hiddenDirectories)
        val picked = vm.state.value.newSession!!
        assertEquals(new!!.browser!!.path, picked.directory)
        assertTrue(picked.customDirectory)
        assertEquals(null, picked.browser)
        assertEquals(setOf("/p/today"), folders.hiddenDirectories("s1"))
        assertEquals(listOf("/work"), folders.recentFolders("s1"))
    }

    @Test
    fun `the folder browser starts at the parent of a typed absolute directory`() = runTest(main.testDispatcher) {
        val home = FolderListing("/home", "/", listOf("dev"))
        catalog.folderLoad = { Result.success(home) }
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionDirectory("  /home/dev  ", custom = true))

        vm.onEvent(SessionsEvent.BrowseFolders)
        assertEquals(FolderBrowserState(path = "/home"), vm.state.value.newSession!!.browser)
        advanceUntilIdle()

        assertEquals(listOf("/home"), catalog.folderRequests)
        assertEquals(FolderBrowserState("/home", "/", listOf("dev"), loading = false, start = "/home"), vm.state.value.newSession!!.browser)
    }

    @Test
    fun `the folder browser starts at the parent of the preselected directory`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertEquals("/p/today", newSession(vm).directory)

        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        assertEquals(listOf("/p"), catalog.folderRequests)
    }

    @Test
    fun `a windows directory starts browsing at its windows parent`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionDirectory("C:\\Users\\dev\\proj", custom = true))
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.NewSessionDirectory("D:\\", custom = true))
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        assertEquals(listOf("C:\\Users\\dev", "D:\\"), catalog.folderRequests)
    }

    @Test
    fun `a relative directory starts at the parent of the latest visible project and falls back when it is unavailable`() =
        runTest(main.testDispatcher) {
            sessions.serverProjects = listOf(
                Project("hidden", "/work/api", null, null, 9),
                Project("relative", "notes", null, null, 7),
                Project("visible", "/srv/site/web", null, null, 5),
                Project("older", "/old/app", null, null, 1),
            )
            folders.setDirectoryHidden("s1", "/work/api", true)
            catalog.folderLoad = { path ->
                if (path != null) Result.failure(OpenCodeError.NotFound(path)) else Result.success(serverFolder)
            }
            val vm = vm()
            advanceUntilIdle()
            newSession(vm)
            vm.onEvent(SessionsEvent.NewSessionDirectory("projects/app", custom = true))

            vm.onEvent(SessionsEvent.BrowseFolders)
            assertEquals(FolderBrowserState(path = "/srv/site"), vm.state.value.newSession!!.browser)
            advanceUntilIdle()

            assertEquals(listOf("/srv/site", null), catalog.folderRequests)
            val browser = vm.state.value.newSession!!.browser!!
            assertEquals("/home/dev", browser.path)
            assertEquals("/home/dev", browser.start)
        }

    @Test
    fun `without an absolute directory or visible project the browser starts at the server folder`() = runTest(main.testDispatcher) {
        sessions.serverProjects = emptyList()
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionDirectory("", custom = true))

        vm.onEvent(SessionsEvent.BrowseFolders)
        assertEquals(FolderBrowserState(path = ""), vm.state.value.newSession!!.browser)
        assertTrue(vm.state.value.newSession!!.browser!!.atStart)
        advanceUntilIdle()

        assertEquals(listOf<String?>(null), catalog.folderRequests)
        assertEquals(
            FolderBrowserState(serverFolder.path, serverFolder.parent, serverFolder.folders, loading = false, start = serverFolder.path),
            vm.state.value.newSession!!.browser,
        )
    }

    @Test
    fun `an unavailable starting folder falls back to the server folder`() = runTest(main.testDispatcher) {
        catalog.folderLoad = { path ->
            if (path != null) Result.failure(OpenCodeError.NotFound(path)) else Result.success(serverFolder)
        }
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionDirectory("/missing/app", custom = true))

        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        assertEquals(listOf("/missing", null), catalog.folderRequests)
        val browser = vm.state.value.newSession!!.browser!!
        assertEquals("/home/dev", browser.path)
        assertEquals("/home/dev", browser.start)
        assertFalse(browser.loading)
        assertEquals(null, browser.error)
    }

    @Test
    fun `a failed fallback is shown after only one retry`() = runTest(main.testDispatcher) {
        val error = OpenCodeError.Unreachable("offline")
        catalog.folderLoad = { Result.failure(error) }
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)

        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        assertEquals(listOf("/p", null), catalog.folderRequests)
        assertEquals(FolderBrowserState(path = "/p", loading = false, error = error.toUiText()), vm.state.value.newSession!!.browser)

        vm.onEvent(SessionsEvent.NewSessionDirectory("", custom = true))
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        assertEquals(listOf("/p", null, "/p", null), catalog.folderRequests)
    }

    @Test
    fun `retrying a failed start keeps the server folder fallback and sets the start`() = runTest(main.testDispatcher) {
        catalog.folderLoad = { Result.failure(OpenCodeError.Unreachable("offline")) }
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        catalog.folderLoad = { path ->
            if (path != null) Result.failure(OpenCodeError.NotFound(path)) else Result.success(serverFolder)
        }

        vm.onEvent(SessionsEvent.BrowseTo(vm.state.value.newSession!!.browser!!.path))
        advanceUntilIdle()

        assertEquals(listOf("/p", null, "/p", null), catalog.folderRequests)
        assertEquals(
            FolderBrowserState(serverFolder.path, serverFolder.parent, serverFolder.folders, loading = false, start = serverFolder.path),
            vm.state.value.newSession!!.browser,
        )
    }

    @Test
    fun `back climbs to the start folder and recent folders show only there`() = runTest(main.testDispatcher) {
        folders.folderPicked("s1", "/work")
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        val start = vm.state.value.newSession!!.browser!!
        assertEquals(serverFolder.path, start.start)
        assertTrue(start.atStart)
        assertEquals(null, start.backTo)

        catalog.folderLoad = { Result.success(FolderListing("/home/dev/projects", "/home/dev", listOf("app"))) }
        vm.onEvent(SessionsEvent.BrowseTo("/home/dev/projects"))
        advanceUntilIdle()
        val inside = vm.state.value.newSession!!.browser!!
        assertEquals(serverFolder.path, inside.start)
        assertFalse(inside.atStart)
        assertEquals("/home/dev", inside.backTo)

        catalog.folderLoad = { Result.success(FolderListing("/", null, listOf("home"))) }
        vm.onEvent(SessionsEvent.BrowseTo("/"))
        advanceUntilIdle()
        val root = vm.state.value.newSession!!.browser!!
        assertEquals(serverFolder.path, root.start)
        assertFalse(root.atStart)
        assertEquals(null, root.backTo)
    }

    @Test
    fun `browsing to a folder keeps the current listing while loading then replaces it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        val before = vm.state.value.newSession!!.browser!!
        val listing = FolderListing("/home/dev/projects", "/home/dev", listOf("app", "website"))
        catalog.folderLoad = { Result.success(listing) }

        vm.onEvent(SessionsEvent.BrowseTo(listing.path))
        assertEquals(before.copy(loading = true), vm.state.value.newSession!!.browser)
        advanceUntilIdle()

        assertEquals(listing.path, catalog.folderRequests.last())
        assertEquals(
            FolderBrowserState(listing.path, listing.parent, listing.folders, loading = false, start = serverFolder.path),
            vm.state.value.newSession!!.browser,
        )
    }

    @Test
    fun `a failed navigation keeps the listing and a new load clears its error`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        val before = vm.state.value.newSession!!.browser!!
        val error = OpenCodeError.NotFound("/missing")
        catalog.folderLoad = { Result.failure(error) }

        vm.onEvent(SessionsEvent.BrowseTo("/missing"))
        advanceUntilIdle()

        assertEquals(before.copy(error = error.toUiText()), vm.state.value.newSession!!.browser)
        assertEquals(listOf("/p", "/missing"), catalog.folderRequests)

        catalog.folderLoad = { Result.success(serverFolder) }
        vm.onEvent(SessionsEvent.BrowseTo(null))
        assertEquals(before.copy(loading = true), vm.state.value.newSession!!.browser)
        advanceUntilIdle()
        assertEquals(null, catalog.folderRequests.last())
        assertEquals(before, vm.state.value.newSession!!.browser)
    }

    @Test
    fun `picking the browsed folder sets a custom directory and closes the browser`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        sessions.listResult = Result.failure(OpenCodeError.Unreachable("offline"))
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertNotNull(vm.state.value.newSession!!.error)

        vm.onEvent(SessionsEvent.PickBrowsedFolder)

        val new = vm.state.value.newSession!!
        assertEquals("/home/dev", new.directory)
        assertTrue(new.customDirectory)
        assertEquals(null, new.error)
        assertEquals(null, new.browser)
    }

    @Test
    fun `picking without a browser or with a blank path does nothing`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val new = newSession(vm)
        vm.onEvent(SessionsEvent.PickBrowsedFolder)
        assertEquals(new, vm.state.value.newSession)
        vm.onEvent(SessionsEvent.NewSessionDirectory("", custom = true))
        catalog.folderLoad = { Result.success(FolderListing("", null, emptyList())) }
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        val loading = vm.state.value.newSession

        vm.onEvent(SessionsEvent.PickBrowsedFolder)

        assertEquals(loading, vm.state.value.newSession)
        vm.onEvent(SessionsEvent.CloseFolderBrowser)
        advanceUntilIdle()
    }

    @Test
    fun `picking a recent folder sets the directory and moves it to the front`() = runTest(main.testDispatcher) {
        folders.folderPicked("s1", "/older")
        folders.folderPicked("s1", "/oldest")
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.PickFolder("/older"))

        val new = vm.state.value.newSession!!
        assertEquals("/older", new.directory)
        assertTrue(new.customDirectory)
        assertEquals(null, new.error)
        assertEquals(null, new.browser)
        assertEquals(listOf("/older", "/oldest"), folders.recentFolders("s1"))

        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        assertEquals(listOf("/older", "/oldest"), vm.state.value.newSession!!.browser!!.recent)
    }

    @Test
    fun `picking a folder without a browser or with a blank path does nothing`() = runTest(main.testDispatcher) {
        folders.folderPicked("s1", "/work")
        val vm = vm()
        advanceUntilIdle()
        val new = newSession(vm)

        vm.onEvent(SessionsEvent.PickFolder("/elsewhere"))

        assertEquals(new, vm.state.value.newSession)

        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()
        val browsing = vm.state.value.newSession

        vm.onEvent(SessionsEvent.PickFolder("   "))

        assertEquals(browsing, vm.state.value.newSession)
        assertEquals(listOf("/work"), folders.recentFolders("s1"))
    }

    @Test
    fun `closing the browser keeps the directory and ignores navigation until reopened`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val new = newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.CloseFolderBrowser)
        vm.onEvent(SessionsEvent.BrowseTo("/ignored"))
        advanceUntilIdle()

        assertEquals(new, vm.state.value.newSession)
        assertEquals(listOf("/p"), catalog.folderRequests)
    }

    @Test
    fun `new navigation and closing the browser or sheet cancel pending folder loads`() = runTest(main.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        catalog.folderLoad = {
            gate.await()
            Result.success(serverFolder)
        }
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.BrowseFolders)
        runCurrent()
        vm.onEvent(SessionsEvent.BrowseTo("/next"))
        runCurrent()
        assertEquals(listOf("/p"), catalog.folderCancellations)

        vm.onEvent(SessionsEvent.CloseFolderBrowser)
        runCurrent()
        assertEquals(listOf("/p", "/next"), catalog.folderCancellations)
        assertEquals(null, vm.state.value.newSession!!.browser)

        vm.onEvent(SessionsEvent.BrowseFolders)
        runCurrent()
        vm.onEvent(SessionsEvent.DismissNewSession)
        runCurrent()
        assertEquals(listOf("/p", "/next", "/p"), catalog.folderCancellations)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(null, vm.state.value.newSession)
    }

    private val haiku = ModelRef("haiku", "anthropic")
    private val sonnet = ModelRef("sonnet", "anthropic", "high")
    private val opus = ModelRef("opus", "anthropic")

    private val gpt = ModelRef("gpt", "openai", "low")

    private fun withModels(configured: Result<ModelRef?> = Result.success(null)) {
        catalog = FakeCatalog(
            configured = configured,
            agents = listOf(
                Agent("build", "build", null, AgentMode.Primary, hidden = false, color = null),
                Agent("plan", "plan", null, AgentMode.Primary, hidden = false, color = null, model = opus),
            ),
            models = listOf(haiku, sonnet, opus, gpt).map {
                ModelInfo(it.copy(variant = null), it.id, "anthropic", null, 1, true, emptyList(), 0, true, "active")
            },
        )
    }

    private fun TestScope.newSession(vm: SessionsViewModel): NewSessionState {
        vm.onEvent(SessionsEvent.StartNewSession)
        advanceUntilIdle()
        return vm.state.value.newSession!!
    }

    @Test
    fun `the model configured on the server comes before the last used one`() = runTest(main.testDispatcher) {
        withModels(configured = Result.success(gpt))
        recents.models += haiku
        val vm = vm()
        advanceUntilIdle()
        assertEquals(gpt, newSession(vm).defaultModel)
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertEquals(gpt, sessions.createdModels.single())
    }

    @Test
    fun `the agent's configured model comes before the one configured on the server`() = runTest(main.testDispatcher) {
        withModels(configured = Result.success(gpt))
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionAgent("plan"))
        assertEquals(opus, vm.state.value.newSession!!.effectiveModel)
        vm.onEvent(SessionsEvent.NewSessionAgent("build"))
        assertEquals(gpt, vm.state.value.newSession!!.effectiveModel)
    }

    @Test
    fun `a configured model that is not available, or a config that cannot be read, is skipped`() = runTest(main.testDispatcher) {
        withModels(configured = Result.success(ModelRef("gone", "openai")))
        recents.models += haiku
        val vm = vm()
        advanceUntilIdle()
        assertEquals(haiku, newSession(vm).defaultModel)

        vm.onEvent(SessionsEvent.DismissNewSession)
        withModels(configured = Result.failure(OpenCodeError.Unreachable("down")))
        val failing = vm()
        advanceUntilIdle()
        assertEquals(haiku, newSession(failing).defaultModel)
        failing.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertEquals(haiku, sessions.createdModels.single())
    }

    @Test
    fun `without a configured model or history the server decides`() = runTest(main.testDispatcher) {
        withModels()
        val vm = vm()
        advanceUntilIdle()
        assertEquals(null, newSession(vm).defaultModel)
    }

    @Test
    fun `a new chat starts with the last used model that is still available`() = runTest(main.testDispatcher) {
        withModels()
        recents.models += listOf(ModelRef("removed", "anthropic"), sonnet, haiku)
        val vm = vm()
        advanceUntilIdle()
        assertEquals(sonnet, newSession(vm).defaultModel)

        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertEquals(sonnet, sessions.createdModels.single())
    }

    @Test
    fun `a chat created before the models are loaded still starts with the last used one`() = runTest(main.testDispatcher) {
        withModels()
        recents.models += sonnet
        val gate = CompletableDeferred<Unit>()
        catalog.modelsGate = gate
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.CreateSession)
        runCurrent()
        assertTrue(vm.state.value.newSession!!.creating)
        assertTrue(sessions.createdModels.isEmpty())

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf<ModelRef?>(sonnet), sessions.createdModels)
    }

    private val gone = ModelInfo(ModelRef("gone", "anthropic"), "Gone", "anthropic", null, 1, true, emptyList(), 0, true, "active")

    @Test
    fun `the new chat picker lists the saved models at once but takes no default from them`() = runTest(main.testDispatcher) {
        withModels()
        recents.models += listOf(gone.ref, sonnet)
        catalog.saved = listOf(gone)
        catalog.modelsGate = CompletableDeferred()
        val vm = vm()
        advanceUntilIdle()
        val waiting = newSession(vm)
        assertEquals(listOf(gone), waiting.models)
        assertEquals(null, waiting.effectiveModel)

        catalog.modelsGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(sonnet, vm.state.value.newSession!!.effectiveModel)
        assertFalse(gone in vm.state.value.newSession!!.models)
    }

    @Test
    fun `a chat does not start with a saved model that is gone from the server`() = runTest(main.testDispatcher) {
        withModels()
        catalog.saved = listOf(gone)
        catalog.modelsGate = CompletableDeferred()
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionModel(gone.ref))
        vm.onEvent(SessionsEvent.CreateSession)
        runCurrent()
        catalog.modelsGate!!.complete(Unit)
        advanceUntilIdle()

        val sheet = vm.state.value.newSession!!
        assertTrue(sessions.createdModels.isEmpty())
        assertFalse(sheet.creating)
        assertEquals(null, sheet.model)
        assertTrue(sheet.error != null)
    }

    @Test
    fun `a saved model that cannot be checked starts no chat until the server answers`() = runTest(main.testDispatcher) {
        withModels()
        catalog.saved = listOf(gone.copy(ref = sonnet))
        catalog.modelsFailure = OpenCodeError.Unreachable("offline")
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionModel(sonnet))
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertTrue(sessions.createdModels.isEmpty())
        assertTrue(vm.state.value.newSession!!.error != null)

        catalog.modelsFailure = null
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertEquals(listOf<ModelRef?>(sonnet), sessions.createdModels)
    }

    @Test
    fun `closing the sheet while the models load creates no chat`() = runTest(main.testDispatcher) {
        withModels()
        catalog.modelsGate = CompletableDeferred()
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.CreateSession)
        runCurrent()
        vm.onEvent(SessionsEvent.DismissNewSession)
        advanceUntilIdle()
        assertTrue(sessions.createdModels.isEmpty())
    }

    @Test
    fun `the new chat picker lists this server's favorites and the star toggles them without picking`() = runTest(main.testDispatcher) {
        withModels()
        recents.starred += sonnet
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        assertEquals(listOf(sonnet), vm.state.value.newSession!!.favoriteModels)

        vm.onEvent(SessionsEvent.ToggleFavoriteModel(haiku))
        vm.onEvent(SessionsEvent.ToggleFavoriteModel(sonnet))
        assertEquals(listOf(haiku), vm.state.value.newSession!!.favoriteModels)
        assertEquals(listOf(haiku), recents.starred)
        assertEquals(null, vm.state.value.newSession!!.model)
    }

    @Test
    fun `the agent's configured model comes before the last used one, a picked model before both`() = runTest(main.testDispatcher) {
        withModels()
        recents.models += haiku
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionAgent("plan"))
        assertEquals(opus, vm.state.value.newSession!!.effectiveModel)
        vm.onEvent(SessionsEvent.NewSessionAgent("build"))
        assertEquals(haiku, vm.state.value.newSession!!.effectiveModel)

        vm.onEvent(SessionsEvent.NewSessionModel(sonnet))
        vm.onEvent(SessionsEvent.NewSessionAgent("plan"))
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertEquals(sonnet, sessions.createdModels.single())
    }

    @Test
    fun `without history on this device the models of recent sessions are used, else the server decides`() = runTest(main.testDispatcher) {
        withModels()
        sessions.listResult = Result.success(listOf(session("a", now - hour).copy(model = haiku), session("b", now)))
        val vm = vm()
        advanceUntilIdle()
        assertEquals(haiku, newSession(vm).defaultModel)

        vm.onEvent(SessionsEvent.DismissNewSession)
        sessions.listResult = Result.success(listOf(session("b", now)))
        vm.onEvent(SessionsEvent.Refresh)
        advanceUntilIdle()
        assertEquals(null, newSession(vm).defaultModel)
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertEquals(listOf<ModelRef?>(null), sessions.createdModels)
    }

    @Test
    fun `with the server default setting a new chat leaves the model to the server`() = runTest(main.testDispatcher) {
        withModels()
        settings.settings.value = AppSettings(sessionListView = SessionListView.All, newChatModel = NewChatModel.ServerDefault)
        recents.models += haiku
        val vm = vm()
        advanceUntilIdle()
        newSession(vm)
        vm.onEvent(SessionsEvent.NewSessionAgent("plan"))
        assertEquals(null, vm.state.value.newSession!!.effectiveModel)
        vm.onEvent(SessionsEvent.CreateSession)
        advanceUntilIdle()
        assertEquals(listOf<ModelRef?>(null), sessions.createdModels)
    }

    @Test
    fun `running work is counted while visible without reading transcripts`() = runTest(main.testDispatcher) {
        chat.commands = listOf(RunningCommand("sh", "watch", "/p/today", 1, sessionId = "today"))
        val vm = vm()
        advanceUntilIdle()
        assertEquals(0, chat.shellReads)
        shown(vm) {
            runCurrent()
            // Every project once when the list shows.
            assertEquals(4, chat.shellReads)
            assertEquals(1, vm.state.value.work["today"]?.commands?.size)
            advanceTimeBy(14_000)
            runCurrent()
            assertEquals(4, chat.shellReads)
            // Every 15 s only the project with something at work.
            advanceTimeBy(1_100)
            runCurrent()
            assertEquals(5, chat.shellReads)
            assertEquals("/p/today", chat.shellDirectories.last())
            // After a minute every project again, for what no event told about.
            advanceTimeBy(45_000)
            runCurrent()
            assertEquals(4 + 3 + 4, chat.shellReads)
            assertEquals(0, chat.messageReads)
        }
        val reads = chat.shellReads
        advanceTimeBy(120_000)
        runCurrent()
        assertEquals(reads, chat.shellReads)
    }

    @Test
    fun `a project that cannot be read keeps its counts and the setting turns counting off`() = runTest(main.testDispatcher) {
        chat.commands = listOf(RunningCommand("sh", "watch", "/p/today", 1, sessionId = "today"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        runCurrent()
        assertEquals(1, vm.state.value.work["today"]?.commands?.size)

        chat.failing = setOf("/p/today")
        advanceTimeBy(15_100)
        runCurrent()
        assertEquals(1, vm.state.value.work["today"]?.commands?.size)

        settings.settings.value = AppSettings(sessionListView = SessionListView.All, showRunningWorkInList = false)
        runCurrent()
        assertFalse(vm.state.value.showRunningWork)
        assertTrue(vm.state.value.work.isEmpty())
        val reads = chat.shellReads
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(reads, chat.shellReads)
        vm.onEvent(SessionsEvent.Visible(false))
    }

    @Test
    fun `a running session waiting for a question or a permission says so while visible`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        advanceTimeBy(1_000)
        assertTrue(vm.state.value.waiting.isEmpty())

        chat.pendingForms = mapOf("today" to listOf(Form("f1", "today", "Which one?", emptyList())))
        events.flow.emit(ServerEvent.FormsChanged("today"))
        advanceTimeBy(1_000)
        assertEquals(SessionWaiting.Answer, vm.state.value.waiting["today"])

        chat.pendingPermissions = mapOf("today" to listOf(PermissionRequest("p1", "today", "bash", listOf("rm"), null, false)))
        events.flow.emit(ServerEvent.PermissionChanged("today"))
        advanceTimeBy(1_000)
        assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])

        // Unreadable requests keep what was shown.
        chat.requestsFail = true
        events.flow.emit(ServerEvent.PermissionChanged("today"))
        advanceTimeBy(1_000)
        assertEquals(SessionWaiting.Permission, vm.state.value.waiting["today"])

        chat.requestsFail = false
        chat.pendingPermissions = emptyMap()
        chat.pendingForms = emptyMap()
        events.flow.emit(ServerEvent.PermissionChanged("today"))
        advanceTimeBy(1_000)
        assertTrue(vm.state.value.waiting.isEmpty())

        chat.pendingForms = mapOf("today" to listOf(Form("f2", "today", "Again?", emptyList())))
        events.flow.emit(ServerEvent.FormsChanged("today"))
        advanceTimeBy(1_000)
        events.flow.emit(ServerEvent.ExecutionEnded("today", SessionOutcome.Succeeded))
        runCurrent()
        assertTrue(vm.state.value.waiting.isEmpty())
        vm.onEvent(SessionsEvent.Visible(false))
    }

    @Test
    fun `the read filter narrows the loaded list without asking the server`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(
            listOf(
                session("unread", now - hour, idleAt = 10, viewedAt = 5),
                session("never-viewed", now - hour, idleAt = 10),
                session("read", now - hour, idleAt = 10, viewedAt = 10),
                session("running", now - hour),
            ),
        )
        val vm = vm(repository)
        advanceUntilIdle()
        val loads = repository.listCalls
        assertEquals(listOf(DayBucket.Unread, DayBucket.Today), vm.state.value.groups.map { it.bucket })

        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Unread))

        assertEquals(SessionRead.Unread, vm.state.value.filters.readState)
        assertEquals(listOf("unread", "never-viewed"), vm.state.value.ids())
        // The section would swallow the whole filtered list, so it keeps its day grouping.
        assertEquals(listOf(DayBucket.Today), vm.state.value.groups.map { it.bucket })
        assertEquals(loads, repository.listCalls)

        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Read))

        assertEquals(SessionRead.Read, vm.state.value.filters.readState)
        assertEquals(listOf("read", "running"), vm.state.value.ids())
        assertEquals(loads, repository.listCalls)

        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Read))

        assertNull(vm.state.value.filters.readState)
        assertEquals(listOf("unread", "never-viewed", "read", "running"), vm.state.value.ids())
        assertEquals(loads, repository.listCalls)
    }

    @Test
    fun `the unread setting turns the group or all unread state off`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(
            listOf(session("unread", now - hour, idleAt = 10, viewedAt = 5), session("read", now - 2 * hour, idleAt = 10, viewedAt = 10)),
        )
        val vm = vm(repository)
        advanceUntilIdle()
        assertEquals(listOf(DayBucket.Unread, DayBucket.Today), vm.state.value.groups.map { it.bucket })

        settings.settings.value = AppSettings(sessionListView = SessionListView.All, unreadSessions = UnreadSessions.Dot)
        runCurrent()
        assertEquals(listOf(DayBucket.Today), vm.state.value.groups.map { it.bucket })
        assertEquals(listOf("unread"), vm.state.value.unreadShown.map { it.id })

        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Unread))
        assertEquals(SessionRead.Unread, vm.state.value.filters.readState)

        settings.settings.value = AppSettings(sessionListView = SessionListView.All, unreadSessions = UnreadSessions.Off)
        runCurrent()
        // Nothing left to narrow: the read filter goes, and it cannot be picked again.
        assertNull(vm.state.value.filters.readState)
        assertEquals(listOf("unread", "read"), vm.state.value.ids())
        assertTrue(vm.state.value.unreadShown.isEmpty())
        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Unread))
        assertNull(vm.state.value.filters.readState)

        settings.settings.value = AppSettings(sessionListView = SessionListView.All)
        runCurrent()
        assertEquals(listOf(DayBucket.Unread, DayBucket.Today), vm.state.value.groups.map { it.bucket })
    }

    @Test
    fun `mark all as read marks the unread sessions shown at their idle watermark`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(
            listOf(
                session("a", now - hour, idleAt = 20, viewedAt = 5),
                session("b", now - 2 * hour, idleAt = 30),
                session("read", now - 3 * hour, idleAt = 10, viewedAt = 10),
            ),
        )
        val vm = vm(repository)
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.MarkAllRead)
        advanceUntilIdle()

        assertEquals(setOf("a" to 20L, "b" to 30L), repository.viewedCalls.toSet())
        assertEquals(listOf(DayBucket.Today), vm.state.value.groups.map { it.bucket })
        assertTrue(vm.state.value.unreadShown.isEmpty())
        assertFalse(vm.state.value.markingAllRead)
    }

    @Test
    fun `the group header marks its own sessions and the sheet skips those waiting for the user`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(
            listOf(
                session("a", now - hour, idleAt = 20),
                session("b", now - 2 * hour, idleAt = 30),
                session("pinned", now - 3 * hour, idleAt = 40),
                session("waiting", now - 4 * hour, idleAt = 50),
            ),
        )
        pins.setPinned("pinned", true)
        val vm = vm(repository)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        try {
            // Only a running session can wait for the user.
            events.flow.emit(ServerEvent.ExecutionStarted("waiting"))
            chat.pendingForms = mapOf("waiting" to listOf(Form("f1", "waiting", "Which one?", emptyList())))
            events.flow.emit(ServerEvent.FormsChanged("waiting"))
            advanceTimeBy(1_000)
            assertEquals(SessionWaiting.Answer, vm.state.value.waiting["waiting"])
            assertEquals(listOf("a", "b"), vm.state.value.unreadGroup.map { it.id })
            assertEquals(listOf("pinned", "a", "b"), vm.state.value.unreadShown.map { it.id })

            // The header's count is what it marks: the pinned session keeps its dot.
            vm.onEvent(SessionsEvent.MarkUnreadGroupRead)
            advanceTimeBy(1_000)
            assertEquals(setOf("a", "b"), repository.viewedCalls.map { it.first }.toSet())
            assertEquals(listOf("pinned"), vm.state.value.unreadShown.map { it.id })

            vm.onEvent(SessionsEvent.MarkAllRead)
            advanceTimeBy(1_000)
            assertEquals(setOf("a", "b", "pinned"), repository.viewedCalls.map { it.first }.toSet())
            assertTrue(vm.state.value.unreadShown.isEmpty())
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `mark all as read keeps the sessions it could not mark`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(
            listOf(
                session("a", now - hour, idleAt = 20),
                session("b", now - 2 * hour, idleAt = 30),
                session("c", now - 3 * hour, idleAt = 40),
            ),
        ).apply { viewFailures = setOf("b") }
        val vm = vm(repository)
        advanceUntilIdle()
        // The unread filter on and no Unread group: the action reaches every unread session listed.
        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Unread))
        settings.settings.value = AppSettings(sessionListView = SessionListView.All, unreadSessions = UnreadSessions.Dot)
        runCurrent()
        val effect = backgroundScope.async { vm.effect.first() }

        vm.onEvent(SessionsEvent.MarkAllRead)
        advanceUntilIdle()

        assertEquals(setOf("a", "b", "c"), repository.viewedCalls.map { it.first }.toSet())
        assertTrue(effect.await() is SessionsEffect.ShowMessage)
        // The failed one is still unread, the others are not.
        assertEquals(listOf("b"), vm.state.value.unreadShown.map { it.id })
    }

    @Test
    fun `a viewed event clears the row without reloading the list`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(listOf(session("today", now - hour, idleAt = 10)))
        val vm = vm(repository)
        advanceUntilIdle()
        assertTrue(vm.state.value.groups.single().sessions.single().isUnread)
        val loads = repository.listCalls

        events.flow.emit(ServerEvent.Viewed("today", idleAt = 10))
        runCurrent()

        val session = vm.state.value.groups.single().sessions.single()
        assertFalse(session.isUnread)
        assertEquals(10L, session.viewedAt)
        assertEquals(loads, repository.listCalls)
    }

    @Test
    fun `long press starts selection and taps toggle the rows`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartSelection("today"))
        assertTrue(vm.state.value.selectionMode)
        assertEquals(setOf("today"), vm.state.value.selection)
        assertEquals(listOf("today"), vm.state.value.selectedSessions.map { it.id })

        vm.onEvent(SessionsEvent.ToggleSelection("week"))
        assertEquals(listOf("today", "week"), vm.state.value.selectedSessions.map { it.id })

        vm.onEvent(SessionsEvent.ToggleSelection("today"))
        assertEquals(setOf("week"), vm.state.value.selection)

        vm.onEvent(SessionsEvent.ToggleSelection("week"))
        assertTrue(vm.state.value.selection.isEmpty())
        assertFalse(vm.state.value.selectionMode)

        vm.onEvent(SessionsEvent.StartSelection("old"))
        vm.onEvent(SessionsEvent.ExitSelection)
        assertTrue(vm.state.value.selection.isEmpty())
    }

    @Test
    fun `leaving the screen keeps the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))

        vm.onEvent(SessionsEvent.Visible(false))
        vm.onEvent(SessionsEvent.Visible(true))

        assertEquals(setOf("today"), vm.state.value.selection)
        vm.onEvent(SessionsEvent.Visible(false))
    }

    @Test
    fun `changing the search or a filter clears the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.QueryChanged("nothing like it"))
        assertTrue(vm.state.value.selection.isEmpty())
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Unread))
        assertTrue(vm.state.value.selection.isEmpty())
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.FilterChanged("/p/week"))
        assertTrue(vm.state.value.selection.isEmpty())
        advanceUntilIdle()
    }

    @Test
    fun `a reload drops selected sessions that are no longer listed`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        sessions.listResult = Result.success(listOf(session("week", now - 3 * 24 * hour)))
        vm.onEvent(SessionsEvent.Refresh)
        advanceUntilIdle()

        assertEquals(setOf("week"), vm.state.value.selection)
        assertEquals(listOf("week"), vm.state.value.selectedSessions.map { it.id })
    }

    @Test
    fun `changing the server clears the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))

        servers.activeServer.value = servers.servers.value.first { it.id == "s2" }
        advanceUntilIdle()

        assertTrue(vm.state.value.selection.isEmpty())
        assertFalse(vm.state.value.selectionMode)
    }

    @Test
    fun `a deleted session leaves the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        events.flow.emit(ServerEvent.SessionChanged("today", deleted = true))
        advanceUntilIdle()
        assertEquals(setOf("week"), vm.state.value.selection)

        events.flow.emit(ServerEvent.SessionChanged("week", deleted = true))
        advanceUntilIdle()
        assertTrue(vm.state.value.selection.isEmpty())
        assertFalse(vm.state.value.selectionMode)
    }

    @Test
    fun `bulk pin pins every selected session and keeps the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("old"))

        vm.onEvent(SessionsEvent.SetSelectedPinned(true))

        assertEquals(setOf("today", "old"), pins.pinned())
        assertEquals(setOf("today", "old"), vm.state.value.pinned)
        assertEquals(setOf("today", "old"), vm.state.value.selection)
        assertTrue(vm.state.value.selectionMode)
        assertEquals(DayBucket.Pinned, vm.state.value.groups.first().bucket)
    }

    @Test
    fun `bulk unpin unpins every selected session`() = runTest(main.testDispatcher) {
        pins.setPinned("today", true)
        pins.setPinned("week", true)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.SetSelectedPinned(false))

        assertTrue(pins.pinned().isEmpty())
        assertFalse(DayBucket.Pinned in vm.state.value.groups.map { it.bucket })
        assertEquals(setOf("today", "week"), vm.state.value.selection)
    }

    @Test
    fun `bulk archive removes every selected row and calls the server`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.SetSelectedArchived(true))
        advanceUntilIdle()

        assertEquals(listOf("today", "week"), sessions.archivedCalls.map { it.first })
        assertTrue(vm.state.value.selection.isEmpty())
        assertEquals(listOf("yesterday", "old"), vm.state.value.ids())
    }

    @Test
    fun `bulk unarchive restores the selected archived sessions`() = runTest(main.testDispatcher) {
        sessions.archivedResult = Result.success(
            listOf(
                session("archived-a", now - hour, archivedAt = now),
                session("archived-b", now - 2 * hour, archivedAt = now),
            ),
        )
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Active))
        advanceUntilIdle()
        assertEquals(listOf("archived-a", "archived-b"), vm.state.value.ids())

        vm.onEvent(SessionsEvent.StartSelection("archived-a"))
        vm.onEvent(SessionsEvent.ToggleSelection("archived-b"))
        vm.onEvent(SessionsEvent.SetSelectedArchived(false))
        advanceUntilIdle()

        assertEquals(listOf("archived-a" to false, "archived-b" to false), sessions.archivedCalls)
        assertTrue(vm.state.value.ids().isEmpty())
        assertTrue(vm.state.value.selection.isEmpty())
    }

    @Test
    fun `bulk archive does not rewrite an existing archive date`() = runTest(main.testDispatcher) {
        sessions.archivedResult = Result.success(listOf(session("archived", now - hour, archivedAt = now - hour)))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("archived"))
        vm.onEvent(SessionsEvent.ToggleSelection("today"))

        vm.onEvent(SessionsEvent.SetSelectedArchived(true))
        advanceUntilIdle()

        assertEquals(listOf("today" to true), sessions.archivedCalls)
        assertEquals(now - hour, vm.state.value.selectedSessions.first { it.id == "archived" }.archivedAt)
    }

    @Test
    fun `a failed bulk archive restores only the failed rows and shows an error`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.archiveFailures = setOf("week")
        val effects = mutableListOf<SessionsEffect>()
        val collector = launch { vm.effect.collect { effects += it } }
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.SetSelectedArchived(true))
        advanceUntilIdle()

        assertEquals(listOf("yesterday", "week", "old"), vm.state.value.ids())
        assertTrue(effects.any { it is SessionsEffect.ShowMessage })
        collector.cancel()
    }

    @Test
    fun `bulk archive bounds parallel requests`() = runTest(main.testDispatcher) {
        val many = FakeSessionRepository((1..6).map { session("s$it", now - it * hour) })
        many.archiveGate = CompletableDeferred()
        val vm = vm(many)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("s1"))
        (2..6).forEach { vm.onEvent(SessionsEvent.ToggleSelection("s$it")) }

        vm.onEvent(SessionsEvent.SetSelectedArchived(true))
        runCurrent()

        assertEquals(4, many.maxActiveArchives)
        many.archiveGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals((1..6).map { "s$it" to true }, many.archivedCalls)
    }

    @Test
    fun `bulk delete asks once and deletes every selected session`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.RequestDeleteSelected)
        assertEquals(2, vm.state.value.bulkDeleteCount)
        assertTrue(vm.state.value.selectionMode)

        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()

        assertNull(vm.state.value.bulkDeleteCount)
        assertTrue(vm.state.value.selection.isEmpty())
        assertEquals(listOf("today", "week"), sessions.deleteCalls)
        assertEquals(listOf("yesterday", "old"), vm.state.value.ids())
    }

    @Test
    fun `bulk delete bounds parallel requests`() = runTest(main.testDispatcher) {
        val many = FakeSessionRepository((1..6).map { session("s$it", now - it * hour) })
        many.deleteGate = CompletableDeferred()
        val vm = vm(many)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("s1"))
        (2..6).forEach { vm.onEvent(SessionsEvent.ToggleSelection("s$it")) }

        vm.onEvent(SessionsEvent.RequestDeleteSelected)
        vm.onEvent(SessionsEvent.ConfirmDelete)
        runCurrent()

        assertEquals(4, many.maxActiveDeletes)
        many.deleteGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals((1..6).map { "s$it" }, many.deleteCalls)
    }

    @Test
    fun `a single selected delete reuses the named confirmation`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))

        vm.onEvent(SessionsEvent.RequestDeleteSelected)
        assertEquals("today", vm.state.value.deleting?.id)
        assertNull(vm.state.value.bulkDeleteCount)

        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()

        assertEquals(listOf("today"), sessions.deleteCalls)
        assertTrue(vm.state.value.selection.isEmpty())
    }

    @Test
    fun `a partial bulk delete restores the failed sessions and names them`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.deleteFailures = setOf("yesterday")
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("yesterday"))

        vm.onEvent(SessionsEvent.RequestDeleteSelected)
        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()

        assertEquals(listOf("yesterday"), vm.state.value.deleteFailures.map { it.id })
        assertTrue("yesterday" in vm.state.value.ids())
        assertFalse("today" in vm.state.value.ids())

        vm.onEvent(SessionsEvent.DismissDeleteFailures)
        assertTrue(vm.state.value.deleteFailures.isEmpty())
    }

    @Test
    fun `bulk delete forgets the mutes of deleted sessions`() = runTest(main.testDispatcher) {
        mutes.setMuted("today", true)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.RequestDeleteSelected)
        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()

        assertFalse("today" in mutes.muted.value)
    }

    @Test
    fun `a failed bulk delete keeps the mutes of the restored sessions`() = runTest(main.testDispatcher) {
        mutes.setMuted("yesterday", true)
        val vm = vm()
        advanceUntilIdle()
        sessions.deleteFailures = setOf("yesterday")
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("yesterday"))

        vm.onEvent(SessionsEvent.RequestDeleteSelected)
        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()

        assertTrue("yesterday" in mutes.muted.value)
    }

    @Test
    fun `bulk mute applies to every selected session and keeps the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.SetSelectedMuted(true))
        runCurrent()

        assertEquals(setOf("today", "week"), mutes.muted.value)
        assertEquals(setOf("today", "week"), vm.state.value.selection)
    }

    @Test
    fun `bulk mute leaves an existing temporary mute intact`() = runTest(main.testDispatcher) {
        mutes.setMuted("today", true, untilIdleAfter = 0)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.SetSelectedMuted(true))
        runCurrent()

        assertEquals(setOf("today", "week"), mutes.muted.value)
        assertEquals(mapOf("today" to 0L), mutes.temporary.value)
    }

    @Test
    fun `bulk unmute clears permanent and temporary mutes`() = runTest(main.testDispatcher) {
        mutes.setMuted("today", true)
        mutes.setMuted("week", true, untilIdleAfter = 0)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.SetSelectedMuted(false))
        runCurrent()

        assertTrue(mutes.muted.value.isEmpty())
        assertTrue(mutes.temporary.value.isEmpty())
        assertEquals(setOf("today", "week"), vm.state.value.selection)
    }

    @Test
    fun `a failed bulk delete keeps the pins of the sessions that remain`() = runTest(main.testDispatcher) {
        pins.setPinned("today", true)
        pins.setPinned("yesterday", true)
        val vm = vm()
        advanceUntilIdle()
        sessions.deleteFailures = setOf("yesterday")
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("yesterday"))

        vm.onEvent(SessionsEvent.RequestDeleteSelected)
        vm.onEvent(SessionsEvent.ConfirmDelete)
        advanceUntilIdle()

        assertEquals(setOf("yesterday"), pins.pinned())
    }

    @Test
    fun `manual unread marks group the selected sessions and the read filter finds them`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.MarkSelectedUnread)

        assertEquals(setOf("today", "week"), vm.state.value.manualUnread)
        assertEquals(setOf("today", "week"), unread.unread())
        assertEquals(DayBucket.Unread, vm.state.value.groups.first().bucket)
        assertEquals(setOf("today", "week"), vm.state.value.groups.first().sessions.mapTo(HashSet()) { it.id })
        assertEquals(setOf("today", "week"), vm.state.value.selection)

        vm.onEvent(SessionsEvent.ToggleRead(SessionRead.Unread))
        advanceUntilIdle()
        assertEquals(setOf("today", "week"), vm.state.value.ids().toSet())
    }

    @Test
    fun `marking unread shows the local-only message`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val effects = mutableListOf<SessionsEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.MarkSelectedUnread)
        advanceUntilIdle()

        assertTrue(effects.any { it is SessionsEffect.ShowMessage })
        collector.cancel()
    }

    @Test
    fun `mark read clears manual marks and reports the server unread sessions as read`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(
            listOf(
                session("unread", now - hour, idleAt = 10, viewedAt = 5),
                session("read", now - hour),
            ),
        )
        val vm = vm(repository)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("unread"))
        vm.onEvent(SessionsEvent.ToggleSelection("read"))
        vm.onEvent(SessionsEvent.MarkSelectedUnread)
        assertEquals(setOf("read"), unread.unread())

        vm.onEvent(SessionsEvent.StartSelection("unread"))
        vm.onEvent(SessionsEvent.ToggleSelection("read"))
        vm.onEvent(SessionsEvent.MarkSelectedRead)
        advanceUntilIdle()

        assertTrue(vm.state.value.manualUnread.isEmpty())
        assertTrue(unread.unread().isEmpty())
        assertEquals(listOf("unread" to 10L), repository.viewedCalls)
        assertEquals(setOf("unread", "read"), vm.state.value.selection)
    }

    @Test
    fun `the selection remains after an action so another action can follow`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))

        vm.onEvent(SessionsEvent.MarkSelectedRead)
        advanceUntilIdle()

        assertEquals(setOf("today", "week"), vm.state.value.selection)
        vm.onEvent(SessionsEvent.SetSelectedArchived(true))
        advanceUntilIdle()

        assertEquals(listOf("today", "week"), sessions.archivedCalls.map { it.first })
    }

    @Test
    fun `opening a marked session clears its unread mark`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.MarkSelectedUnread)
        assertTrue("today" in unread.unread())

        vm.onEvent(SessionsEvent.Open("today"))
        advanceUntilIdle()

        assertTrue(unread.unread().isEmpty())
        assertTrue(vm.state.value.manualUnread.isEmpty())
    }

    @Test
    fun `marking unread is unavailable while unread state is off`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionListView = SessionListView.All, unreadSessions = UnreadSessions.Off)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))

        vm.onEvent(SessionsEvent.MarkSelectedUnread)

        assertTrue(unread.unread().isEmpty())
        assertEquals(setOf("today"), vm.state.value.selection)
    }

    @Test
    fun `a deleted session forgets its unread mark`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.MarkSelectedUnread)

        events.flow.emit(ServerEvent.SessionChanged("today", deleted = true))
        advanceUntilIdle()

        assertTrue(unread.unread().isEmpty())
    }

    @Test
    fun `marking all read clears manual unread marks`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.MarkSelectedUnread)

        vm.onEvent(SessionsEvent.MarkAllRead)
        advanceUntilIdle()

        assertTrue(unread.unread().isEmpty())
        assertTrue(vm.state.value.manualUnread.isEmpty())
    }

    @Test
    fun `rename is available only with one selected session`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.RenameSelected)
        assertEquals("today", vm.state.value.renaming?.id)
        assertTrue(vm.state.value.selection.isEmpty())

        vm.onEvent(SessionsEvent.DismissDialog)
        vm.onEvent(SessionsEvent.StartSelection("today"))
        vm.onEvent(SessionsEvent.ToggleSelection("week"))
        vm.onEvent(SessionsEvent.RenameSelected)
        assertNull(vm.state.value.renaming)
        assertEquals(setOf("today", "week"), vm.state.value.selection)
    }

    /** Runs [block] with the list visible, and always hides it again: its timer never ends by itself. */
    private suspend fun shown(vm: SessionsViewModel, block: suspend () -> Unit) {
        vm.onEvent(SessionsEvent.Visible(true))
        try {
            block()
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    private fun titles(vm: SessionsViewModel) = vm.state.value.groups.flatMap { g -> g.sessions.map { it.title } }

    private fun row(vm: SessionsViewModel, id: String) = vm.state.value.groups.flatMap { it.sessions }.first { it.id == id }

    /** Nineteen sessions, each in its own project. */
    private fun projects19() = (1..19).map { session("s$it", now - it * 60_000L, directory = "/d/$it") }

    private fun renamed(id: String, title: String, at: Long = now) =
        ServerEvent.SessionChanged(id, change = ServerEvent.SessionChange.Renamed(title), at = at)

    private fun created(id: String, parent: String? = null) =
        ServerEvent.SessionChanged(id, change = ServerEvent.SessionChange.Created(parent), at = now)

    // ---- The list follows session events (#423)

    @Test
    fun `a burst of subagents starting and working never reads the list or a session`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            val lists = sessions.listCalls
            val shells = chat.shellReads

            repeat(20) { n ->
                events.flow.emit(created("sub$n", parent = "today"))
                events.flow.emit(renamed("sub$n", "Explore $n"))
                events.flow.emit(ServerEvent.SessionChanged("sub$n", change = ServerEvent.SessionChange.Metadata))
                events.flow.emit(ServerEvent.ExecutionStarted("sub$n"))
                events.flow.emit(ServerEvent.ExecutionEnded("sub$n", SessionOutcome.Succeeded))
                advanceTimeBy(100)
            }
            advanceTimeBy(5_000)

            assertEquals(lists, sessions.listCalls)
            assertTrue(sessions.getCalls.isEmpty())
            // What runs under the rows was not asked project by project either.
            assertEquals(shells, chat.shellReads)
            assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())
        }
    }

    @Test
    fun `a rename changes the row without any request and the stored list follows`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            val lists = sessions.listCalls
            val active = sessions.activeCalls
            val shells = chat.shellReads
            val requests = chat.permissionReads.size

            events.flow.emit(renamed("old", "Named by the agent"))
            advanceTimeBy(5_000)

            assertEquals("Named by the agent", row(vm, "old").title)
            // The server stores the event's time as the last update: the row moves to the top.
            assertEquals(listOf("old", "today", "yesterday", "week"), vm.state.value.ids())
            assertEquals(lists, sessions.listCalls)
            assertTrue(sessions.getCalls.isEmpty())
            assertEquals(active, sessions.activeCalls)
            assertEquals(shells, chat.shellReads)
            assertEquals(requests, chat.permissionReads.size)
            val (directory, stored) = sessions.keptLists.last()
            assertNull(directory)
            assertEquals("Named by the agent", stored.first { it.id == "old" }.title)
            assertEquals(4, stored.size)
        }
    }

    @Test
    fun `an ended execution reads that one session and never the list`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val lists = sessions.listCalls
        sessions.byId["week"] = session("week", now, outcome = SessionOutcome.Failed, idleAt = now)

        events.flow.emit(ServerEvent.ExecutionEnded("week", SessionOutcome.Failed))
        advanceUntilIdle()

        assertEquals(listOf("week"), sessions.getCalls)
        assertEquals(lists, sessions.listCalls)
        assertEquals(SessionOutcome.Failed, row(vm, "week").outcome)
        // Its turn ended unseen: it is unread now, and first.
        assertEquals(listOf("week"), vm.state.value.unreadGroup.map { it.id })
        assertEquals(4, vm.state.value.ids().distinct().size)
    }

    @Test
    fun `several events about one session read it once`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        events.flow.emit(ServerEvent.SessionChanged("week"))
        events.flow.emit(ServerEvent.ExecutionEnded("week", SessionOutcome.Succeeded))
        events.flow.emit(ServerEvent.SessionChanged("week"))
        advanceUntilIdle()

        assertEquals(listOf("week"), sessions.getCalls)
        assertEquals(4, vm.state.value.ids().size)
    }

    @Test
    fun `a new root session is read and listed and a fork too`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val lists = sessions.listCalls
        sessions.byId["fresh"] = session("fresh", now)
        sessions.byId["copy"] = session("copy", now - 1)

        events.flow.emit(created("fresh"))
        events.flow.emit(ServerEvent.SessionChanged("copy", change = ServerEvent.SessionChange.Forked, at = now))
        advanceUntilIdle()

        assertEquals(setOf("fresh", "copy"), sessions.getCalls.toSet())
        assertEquals(lists, sessions.listCalls)
        assertEquals(listOf("fresh", "copy", "today", "yesterday", "week", "old"), vm.state.value.ids())
        // Told again, it is still one row.
        events.flow.emit(created("fresh"))
        advanceUntilIdle()
        assertEquals(6, vm.state.value.ids().size)
    }

    @Test
    fun `a session that turns out to be a subagent is read once and never listed`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        sessions.byId["sub"] = session("sub", now).copy(parentId = "today")

        // Started before this app connected: its creation was never seen.
        events.flow.emit(renamed("sub", "Explore"))
        advanceUntilIdle()
        events.flow.emit(ServerEvent.ExecutionEnded("sub", SessionOutcome.Succeeded))
        events.flow.emit(renamed("sub", "Explore more"))
        advanceUntilIdle()

        assertEquals(listOf("sub"), sessions.getCalls)
        assertFalse("sub" in vm.state.value.ids())
    }

    @Test
    fun `archiving and restoring follow the statuses shown`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val lists = sessions.listCalls
        vm.onEvent(SessionsEvent.StartSelection("week"))

        events.flow.emit(ServerEvent.SessionChanged("week", change = ServerEvent.SessionChange.Archived, at = now))
        advanceUntilIdle()
        assertEquals(listOf("today", "yesterday", "old"), vm.state.value.ids())
        assertTrue(vm.state.value.selection.isEmpty())
        // Another session archived elsewhere was never listed here: nothing to read.
        events.flow.emit(ServerEvent.SessionChanged("elsewhere", change = ServerEvent.SessionChange.Archived, at = now))
        advanceUntilIdle()
        assertTrue(sessions.getCalls.isEmpty())

        // Restored, it is not among the rows: it is read and comes back.
        sessions.byId["week"] = session("week", now)
        events.flow.emit(ServerEvent.SessionChanged("week", change = ServerEvent.SessionChange.Unarchived, at = now))
        advanceUntilIdle()
        assertEquals(listOf("week"), sessions.getCalls)
        assertEquals(listOf("week", "today", "yesterday", "old"), vm.state.value.ids())
        assertEquals(lists, sessions.listCalls)
    }

    @Test
    fun `with both statuses shown an archived session stays and shows as archived`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.ToggleStatus(SessionStatus.Archived))
        advanceUntilIdle()
        val lists = sessions.listCalls

        events.flow.emit(ServerEvent.SessionChanged("week", change = ServerEvent.SessionChange.Archived, at = now))
        advanceUntilIdle()

        assertEquals(now, row(vm, "week").archivedAt)
        assertEquals(lists, sessions.listCalls)
        assertTrue(sessions.getCalls.isEmpty())
    }

    @Test
    fun `a move follows the project shown`() = runTest(main.testDispatcher) {
        sessions.directoryResults["/p/today"] = Result.success(listOf(session("today", now - hour)))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        advanceUntilIdle()
        assertEquals(listOf("today"), vm.state.value.ids())
        val lists = sessions.listCalls

        // Another session moves into the project shown: it is read and listed.
        sessions.byId["week"] = session("week", now, directory = "/p/today")
        events.flow.emit(ServerEvent.SessionChanged("week", relocation = ServerEvent.SessionLocation("/p/today", "p"), at = now))
        advanceUntilIdle()
        assertEquals(listOf("week", "today"), vm.state.value.ids())

        // A listed one moves out of it: its row leaves without a request.
        val reads = sessions.getCalls.size
        events.flow.emit(ServerEvent.SessionChanged("today", relocation = ServerEvent.SessionLocation("/p/elsewhere", "q"), at = now))
        advanceUntilIdle()
        assertEquals(listOf("week"), vm.state.value.ids())
        assertEquals(reads, sessions.getCalls.size)
        assertEquals(lists, sessions.listCalls)
    }

    @Test
    fun `without a project filter a move changes the row's directory`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        events.flow.emit(ServerEvent.SessionChanged("week", relocation = ServerEvent.SessionLocation("/trees/feature", "q"), at = now))
        advanceUntilIdle()

        assertEquals("/trees/feature", row(vm, "week").directory)
        assertEquals("q", row(vm, "week").projectId)
        assertEquals("/trees/feature", vm.state.value.sessionDirectories["week"])
        assertTrue(sessions.getCalls.isEmpty())
    }

    @Test
    fun `a reconnect reads the whole list once`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val lists = sessions.listCalls
        sessions.listResult = Result.success(listOf(session("only", now)))

        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()

        assertEquals(lists + 1, sessions.listCalls)
        assertEquals(listOf("only"), vm.state.value.ids())
    }

    @Test
    fun `a session that cannot be read falls back to one list and one that is gone leaves`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val lists = sessions.listCalls

        sessions.getFailures = setOf("week")
        sessions.listResult = Result.success(listOf(session("week", now), session("today", now - hour)))
        events.flow.emit(ServerEvent.ExecutionEnded("week", SessionOutcome.Succeeded))
        events.flow.emit(ServerEvent.ExecutionEnded("today", SessionOutcome.Succeeded))
        advanceUntilIdle()
        // One list for the failed read, however many rows changed; never a stale or doubled row.
        assertEquals(lists + 1, sessions.listCalls)
        assertEquals(listOf("week", "today"), vm.state.value.ids())

        // The server no longer has it.
        sessions.getFailures = emptySet()
        sessions.listResult = Result.success(listOf(session("week", now)))
        events.flow.emit(ServerEvent.ExecutionEnded("today", SessionOutcome.Succeeded))
        advanceUntilIdle()
        assertEquals(listOf("week"), vm.state.value.ids())
        assertEquals(lists + 1, sessions.listCalls)
    }

    @Test
    fun `more changed rows than are worth reading one by one are read as one list`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(projects19())
        val vm = vm(repository)
        advanceUntilIdle()
        val lists = repository.listCalls

        (1..12).forEach { events.flow.emit(ServerEvent.ExecutionEnded("s$it", SessionOutcome.Succeeded)) }
        advanceUntilIdle()

        assertEquals(lists + 1, repository.listCalls)
        assertTrue(repository.getCalls.isEmpty())
    }

    @Test
    fun `under a search a changed session reads the list once and a subagent reads nothing`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.QueryChanged("title"))
        advanceUntilIdle()
        val lists = sessions.listCalls

        events.flow.emit(created("sub", parent = "today"))
        events.flow.emit(ServerEvent.ExecutionEnded("sub", SessionOutcome.Succeeded))
        advanceUntilIdle()
        assertEquals(lists, sessions.listCalls)

        // Which titles match is the server's to say: the search is asked again, once for the burst.
        events.flow.emit(ServerEvent.ExecutionEnded("today", SessionOutcome.Succeeded))
        events.flow.emit(renamed("week", "Other"))
        events.flow.emit(created("fresh"))
        advanceUntilIdle()
        assertEquals(lists + 1, sessions.listCalls)
        assertEquals("title", sessions.lastSearch)
        assertTrue(sessions.getCalls.isEmpty())
        // A list read for a search is never stored as the list of every session.
        assertTrue(sessions.keptLists.isEmpty())
    }

    @Test
    fun `a date range keeps applying to rows changed by events`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.SetDateFilter(SessionDateFilter.Today))
        advanceUntilIdle()
        assertEquals(listOf("today"), vm.state.value.ids())

        // An old session worked again: it is in the range now.
        sessions.byId["old"] = session("old", now)
        events.flow.emit(ServerEvent.ExecutionEnded("old", SessionOutcome.Succeeded))
        advanceUntilIdle()
        assertEquals(listOf("old", "today"), vm.state.value.ids())
        // A range is not what the stored list of every session holds.
        assertTrue(sessions.keptLists.isEmpty())
    }

    @Test
    fun `pins, unread marks and the pinned session beyond the page survive a changed row`() = runTest(main.testDispatcher) {
        sessions.byId["ancient"] = session("ancient", now - 400 * 24 * hour)
        pins.setPinned("ancient", true)
        unread.setUnread("yesterday", true)
        val vm = vm()
        advanceUntilIdle()
        assertEquals(listOf("ancient"), vm.state.value.groups.first().sessions.map { it.id })

        events.flow.emit(renamed("ancient", "Pinned and renamed", at = now - 400 * 24 * hour))
        events.flow.emit(renamed("week", "Week renamed"))
        advanceUntilIdle()

        assertEquals(DayBucket.Pinned, vm.state.value.groups.first().bucket)
        assertEquals("Pinned and renamed", vm.state.value.groups.first().sessions.single().title)
        assertEquals(listOf("yesterday"), vm.state.value.unreadGroup.map { it.id })
        assertEquals(setOf("yesterday"), vm.state.value.manualUnread)
        assertEquals(5, vm.state.value.ids().distinct().size)
        // The stored list is the server's page: the row read only for its pin is not part of it.
        val stored = sessions.keptLists.last().second
        assertFalse(stored.any { it.id == "ancient" })
        assertEquals("Week renamed", stored.first { it.id == "week" }.title)
    }

    @Test
    fun `a viewed mark is not undone by an older answer`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(listOf(session("today", now - hour, idleAt = 10)))
        val vm = vm(repository)
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        repository.getGate = gate

        events.flow.emit(ServerEvent.ExecutionEnded("today", SessionOutcome.Succeeded))
        advanceTimeBy(1_000)
        // The session is being read; it is viewed before the answer, which still says unread.
        events.flow.emit(ServerEvent.Viewed("today", idleAt = 10))
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(row(vm, "today").isUnread)
    }

    @Test
    fun `a change during a read of the same session is not lost to the older answer`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        sessions.getGate = gate

        events.flow.emit(ServerEvent.ExecutionEnded("week", SessionOutcome.Succeeded))
        advanceTimeBy(1_000)
        assertEquals(listOf("week"), sessions.getCalls)
        // Renamed while the answer, which has the old title, is on its way.
        events.flow.emit(renamed("week", "Renamed meanwhile"))
        runCurrent()
        gate.complete(Unit)
        sessions.getGate = null
        sessions.byId["week"] = session("week", now).copy(title = "Renamed meanwhile")
        advanceUntilIdle()

        // It is read again, after the change.
        assertEquals(listOf("week", "week"), sessions.getCalls)
        assertEquals("Renamed meanwhile", row(vm, "week").title)
    }

    @Test
    fun `events during a list load are applied again after its answer`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate
        vm.onEvent(SessionsEvent.Refresh)
        runCurrent()
        val lists = sessions.listCalls

        // The server is answering with what it had before these.
        events.flow.emit(renamed("week", "Renamed meanwhile"))
        events.flow.emit(ServerEvent.SessionChanged("old", deleted = true))
        events.flow.emit(ServerEvent.ExecutionEnded("yesterday", SessionOutcome.Succeeded))
        runCurrent()
        assertEquals("Renamed meanwhile", row(vm, "week").title)
        assertTrue(sessions.getCalls.isEmpty())
        sessions.byId["yesterday"] = session("yesterday", now + 1, outcome = SessionOutcome.Succeeded)
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(lists + 1, sessions.listCalls)
        assertEquals("Renamed meanwhile", row(vm, "week").title)
        assertFalse("old" in vm.state.value.ids())
        assertEquals(listOf("yesterday"), sessions.getCalls)
        assertEquals(SessionOutcome.Succeeded, row(vm, "yesterday").outcome)
    }

    @Test
    fun `a list that fails still reads the sessions whose events it was to include`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate
        sessions.byId["week"] = session("week", now, outcome = SessionOutcome.Succeeded)
        sessions.listResult = Result.failure(OpenCodeError.Server(500, null, "broken"))
        vm.onEvent(SessionsEvent.Refresh)
        runCurrent()

        events.flow.emit(ServerEvent.ExecutionEnded("week", SessionOutcome.Succeeded))
        runCurrent()
        assertTrue(sessions.getCalls.isEmpty())
        gate.complete(Unit)
        advanceUntilIdle()

        // The rows shown stay, and the one that changed is read by itself.
        assertEquals(listOf("week"), sessions.getCalls)
        assertEquals(listOf("week", "today", "yesterday", "old"), vm.state.value.ids())
        assertEquals(SessionOutcome.Succeeded, row(vm, "week").outcome)
    }

    // ---- When the whole list is read: start, return, reconnect, server change, refresh

    @Test
    fun `the start shows the stored list at once and reads the server once when the stream connects`() = runTest(main.testDispatcher) {
        events.state.value = ConnectionState.Connecting
        sessions.storedLists["s1" to null] = listOf(session("cached", now))
        val vm = vm()
        vm.onEvent(SessionsEvent.Visible(true))
        try {
            runCurrent()
            assertEquals(listOf("cached"), vm.state.value.ids())
            assertFalse(vm.state.value.loading)
            assertEquals(0, sessions.listCalls)

            advanceTimeBy(300)
            events.state.value = ConnectionState.Connected
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(5_000)

            assertEquals(1, sessions.listCalls)
            assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())
            // The running sessions read with the list are not read again for the work under the rows.
            assertEquals(1, sessions.activeCalls)
            assertEquals(4, chat.shellReads)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a stream that does not connect delays the first read only briefly`() = runTest(main.testDispatcher) {
        events.state.value = ConnectionState.Reconnecting
        val vm = vm()
        runCurrent()
        assertEquals(0, sessions.listCalls)

        advanceTimeBy(1_100)
        assertEquals(1, sessions.listCalls)
        assertEquals(4, vm.state.value.ids().size)

        // When it connects at last, what happened before it is unknown: the list is read again.
        events.state.value = ConnectionState.Connected
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()
        assertEquals(2, sessions.listCalls)
    }

    @Test
    fun `nothing is read while the list is away and its return reads the list once`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        advanceTimeBy(2_000)
        vm.onEvent(SessionsEvent.Visible(false))
        val lists = sessions.listCalls
        val active = sessions.activeCalls
        val shells = chat.shellReads

        // The stream stays connected (notifications keep it): events keep arriving.
        sessions.listResult = Result.success(
            listOf(session("fresh", now), session("today", now - 1, outcome = SessionOutcome.Succeeded), session("week", now - 3 * 24 * hour)),
        )
        events.flow.emit(created("fresh"))
        events.flow.emit(ServerEvent.ExecutionEnded("today", SessionOutcome.Succeeded))
        events.flow.emit(renamed("week", "Renamed while away"))
        events.flow.emit(ServerEvent.SessionChanged("old", deleted = true))
        events.flow.emit(ServerEvent.Connected)
        advanceTimeBy(120_000)
        assertEquals(lists, sessions.listCalls)
        assertTrue(sessions.getCalls.isEmpty())
        assertEquals(active, sessions.activeCalls)
        assertEquals(shells, chat.shellReads)
        // What an event says by itself is applied even so.
        assertEquals("Renamed while away", row(vm, "week").title)
        assertFalse("old" in vm.state.value.ids())

        vm.onEvent(SessionsEvent.Visible(true))
        try {
            advanceTimeBy(5_000)
            assertEquals(lists + 1, sessions.listCalls)
            assertEquals(listOf("fresh", "today", "week"), vm.state.value.ids())
            assertEquals(SessionOutcome.Succeeded, row(vm, "today").outcome)
            assertEquals(active + 1, sessions.activeCalls)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a return and the stream reconnecting with it read the list once`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        advanceTimeBy(2_000)
        // In the background the stream stops.
        vm.onEvent(SessionsEvent.Visible(false))
        events.state.value = ConnectionState.Disconnected
        runCurrent()
        val lists = sessions.listCalls

        vm.onEvent(SessionsEvent.Visible(true))
        try {
            events.state.value = ConnectionState.Connecting
            advanceTimeBy(200)
            assertEquals(lists, sessions.listCalls)
            events.state.value = ConnectionState.Connected
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(5_000)
            assertEquals(lists + 1, sessions.listCalls)

            // A later reconnect is another matter: it is read again.
            events.state.value = ConnectionState.Reconnecting
            runCurrent()
            events.state.value = ConnectionState.Connected
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(5_000)
            assertEquals(lists + 2, sessions.listCalls)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a list that fails while the stream is connected is read again by itself`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        advanceTimeBy(2_000)
        vm.onEvent(SessionsEvent.Visible(false))
        // The request goes out on a connection that died in the background; the stream is on another one.
        sessions.listResult = Result.failure(OpenCodeError.Unreachable("timeout"))

        vm.onEvent(SessionsEvent.Visible(true))
        try {
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(1_000)
            assertEquals(listOf("today", "yesterday", "week", "old"), vm.state.value.ids())

            sessions.listResult = Result.success(listOf(session("changed", now)))
            advanceTimeBy(10_000)
            assertEquals(listOf("changed"), vm.state.value.ids())
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a list that keeps failing is asked a few times only and never while away`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        sessions.listResult = Result.failure(OpenCodeError.Unreachable("timeout"))
        val before = sessions.listCalls
        try {
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(600_000)
            assertEquals(before + 6, sessions.listCalls)

            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(100)
            val asked = sessions.listCalls
            vm.onEvent(SessionsEvent.Visible(false))
            advanceTimeBy(600_000)
            assertEquals(asked, sessions.listCalls)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `an event after the return's list was asked is not lost`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.Visible(true))
        advanceTimeBy(2_000)
        vm.onEvent(SessionsEvent.Visible(false))
        val gate = CompletableDeferred<Unit>()
        sessions.gate = gate

        vm.onEvent(SessionsEvent.Visible(true))
        try {
            runCurrent()
            // The list is on its way without this change, which also arrives after the connection.
            events.flow.emit(ServerEvent.Connected)
            events.flow.emit(renamed("old", "Newer than the answer"))
            runCurrent()
            gate.complete(Unit)
            advanceTimeBy(5_000)

            assertEquals("Newer than the answer", row(vm, "old").title)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a manual refresh reads the list again and keeps what the user chose`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.ToggleOutcome(SessionOutcome.Failed))
        vm.onEvent(SessionsEvent.FilterChanged("/p/today"))
        advanceUntilIdle()
        val lists = sessions.listCalls

        vm.onEvent(SessionsEvent.Refresh)
        advanceUntilIdle()

        assertEquals(lists + 1, sessions.listCalls)
        assertEquals("/p/today", sessions.lastDirectory)
        assertEquals("/p/today", vm.state.value.directoryFilter)
        assertEquals(setOf(SessionOutcome.Failed), vm.state.value.filters.outcomes)
    }

    @Test
    fun `changing server forgets what was being read for the previous one`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        sessions.getGate = gate
        events.flow.emit(ServerEvent.ExecutionEnded("week", SessionOutcome.Succeeded))
        advanceTimeBy(1_000)

        sessions.listResult = Result.success(listOf(session("other", now)))
        servers.activate("s2")
        advanceTimeBy(1_000)
        gate.complete(Unit)
        advanceUntilIdle()

        // The answer about the previous server's session never becomes a row of this one.
        assertEquals(listOf("other"), vm.state.value.ids())
        assertEquals("s2", vm.state.value.serverId)
    }

    // ---- Running work is scanned where something happened (#383)

    @Test
    fun `an ended execution among nineteen projects reads one session and one project`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(projects19()).apply { activeIds = emptySet() }
        val vm = vm(repository)
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            assertEquals(19, chat.shellReads)
            val lists = repository.listCalls
            val active = repository.activeCalls

            events.flow.emit(ServerEvent.ExecutionStarted("s3"))
            advanceTimeBy(3_000)
            events.flow.emit(ServerEvent.ExecutionEnded("s3", SessionOutcome.Succeeded))
            advanceTimeBy(5_000)

            // Before: the list, the running sessions three times and every project twice (42 requests).
            assertEquals(lists, repository.listCalls)
            assertEquals(listOf("s3"), repository.getCalls)
            assertEquals(active + 1, repository.activeCalls)
            assertEquals(19 + 1, chat.shellReads)
            assertEquals("/d/3", chat.shellDirectories.last())
        }
    }

    @Test
    fun `the list and the work under its rows read the running sessions once`() = runTest(main.testDispatcher) {
        val repository = FakeSessionRepository(projects19())
        val vm = vm(repository)
        vm.onEvent(SessionsEvent.Visible(true))
        try {
            advanceTimeBy(5_000)
            assertEquals(1, repository.listCalls)
            assertEquals(1, repository.activeCalls)
            assertEquals(19, chat.shellReads)

            vm.onEvent(SessionsEvent.Refresh)
            advanceTimeBy(5_000)
            assertEquals(2, repository.listCalls)
            assertEquals(2, repository.activeCalls)
            assertEquals(38, chat.shellReads)
        } finally {
            vm.onEvent(SessionsEvent.Visible(false))
        }
    }

    @Test
    fun `a burst of command events scans their project once`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            val shells = chat.shellReads
            val active = sessions.activeCalls

            repeat(6) {
                events.flow.emit(ServerEvent.ShellsChanged("/p/week"))
                advanceTimeBy(100)
            }
            advanceTimeBy(3_000)

            assertEquals(shells + 1, chat.shellReads)
            assertEquals("/p/week", chat.shellDirectories.last())
            assertEquals(active + 1, sessions.activeCalls)
            // A project no row is in changes nothing shown.
            events.flow.emit(ServerEvent.ShellsChanged("/p/unlisted"))
            advanceTimeBy(3_000)
            assertEquals(shells + 1, chat.shellReads)
            // A command in a subfolder of a row's project is that row's to show.
            events.flow.emit(ServerEvent.ShellsChanged("/p/week/packages/app"))
            advanceTimeBy(3_000)
            assertEquals(shells + 2, chat.shellReads)
            assertEquals("/p/week", chat.shellDirectories.last())
        }
    }

    @Test
    fun `an event during a scan causes another scan instead of being taken as read`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            val shells = chat.shellReads
            val gate = CompletableDeferred<Unit>()
            chat.shellGate = gate

            events.flow.emit(ServerEvent.ShellsChanged("/p/week"))
            advanceTimeBy(1_500)
            assertEquals(shells + 1, chat.shellReads)
            // The slow answer is about a moment before this command started.
            chat.commands = listOf(RunningCommand("sh", "build", "/p/week", 1, sessionId = "week"))
            events.flow.emit(ServerEvent.ShellsChanged("/p/week"))
            runCurrent()
            chat.shellGate = null
            gate.complete(Unit)
            advanceTimeBy(3_000)

            assertEquals(shells + 2, chat.shellReads)
            assertEquals(1, vm.state.value.work["week"]?.commands?.size)
        }
    }

    @Test
    fun `a command shows when it starts, leaves when it ends and a missed end is found on reconnect`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            assertTrue(vm.state.value.work.isEmpty())

            // shell.created, as recorded in shell_running_events.sse: only its project is told.
            chat.commands = listOf(RunningCommand("sh", "for i in 1..30", "/p/today", 1, sessionId = "today"))
            events.flow.emit(ServerEvent.ShellsChanged("/p/today"))
            advanceTimeBy(1_500)
            assertEquals(1, vm.state.value.work["today"]?.commands?.size)

            // shell.exited.
            chat.commands = emptyList()
            events.flow.emit(ServerEvent.ShellsChanged("/p/today"))
            advanceTimeBy(1_500)
            assertNull(vm.state.value.work["today"])

            // Started again; the stream drops and its end is never told.
            chat.commands = listOf(RunningCommand("sh2", "for i in 1..30", "/p/today", 2, sessionId = "today"))
            events.flow.emit(ServerEvent.ShellsChanged("/p/today"))
            advanceTimeBy(1_500)
            assertEquals(1, vm.state.value.work["today"]?.commands?.size)
            events.state.value = ConnectionState.Reconnecting
            chat.commands = emptyList()
            val offline = chat.shellReads
            advanceTimeBy(40_000)
            // Offline nothing is asked: it would only fail.
            assertEquals(offline, chat.shellReads)
            assertEquals(1, vm.state.value.work["today"]?.commands?.size)

            events.state.value = ConnectionState.Connected
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(3_000)
            assertNull(vm.state.value.work["today"])
        }
    }

    @Test
    fun `a command is never counted under a session only because it runs in its directory`() = runTest(main.testDispatcher) {
        sessions.activeIds = setOf("sub")
        // An idle subagent of `week` owns a command running in the directory of `today`.
        sessions.byId["sub"] = session("sub", now, directory = "/p/today").copy(parentId = "week")
        chat.commands = listOf(
            RunningCommand("owned", "watch", "/p/today", 1, sessionId = "sub"),
            RunningCommand("unowned", "serve", "/p/today", 1, sessionId = null),
        )
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            assertNull(vm.state.value.work["today"])
            assertEquals(listOf("owned"), vm.state.value.work["week"]?.commands?.map { it.id })
        }
    }

    @Test
    fun `nothing at work means nothing asked between the scans of every project`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            val shells = chat.shellReads
            val active = sessions.activeCalls

            advanceTimeBy(50_000)
            assertEquals(shells, chat.shellReads)
            assertEquals(active, sessions.activeCalls)

            advanceTimeBy(15_000)
            assertEquals(shells + 4, chat.shellReads)
            assertEquals(active + 1, sessions.activeCalls)
        }
    }

    @Test
    fun `a missing project directory is asked less and less until something happens in it`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        chat.missing = setOf("/p/old")
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            fun asked() = chat.shellDirectories.count { it == "/p/old" }
            assertEquals(1, asked())

            // Ten more scans of every project: asked again after 1, then 2, then 4 scans sat out.
            advanceTimeBy(10 * 60_000L)
            assertEquals(4, asked())
            // The other projects were asked every time.
            assertEquals(11, chat.shellDirectories.count { it == "/p/week" })

            // A reconnect asks it once more, and keeps backing off when it is still missing.
            events.flow.emit(ServerEvent.Connected)
            advanceTimeBy(3_000)
            assertEquals(5, asked())

            // So does a turn ending in it.
            events.flow.emit(ServerEvent.ExecutionEnded("old", SessionOutcome.Succeeded))
            advanceTimeBy(3_000)
            assertEquals(6, asked())

            // A command there proves it is back: asked at once, then with every scan again.
            chat.missing = emptySet()
            chat.commands = listOf(RunningCommand("sh", "watch", "/p/old", 1, sessionId = "old"))
            events.flow.emit(ServerEvent.ShellsChanged("/p/old"))
            advanceTimeBy(1_500)
            assertEquals(7, asked())
            assertEquals(1, vm.state.value.work["old"]?.commands?.size)
            advanceTimeBy(70_000)
            assertTrue(asked() >= 8)
        }
    }

    @Test
    fun `a project that cannot be read keeps its counts through scans that skip it`() = runTest(main.testDispatcher) {
        sessions.activeIds = emptySet()
        chat.commands = listOf(
            RunningCommand("a", "watch", "/p/today", 1, sessionId = "today"),
            RunningCommand("b", "serve", "/p/week", 1, sessionId = "week"),
        )
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            assertEquals(setOf("today", "week"), vm.state.value.work.keys)

            // Its project fails; another project changes and only that one is scanned.
            chat.failing = setOf("/p/today")
            events.flow.emit(ServerEvent.ShellsChanged("/p/today"))
            advanceTimeBy(1_500)
            chat.commands = listOf(RunningCommand("a", "watch", "/p/today", 1, sessionId = "today"))
            events.flow.emit(ServerEvent.ShellsChanged("/p/week"))
            advanceTimeBy(1_500)

            assertEquals(1, vm.state.value.work["today"]?.commands?.size)
            assertNull(vm.state.value.work["week"])
        }
    }

    @Test
    fun `a request event reads the requests of its session only`() = runTest(main.testDispatcher) {
        sessions.activeIds = setOf("today", "week")
        val vm = vm()
        advanceUntilIdle()
        shown(vm) {
            advanceTimeBy(2_000)
            chat.permissionReads.clear()
            chat.pendingPermissions = mapOf("week" to listOf(PermissionRequest("p1", "week", "bash", listOf("rm"), null, false)))

            events.flow.emit(ServerEvent.PermissionChanged("week"))
            advanceTimeBy(1_000)

            assertEquals(listOf("week"), chat.permissionReads)
            assertEquals(SessionWaiting.Permission, vm.state.value.waiting["week"])
            // What the other running session waited for is untouched.
            chat.pendingForms = mapOf("today" to listOf(Form("f1", "today", "Which one?", emptyList())))
            events.flow.emit(ServerEvent.FormsChanged("today"))
            advanceTimeBy(1_000)
            assertEquals(SessionWaiting.Permission, vm.state.value.waiting["week"])
            assertEquals(SessionWaiting.Answer, vm.state.value.waiting["today"])
        }
    }

    @Test
    fun `a server change during a scan shows nothing of the previous server`() = runTest(main.testDispatcher) {
        chat.commands = listOf(RunningCommand("sh", "watch", "/p/today", 1, sessionId = "today"))
        val vm = vm()
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        chat.shellGate = gate
        shown(vm) {
            advanceTimeBy(500)
            sessions.listResult = Result.success(listOf(session("other", now)))
            servers.activate("s2")
            runCurrent()
            chat.commands = emptyList()
            chat.shellGate = null
            gate.complete(Unit)
            advanceTimeBy(5_000)

            assertEquals("s2", vm.state.value.serverId)
            assertTrue(vm.state.value.work.isEmpty())
        }
    }

    @Test
    fun `needs attention lists waiting sessions first, read or not, then unread ones, and All shows every session`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionAttention = true)
        val repository = FakeSessionRepository(
            listOf(
                session("unread", now - hour, idleAt = 10, viewedAt = 5),
                session("read", now - 2 * hour, idleAt = 10, viewedAt = 10),
                session("asking", now - 3 * hour, idleAt = 10, viewedAt = 10),
                session("old", now - 30 * 24 * hour),
            ),
        )
        repository.activeIds = setOf("asking")
        chat.pendingPermissions = mapOf("asking" to listOf(PermissionRequest("per", "asking", "bash", listOf("git push"), null, canSave = false)))
        val vm = vm(repository)
        advanceUntilIdle()
        shown(vm) { advanceTimeBy(2_000) }
        advanceUntilIdle()

        assertEquals(
            listOf(DayBucket.Waiting to listOf("asking"), DayBucket.Unread to listOf("unread")),
            vm.state.value.groups.map { group -> group.bucket to group.sessions.map { it.id } },
        )
        assertEquals(2, vm.state.value.attentionCount)

        vm.onEvent(SessionsEvent.SetListView(SessionListView.All))
        advanceUntilIdle()

        assertEquals(setOf("unread", "read", "asking", "old"), vm.state.value.ids().toSet())
        assertEquals(SessionListView.All, settings.settings.value.sessionListView)
        assertEquals(2, vm.state.value.attentionCount)
    }

    @Test
    fun `by default the list is plain even with a saved Needs attention view and a waiting session`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionListView = SessionListView.NeedsAttention)
        val repository = FakeSessionRepository(
            listOf(
                session("unread", now - hour, idleAt = 10, viewedAt = 5),
                session("asking", now - 2 * hour, idleAt = 10, viewedAt = 10),
            ),
        )
        repository.activeIds = setOf("asking")
        chat.pendingPermissions = mapOf("asking" to listOf(PermissionRequest("per", "asking", "bash", listOf("git push"), null, canSave = false)))
        val vm = vm(repository)
        advanceUntilIdle()
        shown(vm) { advanceTimeBy(2_000) }
        advanceUntilIdle()

        assertFalse(vm.state.value.attentionEnabled)
        assertEquals(SessionListView.All, vm.state.value.listView)
        assertFalse(vm.state.value.showsAttention)
        assertTrue(vm.state.value.groups.none { it.bucket == DayBucket.Waiting })
        assertEquals(setOf("unread", "asking"), vm.state.value.ids().toSet())
        vm.onEvent(SessionsEvent.StartReview)
        advanceUntilIdle()
        assertNull(vm.state.value.review)
    }

    @Test
    fun `switched off in Settings the list shows every session plainly and offers no review`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionAttention = true)
        val repository = FakeSessionRepository(
            listOf(session("unread", now - hour, idleAt = 10, viewedAt = 5), session("read", now - 2 * hour, idleAt = 10, viewedAt = 10)),
        )
        val vm = vm(repository)
        advanceUntilIdle()
        shown(vm) { advanceTimeBy(2_000) }
        advanceUntilIdle()
        assertEquals(listOf("unread"), vm.state.value.ids())

        settings.settings.value = AppSettings(sessionAttention = false)
        advanceUntilIdle()

        assertFalse(vm.state.value.attentionEnabled)
        assertFalse(vm.state.value.showsAttention)
        assertEquals(setOf("unread", "read"), vm.state.value.ids().toSet())
        vm.onEvent(SessionsEvent.StartReview)
        vm.onEvent(SessionsEvent.SetListView(SessionListView.NeedsAttention))
        advanceUntilIdle()
        assertNull(vm.state.value.review)
        assertFalse(vm.state.value.showsAttention)
        // The view chosen before stays saved for when the switch comes back on.
        assertEquals(SessionListView.NeedsAttention, settings.settings.value.sessionListView)

        settings.settings.value = AppSettings(sessionAttention = true)
        advanceUntilIdle()
        assertEquals(listOf("unread"), vm.state.value.ids())
    }

    @Test
    fun `a search looks through every session and an opened session stays listed until the list comes back`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionAttention = true)
        val repository = FakeSessionRepository(
            listOf(session("unread", now - hour, idleAt = 20, viewedAt = 5), session("read", now - 2 * hour, idleAt = 10, viewedAt = 10)),
        )
        val vm = vm(repository)
        advanceUntilIdle()
        assertEquals(listOf("unread"), vm.state.value.ids())

        vm.onEvent(SessionsEvent.QueryChanged("Title"))
        advanceUntilIdle()
        assertEquals(listOf("unread", "read"), vm.state.value.ids())
        vm.onEvent(SessionsEvent.QueryChanged(""))
        advanceUntilIdle()
        assertEquals(listOf("unread"), vm.state.value.ids())

        vm.onEvent(SessionsEvent.Open("unread"))
        events.flow.emit(ServerEvent.Viewed("unread", idleAt = 20))
        runCurrent()
        // Read in the chat beside the list: still listed, so the open chat does not vanish from it.
        assertEquals(listOf("unread"), vm.state.value.ids())

        shown(vm) {
            runCurrent()
            assertEquals(emptyList<String>(), vm.state.value.ids())
        }
    }

    @Test
    fun `the review sends a read only after the undo window, and undo leaves the server untouched`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionAttention = true)
        val repository = FakeSessionRepository(
            listOf(
                session("a", now - hour, idleAt = 20, viewedAt = 5),
                session("b", now - 2 * hour, idleAt = 30),
                session("read", now - 3 * hour, idleAt = 10, viewedAt = 10),
            ),
        )
        val vm = vm(repository)
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartReview)
        advanceUntilIdle()
        val review = vm.state.value.review!!
        assertEquals(listOf("a", "b"), review.queue)
        assertEquals("a", review.current)
        assertFalse(review.details.getValue("a").loading)

        vm.onEvent(SessionsEvent.ReviewMarkRead("a"))
        assertEquals("b", vm.state.value.review?.current)
        assertEquals(listOf("b"), vm.state.value.ids())
        advanceTimeBy(1_000)
        assertTrue(repository.viewedCalls.isEmpty())

        vm.onEvent(SessionsEvent.ReviewUndo)
        advanceUntilIdle()
        assertEquals("a", vm.state.value.review?.current)
        assertTrue(repository.viewedCalls.isEmpty())
        assertFalse("a" in unread.unread())
        assertEquals(listOf("a", "b"), vm.state.value.ids())

        vm.onEvent(SessionsEvent.ReviewMarkRead("a"))
        vm.onEvent(SessionsEvent.ReviewLater("b"))
        assertTrue(vm.state.value.review!!.done)
        advanceTimeBy(4_001)
        assertEquals(listOf("a" to 20L), repository.viewedCalls)
        assertEquals(1, vm.state.value.review!!.count(ReviewAction.Later))

        vm.onEvent(SessionsEvent.ReviewAgain)
        assertEquals(listOf("b"), vm.state.value.review?.queue)
        vm.onEvent(SessionsEvent.CloseReview)
        assertNull(vm.state.value.review)
    }

    @Test
    fun `undoing a read the server already has marks the session unread on this device, and closing sends held reads`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionAttention = true)
        val repository = FakeSessionRepository(
            listOf(session("a", now - hour, idleAt = 20, viewedAt = 5), session("b", now - 2 * hour, idleAt = 30)),
        )
        val vm = vm(repository)
        advanceUntilIdle()
        vm.onEvent(SessionsEvent.StartReview)
        vm.onEvent(SessionsEvent.ReviewMarkRead("a"))
        advanceTimeBy(4_001)
        assertEquals(listOf("a" to 20L), repository.viewedCalls)

        vm.onEvent(SessionsEvent.ReviewUndo)
        // The server never moves its watermark back: the mark is kept on this device.
        assertTrue("a" in unread.unread())
        assertEquals("a", vm.state.value.review?.current)
        assertEquals(listOf("a", "b"), vm.state.value.ids())

        vm.onEvent(SessionsEvent.ReviewLater("a"))
        vm.onEvent(SessionsEvent.ReviewMarkRead("b"))
        vm.onEvent(SessionsEvent.CloseReview)
        advanceUntilIdle()
        assertEquals(listOf("a" to 20L, "b" to 30L), repository.viewedCalls)
        assertNull(vm.state.value.review)
    }

    @Test
    fun `a card waiting for a permission is never marked read from the review and opens its chat`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(sessionAttention = true)
        sessions.activeIds = setOf("today")
        val request = PermissionRequest("per", "today", "bash", listOf("git push"), null, canSave = false)
        chat.pendingPermissions = mapOf("today" to listOf(request))
        val vm = vm()
        advanceUntilIdle()
        shown(vm) { advanceTimeBy(2_000) }
        advanceUntilIdle()

        vm.onEvent(SessionsEvent.StartReview)
        advanceUntilIdle()
        val review = vm.state.value.review!!
        assertEquals(listOf("today"), review.queue)
        assertEquals(AttentionReason.Permission, review.reasons["today"])
        assertEquals(request, review.details.getValue("today").permission)

        vm.onEvent(SessionsEvent.ReviewMarkRead("today"))
        assertEquals("today", vm.state.value.review?.current)

        val effect = async { vm.effect.first() }
        vm.onEvent(SessionsEvent.ReviewOpen("today"))
        assertEquals(SessionsEffect.OpenChat("today"), effect.await())
        assertTrue(vm.state.value.review!!.done)
        assertTrue(chat.replies.isEmpty())
    }

    private fun session(
        id: String,
        updated: Long,
        archivedAt: Long? = null,
        outcome: SessionOutcome? = null,
        idleAt: Long? = null,
        viewedAt: Long? = null,
        directory: String = "/p/$id",
    ) = Session(
        id = id, parentId = null, projectId = "p", title = "Title $id", directory = directory,
        agent = "build", model = null, cost = 0.0, tokens = TokenUsage(), outcome = outcome,
        createdAt = updated, updatedAt = updated, archivedAt = archivedAt,
        idleAt = idleAt, viewedAt = viewedAt,
    )
}

private class FakeSessionRepository(initial: List<Session>) : SessionRepository {
    var listResult: Result<List<Session>> = Result.success(initial)
    var deleteResult: Result<Unit> = Result.success(Unit)
    var deleteFailures: Set<String> = emptySet()
    val deleteCalls = mutableListOf<String>()
    var deleteGate: CompletableDeferred<Unit>? = null
    var activeDeletes = 0
    var maxActiveDeletes = 0
    var lastSearch: String? = null
    var lastDirectory: String? = null
    var lastArchived: Boolean? = null
    var archivedResult: Result<List<Session>>? = null
    var setArchivedResult: Result<Unit> = Result.success(Unit)
    var archiveFailures: Set<String> = emptySet()
    var archiveSupported = true
    var archiveGate: CompletableDeferred<Unit>? = null
    var activeArchives = 0
    var maxActiveArchives = 0
    var listCalls = 0
    val archivedCalls = mutableListOf<Pair<String, Boolean>>()
    val untilCalls = mutableListOf<Long>()
    val untilLimits = mutableListOf<Int>()

    /** Answers [listUntil] instead of [listResult]. */
    var untilResult: Result<List<Session>>? = null
    var temporary: String? = null
    val created = mutableListOf<String>()
    val createdModels = mutableListOf<ModelRef?>()
    val storedLists = mutableMapOf<Pair<String, String?>, List<Session>>()
    val storedProjects = mutableMapOf<String, List<Project>>()
    var cacheGate: CompletableDeferred<Unit>? = null

    /** When set, network loads wait for it. */
    var gate: CompletableDeferred<Unit>? = null

    /** Network loads of a directory wait for its gate, after [gate]. */
    val directoryGates = mutableMapOf<String?, CompletableDeferred<Unit>>()

    /** Answers for a directory instead of [listResult]. */
    val directoryResults = mutableMapOf<String?, Result<List<Session>>>()

    /** Answers for a search instead of [listResult]. */
    val searchResults = mutableMapOf<String, Result<List<Session>>>()

    /** Network loads of a search wait for its gate, after [gate]. */
    val searchGates = mutableMapOf<String, CompletableDeferred<Unit>>()

    /** Stores each successful list like the real repository: unsearched, not archived only. */
    var storesLists = false

    override suspend fun list(search: String?, directory: String?, limit: Int, archived: Boolean?): Result<List<Session>> {
        gate?.await()
        directoryGates[directory]?.await()
        search?.let { searchGates[it]?.await() }
        listCalls++
        lastSearch = search
        lastDirectory = directory
        lastArchived = archived
        val result = if (archived == true) archivedResult ?: listResult else search?.let(searchResults::get) ?: directoryResults[directory] ?: listResult
        if (storesLists && search == null && archived != true) result.onSuccess { storedLists["s1" to directory] = it }
        return result
    }
    override suspend fun listUntil(
        search: String?,
        directory: String?,
        limit: Int,
        archived: Boolean?,
        notBefore: Long,
    ): Result<List<Session>> {
        untilCalls += notBefore
        untilLimits += limit
        return untilResult ?: listResult
    }
    override suspend fun cachedList(serverId: String, directory: String?): List<Session>? {
        cacheGate?.await()
        return storedLists[serverId to directory]
    }
    override suspend fun cachedProjects(serverId: String): List<Project>? = storedProjects[serverId]

    /** Lists kept after a change to single rows, by directory filter. */
    val keptLists = mutableListOf<Pair<String?, List<Session>>>()
    override suspend fun cacheList(serverId: String, directory: String?, sessions: List<Session>) {
        keptLists += directory to sessions
        storedLists[serverId to directory] = sessions
    }

    var activeIds = setOf("today")
    var activeCalls = 0
    override suspend fun active(): Result<Set<String>> {
        activeCalls++
        return Result.success(activeIds)
    }

    /** Sessions the server has besides the listed ones: no longer listed, subagents, new ones. */
    val byId = mutableMapOf<String, Session>()
    val getCalls = mutableListOf<String>()
    var getFailures: Set<String> = emptySet()

    /** When set, reads of one session wait for it. */
    var getGate: CompletableDeferred<Unit>? = null
    override suspend fun get(sessionId: String): Result<Session> {
        getCalls += sessionId
        getGate?.await()
        if (sessionId in getFailures) return Result.failure(OpenCodeError.Unreachable("down"))
        val session = byId[sessionId] ?: listResult.getOrNull()?.firstOrNull { it.id == sessionId }
        return session?.let { Result.success(it) } ?: Result.failure(OpenCodeError.NotFound(sessionId))
    }
    override suspend fun create(directory: String, agent: String?, model: ModelRef?): Result<Session> {
        created += directory
        createdModels += model
        return listResult.map { it.first().copy(id = "new", directory = directory) }
    }
    var renameGate: CompletableDeferred<Unit>? = null
    override suspend fun rename(sessionId: String, title: String): Result<Unit> {
        renameGate?.await()
        return Result.success(Unit)
    }

    val viewedCalls = mutableListOf<Pair<String, Long>>()
    var viewFailures: Set<String> = emptySet()
    override suspend fun markViewed(sessionId: String, idleAt: Long): Result<Unit> {
        viewedCalls += sessionId to idleAt
        return if (sessionId in viewFailures) Result.failure(OpenCodeError.Unreachable("down")) else Result.success(Unit)
    }
    override suspend fun delete(sessionId: String): Result<Unit> {
        deleteCalls += sessionId
        activeDeletes++
        maxActiveDeletes = maxOf(maxActiveDeletes, activeDeletes)
        try {
            deleteGate?.await()
            if (deleteResult.isFailure) return deleteResult
            return if (sessionId in deleteFailures) Result.failure(OpenCodeError.Unreachable("down")) else Result.success(Unit)
        } finally {
            activeDeletes--
        }
    }
    override suspend fun setArchived(sessionId: String, archived: Boolean): Result<Unit> {
        archivedCalls += sessionId to archived
        activeArchives++
        maxActiveArchives = maxOf(maxActiveArchives, activeArchives)
        try {
            archiveGate?.await()
            if (setArchivedResult.isFailure) return setArchivedResult
            return if (sessionId in archiveFailures) Result.failure(OpenCodeError.Unreachable("down")) else Result.success(Unit)
        } finally {
            activeArchives--
        }
    }
    override suspend fun archiveSupported(): Boolean = archiveSupported
    override suspend fun temporaryDirectory(): String? = temporary
    override suspend fun fork(sessionId: String, beforeMessageId: String?): Result<Session> = Result.failure(UnsupportedOperationException())
    var serverProjects = listOf(Project("p", "/p/today", null, null, 0))
    override suspend fun export(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit) = error("unused")
    override suspend fun exportJson(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit) = error("unused")

    override suspend fun projects(): Result<List<Project>> {
        gate?.await()
        return Result.success(serverProjects)
    }
}

private class FakeChat : ChatRepository {
    val ahead = mutableListOf<Pair<String, Long>>()
    val aheadCancelled = mutableListOf<String>()
    var aheadGate: CompletableDeferred<Unit>? = null
    var maxReadingAhead = 0
    private var readingAhead = 0

    override suspend fun readAhead(sessionId: String, updatedAt: Long): Result<Unit> {
        ahead += sessionId to updatedAt
        maxReadingAhead = maxOf(maxReadingAhead, ++readingAhead)
        try {
            delay(50)
            aheadGate?.await()
        } catch (e: CancellationException) {
            aheadCancelled += sessionId
            throw e
        } finally {
            readingAhead--
        }
        return Result.success(Unit)
    }
    var commands: List<RunningCommand> = emptyList()
    var failing: Set<String> = emptySet()

    /** Directories the server no longer has: their shell list answers "not found". */
    var missing: Set<String> = emptySet()
    var shellReads = 0
    val shellDirectories = mutableListOf<String>()
    var messageReads = 0

    /** When set, shell lists wait for it. */
    var shellGate: CompletableDeferred<Unit>? = null
    override suspend fun runningShells(directory: String): Result<List<RunningCommand>> {
        shellReads++
        shellDirectories += directory
        shellGate?.await()
        if (directory in failing) return Result.failure(OpenCodeError.Unreachable("offline"))
        if (directory in missing) return Result.failure(OpenCodeError.NotFound(directory))
        return Result.success(commands.filter { it.directory == directory })
    }
    override suspend fun messages(sessionId: String, updatedAt: Long?, running: Boolean?): Result<List<Message>> {
        messageReads++
        return Result.success(emptyList())
    }
    override suspend fun prompt(sessionId: String, text: String, delivery: PromptDelivery, attachments: List<PromptAttachment>) =
        Result.success(Unit)
    override suspend fun interrupt(sessionId: String) = Result.success(Unit)
    override suspend fun switchAgent(sessionId: String, agent: String) = Result.success(Unit)
    override suspend fun switchModel(sessionId: String, model: ModelRef) = Result.success(Unit)
    var pendingPermissions: Map<String, List<PermissionRequest>> = emptyMap()
    var pendingForms: Map<String, List<Form>> = emptyMap()
    var requestsFail = false
    val permissionReads = mutableListOf<String>()

    /** When set, a list of requests waits for it after it was read. */
    var permissionsGate: CompletableDeferred<Unit>? = null
    override suspend fun permissions(sessionId: String): Result<List<PermissionRequest>> {
        permissionReads += sessionId
        val asked = pendingPermissions[sessionId].orEmpty()
        permissionsGate?.let { gate ->
            gate.await()
            return Result.success(asked)
        }
        return if (requestsFail) Result.failure(OpenCodeError.Unreachable("offline")) else Result.success(pendingPermissions[sessionId].orEmpty())
    }
    override suspend fun forms(sessionId: String): Result<List<Form>> = Result.success(pendingForms[sessionId].orEmpty())
    val replies = mutableListOf<String>()
    override suspend fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision, message: String?): Result<Unit> {
        replies += requestId
        return Result.success(Unit)
    }
}

private class FakeEventRepository : EventRepository {
    val state = MutableStateFlow(ConnectionState.Connected)
    override val connection: StateFlow<ConnectionState> = state
    override val links = MutableStateFlow<Map<String, ServerLink>>(emptyMap())
    val flow = MutableSharedFlow<ServerEvent>()
    override val events = flow
}

internal class FakeCatalog(
    private val agents: List<Agent> = listOf(
        Agent("build", "build", null, AgentMode.Primary, hidden = false, color = null),
        Agent("explore", "explore", null, AgentMode.Subagent, hidden = false, color = null),
        Agent("title", "title", null, AgentMode.Primary, hidden = true, color = null),
    ),
    private val models: List<ModelInfo> = emptyList(),
    private val configured: Result<ModelRef?> = Result.success(null),
    private val ownDirectory: String? = null,
) : CatalogRepository {
    var serverDirectoryRequests = 0
    override suspend fun serverDirectory(): Result<String?> {
        serverDirectoryRequests++
        return Result.success(ownDirectory)
    }
    val folderRequests = mutableListOf<String?>()
    val folderCancellations = mutableListOf<String?>()
    var folderLoad: suspend (String?) -> Result<FolderListing> = { Result.success(serverFolder) }
    override suspend fun listFolders(path: String?): Result<FolderListing> {
        folderRequests += path
        return try {
            folderLoad(path)
        } catch (e: CancellationException) {
            folderCancellations += path
            throw e
        }
    }
    override suspend fun configuredModel(directory: String?): Result<ModelRef?> = configured
    override suspend fun agents(directory: String?): Result<List<Agent>> = Result.success(agents)
    var modelsGate: CompletableDeferred<Unit>? = null
    var modelsFailure: OpenCodeError? = null
    override suspend fun models(directory: String?): Result<List<ModelInfo>> {
        modelsGate?.await()
        return modelsFailure?.let { Result.failure(it) } ?: Result.success(models)
    }
    var saved: List<ModelInfo> = emptyList()
    override suspend fun savedModels(directory: String?): List<ModelInfo> = saved
}

private val serverFolder = FolderListing("/home/dev", "/home", listOf("projects"))

private val shared = SharedContent(
    text = "Crash on start\nhttps://github.com/o/r/issues/1",
    attachments = listOf(PromptAttachment("data:image/png;base64,AAAA", "shot.png", "image/png")),
)

private class FakeShares : ShareRepository {
    override val pending = MutableStateFlow<PendingShare?>(null)
    private var ids = 0L
    override suspend fun offer(content: SharedContent) {
        pending.value = PendingShare(++ids, content)
    }
    override suspend fun assign(sessionId: String, serverId: String?) {
        pending.value = pending.value?.copy(sessionId = sessionId, serverId = serverId)
    }
    override suspend fun take(sessionId: String): SharedContent? =
        pending.value?.takeIf { it.sessionId == sessionId }?.content?.also { pending.value = null }
    override suspend fun discard() {
        pending.value = null
    }
}

private class FakeSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings(sessionListView = SessionListView.All))
    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        settings.value = transform(settings.value)
    }
}

private class FakeRecents : RecentModelRepository {
    val models = mutableListOf<ModelRef>()
    val starred = mutableListOf<ModelRef>()
    override fun recent(): List<ModelRef> = models.toList()
    override fun used(model: ModelRef) {
        models.removeAll { it.key == model.key }
        models.add(0, model)
    }
    override fun favorites(): List<ModelRef> = starred.toList()
    override fun setFavorite(model: ModelRef, favorite: Boolean) {
        starred.removeAll { it.key == model.key }
        if (favorite) starred += model.copy(variant = null)
    }
}

private class FakeFolderPreferences : FolderPreferences {
    private val hidden = mutableMapOf<String, Set<String>>()
    private val recent = mutableMapOf<String, List<String>>()
    override fun hiddenDirectories(serverId: String): Set<String> = hidden[serverId].orEmpty()
    override fun setDirectoryHidden(serverId: String, directory: String, hidden: Boolean) {
        val current = hiddenDirectories(serverId)
        this.hidden[serverId] = if (hidden) current + directory else current - directory
    }
    override fun recentFolders(serverId: String): List<String> = recent[serverId].orEmpty()
    override fun folderPicked(serverId: String, path: String) {
        recent[serverId] = (listOf(path) + recentFolders(serverId)).distinct().take(RECENT_FOLDERS)
    }
}

/** A server where nothing was done yet: no session, no project. */
private fun noProjects() = FakeSessionRepository(emptyList()).apply { serverProjects = emptyList() }

private val thisPhone =
    ServerProfile(ThisDevice.SERVER_ID, "This device", ThisDevice.baseUrl(41873), secret = "x", credential = CredentialKind.Password, addedAt = 2)

internal class FakeServers : ServerRepository {
    private val profile = ServerProfile("s1", "Desk", "http://x", secret = "x", credential = CredentialKind.Password, addedAt = 0)
    private val other = ServerProfile("s2", "Laptop", "http://y", secret = "y", credential = CredentialKind.Password, addedAt = 1)
    override val servers = MutableStateFlow(listOf(profile, other))
    override val activeServer = MutableStateFlow<ServerProfile?>(profile)
    override suspend fun probe(baseUrl: String, password: String?): Result<ServerInfo> = Result.success(ServerInfo("1", emptyList()))
    override suspend fun pair(baseUrl: String, code: String, name: String?) = Result.success(profile)
    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?) = Result.success(profile)
    override suspend fun activate(serverId: String) {
        servers.value.firstOrNull { it.id == serverId }?.let { activeServer.value = it }
    }
    override suspend fun rename(serverId: String, name: String) = Unit
    override suspend fun remove(serverId: String) {
        servers.value = servers.value.filterNot { it.id == serverId }
        if (activeServer.value?.id == serverId) activeServer.value = servers.value.firstOrNull()
    }
}

/** Drafts kept per server, like the app's store; [active] names the server the calls are about. */
private class ServerDrafts(private val active: () -> String?) : DraftRepository {
    private val byServer = mutableMapOf<String, MutableMap<String, String>>()
    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    override val changes: Flow<Unit> = _changes
    private fun current() = byServer.getOrPut(active() ?: "") { mutableMapOf() }
    override fun load(sessionId: String): String = current()[sessionId].orEmpty()
    override fun save(sessionId: String, text: String) {
        if (text.isBlank()) current() -= sessionId else current()[sessionId] = text
        _changes.tryEmit(Unit)
    }
    override fun drafts(): Map<String, String> = current().toMap()
}

/** The shared session state as a test sets it: one flow per server, nothing read. */
private class FakeLive : SessionStateRepository {
    private val states = mutableMapOf<String, MutableStateFlow<ServerSessionState>>()
    fun state(serverId: String) = states.getOrPut(serverId) { MutableStateFlow(ServerSessionState(serverId)) }
    override fun observe(serverId: String): StateFlow<ServerSessionState> = state(serverId)

    class Held(val serverId: String, val directories: Set<String>)

    /** The folders being held right now, how many claims were ever taken, and the most held at once. */
    val held = mutableListOf<Held>()
    var taken = 0
    var mostHeld = 0

    override fun claimShellReads(serverId: String, directories: Collection<String>): ReadClaim {
        val claim = Held(serverId, directories.toSet())
        held += claim
        taken++
        mostHeld = maxOf(mostHeld, held.size)
        return ReadClaim { held -= claim }
    }
}
