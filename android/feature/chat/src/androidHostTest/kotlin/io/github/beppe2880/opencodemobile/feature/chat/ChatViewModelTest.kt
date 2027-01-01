package io.github.beppe2880.opencodemobile.feature.chat

import androidx.lifecycle.ViewModelStore
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.DraftRepository
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.FileMatches
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.FormAnswer
import io.github.beppe2880.opencodemobile.core.domain.FormCondition
import io.github.beppe2880.opencodemobile.core.domain.FormField
import io.github.beppe2880.opencodemobile.core.domain.FormOption
import io.github.beppe2880.opencodemobile.core.domain.HistoryPage
import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.InMemoryPinnedSessions
import io.github.beppe2880.opencodemobile.core.domain.InMemoryUnreadSessions
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.McpServer
import io.github.beppe2880.opencodemobile.core.domain.McpStatus
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.PendingShare
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.PromptPage
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.domain.PromptSummary
import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.ReplySource
import io.github.beppe2880.opencodemobile.core.domain.RunningAgent
import io.github.beppe2880.opencodemobile.core.domain.RunningCommand
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.RunningWorkLoader
import io.github.beppe2880.opencodemobile.core.domain.SelectionApply
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionExportStage
import io.github.beppe2880.opencodemobile.core.domain.SessionOutcome
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.ShareRepository
import io.github.beppe2880.opencodemobile.core.domain.SharedContent
import io.github.beppe2880.opencodemobile.core.domain.ShellOutput
import io.github.beppe2880.opencodemobile.core.domain.Skill
import io.github.beppe2880.opencodemobile.core.domain.SourcesOfferTime
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.ToolFile
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.TranscriptReducer
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.shellOwners
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineKind
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_camera_denied
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachment_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachment_page_only
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachment_unsupported
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attachments_limit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_paste_no_image
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_agents_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_stop_commands_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.mentions_sent_as_text
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChatViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val model = ModelRef("haiku", "anthropic")
    private val chat = FakeChat(listOf(Message.User("u1", 0, "hello")))
    private val events = FakeEvents()
    private val settings = FakeSettings()
    private val drafts = FakeDrafts()
    private val shares = FakeShares()
    private val scroll = ScrollMemory()
    private val recentChats = RecentChats()
    private val live = FakeLiveSessions()
    private val mcps = FakeMcps()
    private val recents = FakeRecents()
    private val vcs = FakeVcs()
    private val btwMemory = BtwMemory(CoroutineScope(main.testDispatcher))
    private val reviews = DiffReviewMemory()

    @After
    fun closeBtwRequests() {
        btwMemory.close()
    }

    @Test
    fun `side question survives destroying and recreating the chat viewmodel`() = runTest(main.testDispatcher) {
        chat.generateGate = CompletableDeferred()
        val original = vm()
        advanceUntilIdle()
        val owner = ViewModelStore().apply { put("chat", original) }
        original.onEvent(ChatEvent.DraftChanged("/btw What next?"))
        original.onEvent(ChatEvent.Send)
        runCurrent()
        assertTrue(original.state.value.btw!!.loading)
        owner.clear() // Navigation can dispose the entire chat, not just hide its UI.
        runCurrent()

        val reopened = vm()
        runCurrent()
        assertTrue(reopened.state.value.btw!!.loading)
        assertFalse(reopened.state.value.btwOpen)
        reopened.onEvent(ChatEvent.DraftChanged("/btw Duplicate?"))
        reopened.onEvent(ChatEvent.Send)
        assertEquals(1, chat.generations.size)
        chat.generateGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals("A short answer", reopened.state.value.btw!!.answer)
        assertFalse(reopened.state.value.btwOpen)

        ViewModelStore().apply { put("chat", reopened); clear() }
        val returnedAfterCompletion = vm()
        advanceUntilIdle()
        assertEquals("A short answer", returnedAfterCompletion.state.value.btw!!.answer)
        assertFalse(returnedAfterCompletion.state.value.btwOpen)
        assertEquals(1, chat.generations.size)
        assertTrue(chat.prompts.isEmpty())
    }

    @Test
    fun `closing a side question that was never asked leaves no chip`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/btw"))
        vm.onEvent(ChatEvent.Send)
        assertTrue(vm.state.value.btwOpen)
        assertNotNull(vm.state.value.btw)

        vm.onEvent(ChatEvent.BtwOpen(false))

        assertNull(vm.state.value.btw)
        assertFalse(vm.state.value.btwOpen)
        assertNull(vm().state.value.btw)
    }

    @Test
    fun `closing a typed side question keeps it for later`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/btw"))
        vm.onEvent(ChatEvent.Send)
        vm.onEvent(ChatEvent.BtwQuestion("Why?"))

        vm.onEvent(ChatEvent.BtwOpen(false))

        assertEquals("Why?", vm.state.value.btw!!.question)
        assertFalse(vm.state.value.btwOpen)
    }

    @Test
    fun `an answered side question can be discarded, a pending one cannot`() = runTest(main.testDispatcher) {
        chat.generateGate = CompletableDeferred()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/btw Why?"))
        vm.onEvent(ChatEvent.Send)
        runCurrent()

        vm.onEvent(ChatEvent.DismissBtw)
        assertTrue(vm.state.value.btw!!.loading)

        chat.generateGate!!.complete(Unit)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DismissBtw)

        assertNull(vm.state.value.btw)
        assertNull(vm().state.value.btw)
    }

    @Test
    fun `side question failure while away is visible and retryable on return`() = runTest(main.testDispatcher) {
        chat.generateGate = CompletableDeferred()
        chat.generateResult = Result.failure(OpenCodeError.Unreachable("offline"))
        val original = vm()
        advanceUntilIdle()
        original.onEvent(ChatEvent.DraftChanged("/btw Why?"))
        original.onEvent(ChatEvent.Send)
        runCurrent()
        ViewModelStore().apply { put("chat", original); clear() }
        chat.generateGate!!.complete(Unit)
        advanceUntilIdle()

        val returned = vm()
        advanceUntilIdle()
        assertEquals("Why?", returned.state.value.btw!!.question)
        assertNotNull(returned.state.value.btw!!.error)
        assertFalse(returned.state.value.btw!!.loading)
        chat.generateResult = Result.success("Retried")
        returned.onEvent(ChatEvent.AskBtw)
        advanceUntilIdle()
        assertEquals("Retried", returned.state.value.btw!!.answer)
    }

    @Test
    fun `stalled side question times out and becomes retryable instead of staying busy`() = runTest(main.testDispatcher) {
        chat.generateGate = CompletableDeferred()
        val original = vm()
        advanceUntilIdle()
        original.onEvent(ChatEvent.DraftChanged("/btw Why?"))
        original.onEvent(ChatEvent.Send)
        runCurrent()
        advanceTimeBy(300_001)
        runCurrent()
        assertFalse(original.state.value.btw!!.loading)
        assertNotNull(original.state.value.btw!!.error)
        chat.generateGate!!.complete(Unit)
        original.onEvent(ChatEvent.AskBtw)
        advanceUntilIdle()
        assertEquals("A short answer", original.state.value.btw!!.answer)
    }

    @Test
    fun `side question during execution does not prompt steer or mutate the transcript`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply { activeIds = setOf("s1") }
        val vm = vm(sessions)
        advanceUntilIdle()
        val before = vm.state.value.items
        chat.generateGate = CompletableDeferred()
        vm.onEvent(ChatEvent.DraftChanged("What are we doing?"))
        vm.onEvent(ChatEvent.BtwMode(true))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        assertTrue(vm.state.value.running)
        assertTrue(vm.state.value.btw!!.loading)
        assertFalse(vm.state.value.btwMode)
        assertEquals("", vm.state.value.draft)
        assertEquals(before, vm.state.value.items)
        assertTrue(chat.generations.single().endsWith("\n\nWhat are we doing?"))
        assertTrue(chat.generations.single().contains("Do not call any tools"))
        assertEquals(ChatEffect.BtwSent, vm.effect.first()) // Do not scroll the main transcript.
        assertTrue(chat.prompts.isEmpty())
        assertTrue(chat.commands.isEmpty())
        assertTrue(chat.calls.isEmpty())

        vm.onEvent(ChatEvent.DraftChanged("/btw another question"))
        vm.onEvent(ChatEvent.Send)
        assertEquals(1, chat.generations.size)
        vm.onEvent(ChatEvent.DraftChanged("next task"))
        assertTrue(vm.state.value.canSend) // Main conversation stays usable.
        chat.generateGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals("next task", vm.state.value.draft)
        assertEquals("A short answer", vm.state.value.btw!!.answer)
        assertEquals(before, vm.state.value.items)
        assertTrue(vm.state.value.running)
        vm.onEvent(ChatEvent.BtwOpen(true))
        vm.onEvent(ChatEvent.BtwOpen(false))
        assertEquals("A short answer", vm.state.value.btw!!.answer)
        assertEquals("A short answer", vm().state.value.btw!!.answer)
    }

    @Test
    fun `btw command works when idle and a bare command opens a question field`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/bt"))
        vm.onEvent(ChatEvent.PickSuggestion(vm.state.value.suggestions.single()))
        assertTrue(vm.state.value.btwOpen)
        assertTrue(chat.generations.isEmpty())
        vm.onEvent(ChatEvent.BtwQuestion("Explain the context"))
        vm.onEvent(ChatEvent.AskBtw)
        advanceUntilIdle()
        assertTrue(chat.generations.single().endsWith("\n\nExplain the context"))
        assertFalse(vm.state.value.running)
        vm.onEvent(ChatEvent.DraftChanged("/btw What next?"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertTrue(chat.generations.last().endsWith("\n\nWhat next?"))
        assertEquals(2, chat.generations.size)
        assertTrue(chat.prompts.isEmpty())
    }

    @Test
    fun `side question failure preserves the question for retry without replacing new composer text`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        chat.generateResult = Result.failure(OpenCodeError.Unreachable("offline"))
        vm.onEvent(ChatEvent.DraftChanged("/btw Why?"))
        vm.onEvent(ChatEvent.Send)
        vm.onEvent(ChatEvent.DraftChanged("new draft"))
        advanceUntilIdle()
        assertEquals("Why?", vm.state.value.btw!!.question)
        assertNotNull(vm.state.value.btw!!.error)
        assertFalse(vm.state.value.btw!!.loading)
        assertEquals("new draft", vm.state.value.draft)
        chat.generateResult = Result.success("Retried")
        vm.onEvent(ChatEvent.AskBtw)
        advanceUntilIdle()
        assertEquals("Retried", vm.state.value.btw!!.answer)
        assertNull(vm.state.value.btw!!.error)
        assertEquals("new draft", vm.state.value.draft)
    }

    @Test
    fun `btw refuses uploads and mentions without silently dropping attachments`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val attachment = PromptAttachment("data:text/plain;base64,WA==", "note.txt", "text/plain")
        vm.onEvent(ChatEvent.AddAttachments(listOf(attachment)))
        vm.onEvent(ChatEvent.DraftChanged("/btw Read this"))
        assertFalse(vm.state.value.canSend)
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf(attachment), vm.state.value.attachments)
        assertEquals("/btw Read this", vm.state.value.draft)
        assertTrue(chat.generations.isEmpty())
        assertTrue(chat.prompts.isEmpty())
    }

    @Test
    fun `side answers are isolated by server and session and bounded in memory`() {
        val answer = BtwState(question = "Why?", answer = "Because")
        btwMemory.put("server", "s1", answer)
        assertNull(btwMemory.get("other", "s1"))
        assertNull(btwMemory.get("server", "s2"))
        btwMemory.put("server", "s1", answer.copy(loading = true))
        assertEquals(answer, btwMemory.get("server", "s1"))
        repeat(20) { btwMemory.put("server", "session-$it", answer) }
        assertNull(btwMemory.get("server", "s1"))
    }

    @Test
    fun `running commands are attributed by shell id never by shared directory`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val root = sessions.get("s1").getOrThrow()
        chat.transcript = listOf(
            Message.Assistant(
                "a1", 1, "build", model,
                listOf(
                    Part.Tool("call", "shell", ToolStatus.Completed, "{}", metadata = mapOf("shellID" to "owned")),
                ),
            ),
        )
        chat.runningCommands = listOf(
            RunningCommand("owned", "build", "/repo", 1),
            RunningCommand("other", "test", "/repo", 1, sessionId = "s2"),
            RunningCommand("unknown", "watch", "/repo", 1),
        )
        val loader = RunningWorkLoader(sessions, chat)
        val result = loader.load(listOf(root), shellOwners = shellOwners("s1", chat.transcript)).getOrThrow()
        assertEquals(listOf("owned"), result.sessions["s1"]!!.commands.map { it.id })
        assertEquals(listOf("unknown"), result.unassigned.map { it.id })
        // Ownership comes from the transcript in memory: the loader reads none.
        assertEquals(0, chat.messageReads)
        chat.runningFailure = OpenCodeError.Unreachable("offline")
        assertTrue(loader.load(listOf(root)).getOrThrow().errors["s1"] is OpenCodeError.Unreachable)
    }

    @Test
    fun `missing project does not hide running commands of another project`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val root = sessions.get("s1").getOrThrow()
        val missing = root.copy(id = "s2", directory = "/deleted")
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        chat.failedDirectory = "/deleted"
        val result = RunningWorkLoader(sessions, chat).load(listOf(missing, root)).getOrThrow()
        assertEquals(listOf("shell"), result.sessions["s1"]!!.commands.map { it.id })
        assertEquals(setOf("s2"), result.errors.keys)
    }

    @Test
    fun `a scan of some directories keeps the commands and failures last read in the others`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val root = sessions.get("s1").getOrThrow()
        val other = root.copy(id = "s2", directory = "/other")
        val gone = root.copy(id = "s3", directory = "/deleted")
        val roots = listOf(root, other, gone)
        chat.runningCommands = listOf(RunningCommand("a", "build", "/repo", 1, "s1"), RunningCommand("b", "test", "/other", 1, "s2"))
        chat.failedDirectory = "/deleted"
        val loader = RunningWorkLoader(sessions, chat)
        val first = loader.load(roots).getOrThrow()
        assertEquals(3, chat.runningReads)
        assertEquals(setOf("/deleted"), first.failedDirectories.keys)

        // Only /other is asked again: its command ended, the rest is as last read.
        chat.runningCommands = listOf(RunningCommand("a", "build", "/repo", 1, "s1"))
        val second = loader.load(roots, active = emptySet(), directories = setOf("/other")).getOrThrow()
        assertEquals(4, chat.runningReads)
        assertEquals(listOf("a"), second.sessions["s1"]!!.commands.map { it.id })
        assertTrue(second.sessions["s2"]!!.isEmpty)
        // Not asked, still unread: the caller keeps what it showed for it.
        assertEquals(setOf("s3"), second.errors.keys)
        assertTrue(second.failedDirectories.isEmpty())

        // Nothing asked at all still tells who runs, from the sessions the caller just read.
        val third = loader.load(roots, active = emptySet(), directories = emptySet()).getOrThrow()
        assertEquals(4, chat.runningReads)
        assertEquals(listOf("a"), third.sessions["s1"]!!.commands.map { it.id })

        // The directory is back: asked for, it answers and its failure is forgotten.
        chat.failedDirectory = null
        val fourth = loader.load(roots, directories = setOf("/deleted")).getOrThrow()
        assertTrue(fourth.errors.isEmpty())
    }

    @Test
    fun `running child survives idle parent and disappears on execution ended`() = onScreenTest {
        val child = FakeSessions(model).get("s1").getOrThrow().copy(id = "child", parentId = "s1", agent = "scout")
        val sessions = FakeSessions(model, others = listOf(child)).apply { activeIds = setOf("child") }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertFalse(vm.state.value.running)
        assertEquals(listOf("child"), vm.state.value.work.agents.map { it.session.id })
        sessions.activeIds = emptySet()
        events.flow.emit(ServerEvent.ExecutionEnded("child", SessionOutcome.Succeeded))
        advanceTimeBy(1_100)
        runCurrent()
        assertTrue(vm.state.value.work.isEmpty)
        vm.onEvent(ChatEvent.Visible(false))
    }

    /** What the repositories leave in the shared state once this chat read its session and what runs under it. */
    private fun chatRead(session: Session, commands: List<RunningCommand> = emptyList(), running: Set<String> = emptySet()) {
        live.state("server").value = ServerSessionState(
            serverId = "server",
            sessions = mapOf(session.id to session),
            running = Tracked.Known(running),
            permissions = mapOf(session.id to Tracked.Known(emptyList())),
            forms = mapOf(session.id to Tracked.Known(emptyList())),
            shells = mapOf(session.directory to Tracked.Known(commands)),
            work = if (commands.isEmpty()) emptyMap() else mapOf(session.id to RunningWork(commands = commands)),
            runningAt = 42,
            shellsAt = mapOf(session.directory to 42L),
        )
    }

    private fun form(id: String) = Form(id, "s1", "Which storage?", listOf(FormField.Text("choice")))

    private fun liveState(change: (ServerSessionState) -> ServerSessionState) {
        live.state("server").value = change(live.state("server").value)
    }

    @Test
    fun `a command that ends or is removed in this folder refreshes what runs once and without waiting for the poll`() = onScreenTest {
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(1, chat.runningReads)
        assertEquals(1, vm.state.value.work.commands.size)

        // Stopped from another client: shell.exited, then shell.deleted, as the server sends them.
        chat.runningCommands = emptyList()
        events.flow.emit(ServerEvent.ShellsChanged("/repo", endedId = "shell"))
        events.flow.emit(ServerEvent.ShellsChanged("/repo", endedId = "shell"))
        advanceTimeBy(1_100)
        runCurrent()

        // One read for the burst, long before the 15 s poll.
        assertEquals(2, chat.runningReads)
        assertTrue(vm.state.value.work.isEmpty)

        // A command of a project this session is not in says nothing about it.
        events.flow.emit(ServerEvent.ShellsChanged("/elsewhere", endedId = "other"))
        advanceTimeBy(1_100)
        runCurrent()
        assertEquals(2, chat.runningReads)
        // One in a folder of its project may be its own.
        events.flow.emit(ServerEvent.ShellsChanged("/repo/packages/app", endedId = "nested"))
        advanceTimeBy(1_100)
        runCurrent()
        assertEquals(3, chat.runningReads)
        vm.onEvent(ChatEvent.Visible(false))

        // Off screen nothing is read for it.
        events.flow.emit(ServerEvent.ShellsChanged("/repo", endedId = "late"))
        advanceTimeBy(1_100)
        runCurrent()
        assertEquals(3, chat.runningReads)
    }

    @Test
    fun `a command that ended anywhere leaves the chips at once and an idle subagent with it`() = onScreenTest {
        val child = FakeSessions(model).sessionInfo.copy(id = "child", parentId = "s1", agent = "scout", title = "Scout the build")
        val sessions = FakeSessions(model, others = listOf(child))
        // The subagent ended its turn; its command still runs.
        val command = RunningCommand("shell", "build", "/repo", 1, "child")
        chat.runningCommands = listOf(command)
        val vm = vm(sessions, serverId = "server")
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(listOf("child" to true), vm.state.value.work.agents.map { it.session.id to it.waiting })
        assertEquals(2, vm.state.value.displayCounts.chips(true).size)
        val owned = command.copy(subagentId = "child")
        liveState {
            ServerSessionState(
                serverId = "server",
                sessions = mapOf("s1" to sessions.sessionInfo, "child" to child),
                running = Tracked.Known(emptySet()),
                shells = mapOf("/repo" to Tracked.Known(listOf(command))),
                work = mapOf("s1" to RunningWork(listOf(RunningAgent(child.copy(title = ""), null, waiting = true)), listOf(owned))),
            )
        }
        runCurrent()
        // The shared state knows less of the subagent than this chat read: its title stays.
        assertEquals("Scout the build", vm.state.value.work.agents.single().session.title)
        val reads = chat.runningReads

        // shell.exited reached the shared state: both chips empty before any read or poll.
        liveState { it.copy(shells = mapOf("/repo" to Tracked.Known(emptyList())), work = emptyMap()) }
        runCurrent()

        assertTrue(vm.state.value.work.isEmpty)
        assertTrue(vm.state.value.displayCounts.chips(true).isEmpty())
        assertEquals(reads, chat.runningReads)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `switching the model of a subagent updates the open list without asking the server`() = onScreenTest {
        val child = FakeSessions(model).sessionInfo.copy(id = "child", parentId = "s1", agent = "general", title = "Opus · Scout", model = model)
        val sessions = FakeSessions(model, others = listOf(child)).apply { activeIds = setOf("child") }
        val vm = vm(sessions, serverId = "server")
        advanceUntilIdle()
        fun shared(session: Session) = ServerSessionState(
            serverId = "server",
            sessions = mapOf("s1" to sessions.sessionInfo, "child" to session),
            running = Tracked.Known(setOf("child")),
            shells = mapOf("/repo" to Tracked.Known(emptyList())),
            work = mapOf("s1" to RunningWork(listOf(RunningAgent(session, null)))),
        )
        liveState { shared(child) }
        vm.onEvent(ChatEvent.Visible(true))
        vm.onEvent(ChatEvent.ShowRunningList(RunningGroup.Agents))
        runCurrent()
        fun row() = vm.state.value.let { it.work.entries(RunningGroup.Agents).single().detail(it.models, waiting = null) }
        assertEquals("general · Haiku", row())
        val reads = sessions.gets.size to chat.messageReads

        liveState { shared(child.copy(model = ModelRef("sonnet", "anthropic"))) }
        runCurrent()

        assertEquals("general · Sonnet", row())
        assertEquals(RunningPanel(RunningGroup.Agents), vm.state.value.runningPanel)
        assertEquals(reads, sessions.gets.size to chat.messageReads)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `what runs as last known is counted but not offered to open or stop until it is read, and dimmed only if that takes long`() = onScreenTest {
        val command = RunningCommand("shell", "watch", "/repo", 1, "s1")
        chatRead(FakeSessions(model).sessionInfo, listOf(command))
        // The app came back: nothing of it is confirmed.
        liveState { it.copy(running = Tracked.Known(emptySet(), stale = true), shells = mapOf("/repo" to Tracked.Known(listOf(command), stale = true))) }
        val vm = vm(serverId = "server")
        runCurrent()

        assertEquals(listOf(RunningChip(RunningGroup.Commands, 1)), vm.state.value.displayCounts.chips(true))
        assertTrue(vm.state.value.work.isEmpty)
        assertNull(vm.state.value.runningEntry(RunningGroup.Commands, "shell"))
        // No flash: the reconciliation of the return is usually over long before this.
        advanceTimeBy(1_900)
        assertFalse(vm.state.value.workProvisional)
        advanceTimeBy(200)
        assertTrue(vm.state.value.workProvisional)

        // Back on screen: the wait starts over, and a read that confirms it in time never dims it.
        vm.onEvent(ChatEvent.Visible(true))
        assertFalse(vm.state.value.workProvisional)
        advanceTimeBy(1_000)
        liveState { it.copy(running = Tracked.Known(emptySet()), shells = mapOf("/repo" to Tracked.Known(listOf(command)))) }
        advanceTimeBy(5_000)
        assertFalse(vm.state.value.workProvisional)
        assertNotNull(vm.state.value.runningEntry(RunningGroup.Commands, "shell"))
        vm.onEvent(ChatEvent.Visible(false))
        leave(vm)
    }

    @Test
    fun `a slow read of what runs does not bring back a command that ended while it was read`() = onScreenTest {
        val command = RunningCommand("shell", "build", "/repo", 1, "s1")
        chat.runningCommands = listOf(command)
        val sessions = FakeSessions(model)
        val vm = vm(sessions, serverId = "server")
        advanceUntilIdle()
        chatRead(sessions.sessionInfo, listOf(command))
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(1, vm.state.value.work.commands.size)

        // The next read lists the command, then takes its time (the subagents' transcripts, a slow server).
        chat.runningGate = CompletableDeferred()
        vm.onEvent(ChatEvent.RefreshRunning)
        runCurrent()
        // Meanwhile the command ends: the shared state knows from its event.
        chat.runningCommands = emptyList()
        liveState { it.copy(shells = mapOf("/repo" to Tracked.Known(emptyList())), work = emptyMap()) }
        runCurrent()
        assertTrue(vm.state.value.work.isEmpty)

        chat.runningGate!!.complete(Unit)
        chat.runningGate = null
        runCurrent()

        // The answer that still listed it arrives last, and changes nothing.
        assertTrue(vm.state.value.work.isEmpty)
        assertTrue(vm.state.value.displayCounts.chips(true).isEmpty())
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `the answers of a slow load do not undo what happened while the transcript was read`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        chat.forms = listOf(form("f1"))
        chat.gate = CompletableDeferred()
        val vm = vm(sessions, serverId = "server")
        runCurrent()
        // The session, its requests and what runs were read; the transcript is still on its way.
        chatRead(sessions.sessionInfo)
        liveState {
            it.copy(permissions = mapOf("s1" to Tracked.Known(vm.state.value.permissions + listOf())), forms = mapOf("s1" to Tracked.Known(chat.forms)))
        }
        runCurrent()

        // Meanwhile: the permission is allowed from the notification, the form answered on the desktop,
        // the session renamed in the list and a new turn started.
        liveState {
            it.copy(
                sessions = mapOf("s1" to sessions.sessionInfo.copy(title = "Renamed meanwhile", agent = "build", idleAt = 90)),
                running = Tracked.Known(setOf("s1")),
                permissions = mapOf("s1" to Tracked.Known(emptyList())),
                forms = mapOf("s1" to Tracked.Known(emptyList())),
            )
        }
        runCurrent()
        chat.gate!!.complete(Unit)
        advanceUntilIdle()

        // The load ends with what is known now, not with what its requests answered back then.
        assertTrue(vm.state.value.synced)
        assertEquals("Renamed meanwhile", vm.state.value.title)
        assertEquals("build", vm.state.value.agent)
        assertTrue(vm.state.value.running)
        assertTrue(vm.state.value.permissions.isEmpty())
        assertTrue(vm.state.value.forms.isEmpty())
    }

    @Test
    fun `forms and permissions told completely by their events are not read again while the lists are confirmed`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions, serverId = "server")
        advanceUntilIdle()
        // As the repositories leave the shared state after the chat loaded: both lists read and confirmed.
        chatRead(sessions.sessionInfo)
        liveState { it.copy(permissions = mapOf("s1" to Tracked.Known(vm.state.value.permissions))) }
        runCurrent()
        val formReads = chat.formReads
        val permissionReads = chat.permissionReads

        /** What the stream does before any screen sees the event: the shared state already has it. */
        suspend fun told(event: ServerEvent.FormsChanged, forms: List<Form>) {
            chat.forms = forms
            liveState { it.copy(forms = mapOf("s1" to Tracked.Known(forms))) }
            events.flow.emit(event)
            runCurrent()
        }
        // Three forms are created, two dismissed on the desktop, one here.
        told(ServerEvent.FormsChanged("s1", created = form("f1")), listOf(form("f1")))
        told(ServerEvent.FormsChanged("s1", created = form("f2")), listOf(form("f1"), form("f2")))
        told(ServerEvent.FormsChanged("s1", created = form("f3")), listOf(form("f1"), form("f2"), form("f3")))
        assertEquals(listOf("f1", "f2", "f3"), vm.state.value.forms.map { it.id })
        told(ServerEvent.FormsChanged("s1", removedId = "f1"), listOf(form("f2"), form("f3")))
        told(ServerEvent.FormsChanged("s1", removedId = "f2"), listOf(form("f3")))
        assertEquals(listOf("f3"), vm.state.value.forms.map { it.id })
        vm.onEvent(ChatEvent.DismissForm)
        told(ServerEvent.FormsChanged("s1", removedId = "f3"), emptyList())
        assertTrue(vm.state.value.forms.isEmpty())
        // The same for a permission asked and answered.
        val asked = PermissionRequest("p2", "s1", "edit", listOf("a.kt"), null, canSave = false)
        liveState { it.copy(permissions = mapOf("s1" to Tracked.Known(vm.state.value.permissions + asked))) }
        events.flow.emit(ServerEvent.PermissionChanged("s1", asked = asked))
        runCurrent()
        assertTrue(vm.state.value.permissions.any { it.id == "p2" })

        // Seven events, one cancel sent, and not one list read.
        assertEquals(formReads, chat.formReads)
        assertEquals(permissionReads, chat.permissionReads)
        assertEquals(1, chat.formCancels)

        // An event that does not say what changed is read, as before.
        events.flow.emit(ServerEvent.FormsChanged("s1"))
        runCurrent()
        assertEquals(formReads + 1, chat.formReads)
        // So is a complete one while the list is in doubt (the app came back, the stream dropped)...
        liveState { it.copy(forms = mapOf("s1" to Tracked.Known(emptyList(), stale = true))) }
        events.flow.emit(ServerEvent.FormsChanged("s1", created = form("f4")))
        runCurrent()
        assertEquals(formReads + 2, chat.formReads)
        // ...or not known at all.
        liveState { it.copy(forms = emptyMap()) }
        events.flow.emit(ServerEvent.FormsChanged("s1", removedId = "f4"))
        runCurrent()
        assertEquals(formReads + 3, chat.formReads)
        // A reconnect reads everything again.
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()
        assertEquals(formReads + 4, chat.formReads)
        assertEquals(permissionReads + 1, chat.permissionReads)
    }

    @Test
    fun `requests only known from events before the chat read them add to what it shows and remove nothing`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        chat.gate = CompletableDeferred()
        // The requests cannot be read yet.
        chat.permissionsGate = CompletableDeferred()
        val vm = vm(sessions, serverId = "server")
        runCurrent()
        val asked = PermissionRequest("p9", "s1", "edit", listOf("a.kt"), null, canSave = false)

        // Told by its event while nothing was read: one request, not the list.
        liveState { ServerSessionState("server", permissions = mapOf("s1" to Tracked.Known(listOf(asked), stale = true))) }
        runCurrent()
        assertEquals(listOf("p9"), vm.state.value.permissions.map { it.id })
        // A list pieced together from events that no longer names it takes nothing away.
        liveState { it.copy(permissions = mapOf("s1" to Tracked.Known(emptyList(), stale = true))) }
        runCurrent()
        assertEquals(listOf("p9"), vm.state.value.permissions.map { it.id })

        // Once read, the list is the list.
        liveState { it.copy(permissions = mapOf("s1" to Tracked.Known(emptyList()))) }
        runCurrent()
        assertTrue(vm.state.value.permissions.isEmpty())
        chat.permissionsGate!!.complete(Unit)
        chat.gate!!.complete(Unit)
        advanceUntilIdle()
    }

    @Test
    fun `requests answered, a rename, an archive and a deletion made elsewhere reach the open chat`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions, serverId = "server")
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }
        assertEquals(listOf("p1"), vm.state.value.permissions.map { it.id })
        chatRead(sessions.sessionInfo)
        liveState { it.copy(permissions = mapOf("s1" to Tracked.Known(vm.state.value.permissions))) }
        runCurrent()
        val gets = sessions.getCalls

        // Allowed from the notification.
        liveState { it.copy(permissions = mapOf("s1" to Tracked.Known(emptyList()))) }
        // Renamed and archived from the session list; the agent the server confirmed for the turn.
        liveState { it.copy(sessions = mapOf("s1" to sessions.sessionInfo.copy(title = "Renamed in the list", archivedAt = 7, agent = "build"))) }
        liveState { it.copy(running = Tracked.Known(setOf("s1"))) }
        runCurrent()

        assertTrue(vm.state.value.permissions.isEmpty())
        assertEquals("Renamed in the list", vm.state.value.title)
        assertTrue(vm.state.value.archived)
        assertEquals("build", vm.state.value.agent)
        assertTrue(vm.state.value.running)
        // Nothing was asked for any of it.
        assertEquals(gets, sessions.getCalls)

        liveState { it.copy(sessions = emptyMap(), deleted = setOf("s1")) }
        runCurrent()
        assertEquals(1, effects.count { it is ChatEffect.NavigateBack })
        collector.cancel()
    }

    @Test
    fun `a rename typed here is not undone by the shared state while it is on its way`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions, serverId = "server")
        advanceUntilIdle()
        chatRead(sessions.sessionInfo)
        runCurrent()

        vm.onEvent(ChatEvent.ConfirmRename("Typed here"))
        // Something else of the session changes meanwhile.
        liveState { it.copy(sessions = mapOf("s1" to sessions.sessionInfo.copy(archivedAt = 7))) }
        runCurrent()

        assertEquals("Typed here", vm.state.value.title)
        assertTrue(vm.state.value.archived)
    }

    @Test
    fun `a turn that ended while the chat was hidden is reported as viewed when the chat shows again`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model, idleAt = 42)
        val vm = vm(sessions)
        vm.setChatVisible(true)
        advanceUntilIdle()
        assertEquals(listOf("s1" to 42L), sessions.viewed)

        // Another chat covers this one; its turn ends there.
        vm.setChatVisible(false)
        sessions.sessionInfo = sessions.sessionInfo.copy(idleAt = 90)
        events.flow.emit(ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded, at = 90))
        advanceUntilIdle()
        assertEquals(listOf("s1" to 42L), sessions.viewed)

        // Back on screen: the watermark of before it was hidden is not the turn the user now sees.
        vm.setChatVisible(true)
        advanceUntilIdle()
        assertEquals(listOf("s1" to 42L, "s1" to 90L), sessions.viewed)
    }

    @Test
    fun `an idle read by any screen is reported as viewed by the visible chat and never an older one`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model, idleAt = 42)
        val vm = vm(sessions, serverId = "server")
        vm.setChatVisible(true)
        advanceUntilIdle()
        chatRead(sessions.sessionInfo.copy(viewedAt = 42))
        runCurrent()

        // The list read the session after its turn ended.
        liveState { it.copy(sessions = mapOf("s1" to sessions.sessionInfo.copy(idleAt = 90, viewedAt = 42))) }
        runCurrent()
        assertEquals(listOf("s1" to 42L, "s1" to 90L), sessions.viewed)

        // A stale copy of the session says nothing newer.
        liveState { it.copy(sessions = mapOf("s1" to sessions.sessionInfo.copy(idleAt = 42, viewedAt = 42, title = "Stale"))) }
        runCurrent()
        assertEquals(2, sessions.viewed.size)
    }

    @Test
    fun `running polling stops off screen and the list does not fetch output`() = onScreenTest {
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(1, chat.runningReads)
        assertTrue(chat.tailReads.isEmpty())
        vm.onEvent(ChatEvent.RunningSheet(true))
        runCurrent()
        assertTrue(chat.tailReads.isEmpty())
        // The list shows no output: it refreshes at the slow pace, not the live output's.
        val opened = chat.runningReads
        advanceTimeBy(6_000)
        runCurrent()
        assertEquals(opened, chat.runningReads)
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(opened + 1, chat.runningReads)
        vm.onEvent(ChatEvent.Visible(false))
        val reads = chat.runningReads
        advanceTimeBy(20_000)
        runCurrent()
        assertEquals(reads, chat.runningReads)
    }

    @Test
    fun `unassigned shell opens from the header list and can be stopped independently`() = onScreenTest {
        settings.settings.value = AppSettings(runningChips = false, confirmStopCommand = true)
        chat.runningCommands = listOf(
            RunningCommand("watch", "npm run watch", "/repo", 1),
            RunningCommand("other", "npm test", "/repo", 2, "s2"),
        )
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertTrue(vm.state.value.work.isEmpty)
        assertTrue(vm.state.value.showsRunningLine)

        vm.onEvent(ChatEvent.RunningSheet(true))
        runCurrent()
        assertTrue(chat.tailReads.isEmpty())
        vm.onEvent(ChatEvent.ShowRunningItem(RunningGroup.Commands, "other"))
        assertTrue(vm.state.value.workOpen)
        vm.onEvent(ChatEvent.ShowRunningItem(RunningGroup.Commands, "watch"))
        runCurrent()
        assertFalse(vm.state.value.workOpen)
        assertEquals("watch", vm.state.value.runningPanel?.item?.id)
        assertEquals(listOf("watch"), chat.tailReads)
        assertEquals("last line", vm.state.value.workOutput["watch"])

        vm.onEvent(ChatEvent.StopCommand("watch"))
        assertEquals("watch", vm.state.value.confirmingStop)
        vm.onEvent(ChatEvent.ConfirmStopCommand)
        runCurrent()
        assertNotNull(vm.state.value.runningPanel?.endedAt)
        assertFalse(vm.state.value.showsRunningLine)
        assertEquals(listOf("other"), chat.runningCommands.map { it.id })
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `a running chip opens its list then one shell that reads only its own output and stays once stopped`() = onScreenTest {
        settings.settings.value = AppSettings(confirmStopCommand = false)
        chat.runningCommands = listOf(
            RunningCommand("shell", "npm test", "/repo", 1, "s1"),
            RunningCommand("other", "watch", "/repo", 2, "s1"),
        )
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(listOf(RunningChip(RunningGroup.Commands, 2)), runningChips(vm.state.value.work, vm.state.value.runningChips))

        vm.onEvent(ChatEvent.ShowRunningList(RunningGroup.Commands))
        runCurrent()
        assertEquals(RunningPanel(RunningGroup.Commands), vm.state.value.runningPanel)
        assertTrue(chat.tailReads.isEmpty())

        vm.onEvent(ChatEvent.ShowRunningItem(RunningGroup.Commands, "shell"))
        runCurrent()
        assertEquals("npm test", vm.state.value.runningPanel?.item?.label)
        assertEquals(listOf("shell"), chat.tailReads)
        assertEquals("last line", vm.state.value.workOutput["shell"])

        vm.onEvent(ChatEvent.StopCommand("shell"))
        runCurrent()
        val panel = vm.state.value.runningPanel!!
        assertEquals("shell", panel.item?.id)
        assertNotNull(panel.endedAt)
        // Its last output stays readable in the open sheet.
        assertEquals("last line", vm.state.value.workOutput["shell"])

        vm.onEvent(ChatEvent.CloseRunningItem)
        assertNull(vm.state.value.runningPanel)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `with the running chips setting off nothing opens and an open list closes`() = onScreenTest {
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        vm.onEvent(ChatEvent.ShowRunningList(RunningGroup.Commands))
        assertEquals(RunningPanel(RunningGroup.Commands), vm.state.value.runningPanel)

        settings.settings.value = AppSettings(runningChips = false)
        runCurrent()
        assertFalse(vm.state.value.runningChips)
        assertNull(vm.state.value.runningPanel)
        assertTrue(runningChips(vm.state.value.work, vm.state.value.runningChips).isEmpty())
        vm.onEvent(ChatEvent.ShowRunningList(RunningGroup.Commands))
        assertNull(vm.state.value.runningPanel)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `opening a subagent session closes the running sheet`() = onScreenTest {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        vm.onEvent(ChatEvent.RunningSheet(true))
        runCurrent()
        assertTrue(vm.state.value.workOpen)

        vm.onEvent(ChatEvent.OpenSession("child"))
        assertFalse(vm.state.value.workOpen)
        assertEquals(ChatEffect.OpenSession("child"), vm.effect.first())
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `stop command is deduplicated and failed stop retains command`() = onScreenTest {
        settings.settings.value = AppSettings(confirmStopCommand = false)
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        val gate = CompletableDeferred<Unit>()
        chat.stopGate = gate
        chat.stopResult = Result.failure(OpenCodeError.Unreachable("offline"))
        vm.onEvent(ChatEvent.StopCommand("shell"))
        vm.onEvent(ChatEvent.StopCommand("shell"))
        runCurrent()
        assertEquals(listOf("shell"), chat.stops)
        assertEquals(setOf("shell"), vm.state.value.stoppingCommands)
        gate.complete(Unit)
        runCurrent()
        assertEquals(1, vm.state.value.work.commands.size)
        assertTrue(vm.state.value.stoppingCommands.isEmpty())
        chat.stopResult = Result.success(Unit)
        vm.onEvent(ChatEvent.StopCommand("shell"))
        runCurrent()
        assertTrue(vm.state.value.work.commands.isEmpty())
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `counting running work reads no transcripts and asks each running session once`() = runTest(main.testDispatcher) {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val child = root.copy(id = "child", parentId = "s1")
        val sessions = FakeSessions(model, others = listOf(child)).apply { activeIds = setOf("child", "broken") }
        sessions.failing = setOf("broken")
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        val loader = RunningWorkLoader(sessions, chat)
        repeat(3) {
            val result = loader.load(listOf(root)).getOrThrow()
            // An unreadable running session is skipped instead of failing the refresh.
            assertEquals(listOf("child"), result.sessions["s1"]!!.agents.map { it.session.id })
            assertEquals(listOf("shell"), result.sessions["s1"]!!.commands.map { it.id })
            assertTrue(result.errors.isEmpty())
        }
        assertEquals(0, chat.messageReads)
        // The child's parent is remembered; the unreadable session is retried.
        assertEquals(listOf("child", "broken", "broken", "broken"), sessions.gets)
        // The sheet reads the child's transcript for its start and agent.
        loader.load(listOf(root), details = true).getOrThrow()
        assertEquals(1, chat.messageReads)
    }

    @Test
    fun `a shell started by an idle subagent counts under the root and the subagent waits for it`() = runTest(main.testDispatcher) {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val child = root.copy(id = "child", parentId = "s1", title = "Start the stack", agent = "general")
        val sessions = FakeSessions(model, others = listOf(child))
        chat.runningCommands = listOf(RunningCommand("devenv", "devenv up", "/repo", 1, "child"))
        val loader = RunningWorkLoader(sessions, chat)
        repeat(3) {
            val work = loader.load(listOf(root)).getOrThrow().sessions["s1"]!!
            assertEquals(listOf(RunningCommand("devenv", "devenv up", "/repo", 1, "child", subagentId = "child")), work.commands)
            val agent = work.agents.single()
            assertEquals("child", agent.session.id)
            assertTrue(agent.waiting)
        }
        // The owner's parent is remembered; counting reads no transcript.
        assertEquals(listOf("child"), sessions.gets)
        assertEquals(0, chat.messageReads)
        // The sheet shows the waiting subagent's task and agent.
        val detailed = loader.load(listOf(root), details = true).getOrThrow().sessions["s1"]!!.agents.single()
        assertEquals("Start the stack", detailed.session.title)
        assertEquals("general", detailed.session.agent)
        assertTrue(detailed.waiting)
    }

    @Test
    fun `a shell started by a nested subagent counts under the root through its top subagent`() = runTest(main.testDispatcher) {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val child = root.copy(id = "child", parentId = "s1")
        val grandchild = root.copy(id = "grandchild", parentId = "child")
        val sessions = FakeSessions(model, others = listOf(child, grandchild))
        chat.runningCommands = listOf(RunningCommand("watch", "npm run watch", "/repo", 1, "grandchild"))
        val work = RunningWorkLoader(sessions, chat).load(listOf(root)).getOrThrow().sessions["s1"]!!
        assertEquals("child", work.commands.single().subagentId)
        assertEquals("grandchild", work.commands.single().sessionId)
        assertEquals(listOf("child" to true), work.agents.map { it.session.id to it.waiting })
    }

    @Test
    fun `a running subagent with shells is listed once and not as waiting`() = runTest(main.testDispatcher) {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val child = root.copy(id = "child", parentId = "s1")
        val sessions = FakeSessions(model, others = listOf(child)).apply { activeIds = setOf("child") }
        chat.runningCommands = listOf(RunningCommand("watch", "npm run watch", "/repo", 1, "child"))
        val work = RunningWorkLoader(sessions, chat).load(listOf(root)).getOrThrow().sessions["s1"]!!
        assertEquals(listOf("child" to false), work.agents.map { it.session.id to it.waiting })
        assertEquals(listOf("watch"), work.commands.map { it.id })
        assertEquals(listOf("child"), sessions.gets)
    }

    @Test
    fun `root shells, shells without owner and shells of other or unreadable sessions keep their place`() = runTest(main.testDispatcher) {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val stranger = root.copy(id = "stranger", parentId = null)
        val sessions = FakeSessions(model, others = listOf(stranger)).apply { failing = setOf("broken") }
        chat.runningCommands = listOf(
            RunningCommand("own", "build", "/repo", 1, "s1"),
            RunningCommand("unknown", "watch", "/repo", 1),
            RunningCommand("other", "test", "/repo", 1, "stranger"),
            RunningCommand("lost", "serve", "/repo", 1, "broken"),
        )
        val result = RunningWorkLoader(sessions, chat).load(listOf(root)).getOrThrow()
        val work = result.sessions["s1"]!!
        assertEquals(listOf(RunningCommand("own", "build", "/repo", 1, "s1")), work.commands)
        assertTrue(work.agents.isEmpty())
        assertEquals(listOf("unknown"), result.unassigned.map { it.id })
        // An unreadable owner is skipped, not fatal.
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun `stopping a subagent waiting for its shells stops them instead of interrupting it`() = onScreenTest {
        settings.settings.value = AppSettings(confirmStopCommand = false)
        val child = FakeSessions(model).get("s1").getOrThrow().copy(id = "child", parentId = "s1")
        val sessions = FakeSessions(model, others = listOf(child))
        chat.runningCommands = listOf(
            RunningCommand("devenv", "devenv up", "/repo", 1, "child"),
            RunningCommand("own", "build", "/repo", 1, "s1"),
        )
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(listOf("child"), vm.state.value.work.agents.map { it.session.id })

        vm.onEvent(ChatEvent.StopAgent("child"))
        runCurrent()
        assertTrue(chat.interrupts.isEmpty())
        assertEquals(listOf("devenv"), chat.stops)
        assertTrue(vm.state.value.work.agents.isEmpty())
        assertEquals(listOf("own"), vm.state.value.work.commands.map { it.id })
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `elapsed time follows the server clock and is never negative`() {
        assertEquals(15_000, elapsedMs(startedAt = 100_000, deviceNow = 98_000, offsetMs = 17_000))
        assertEquals(0, elapsedMs(startedAt = 100_000, deviceNow = 90_000, offsetMs = 0))
    }

    @Test
    fun `a chat knows the server clock before it reads running work`() = runTest(main.testDispatcher) {
        chat.clockOffsetMs = -300_000

        assertEquals(-300_000, vm().state.value.clockOffsetMs)
    }

    @Test
    fun `stop asks for confirmation unless turned off`() = onScreenTest {
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        vm.onEvent(ChatEvent.StopCommand("shell"))
        runCurrent()
        assertEquals("shell", vm.state.value.confirmingStop)
        assertTrue(chat.stops.isEmpty())
        vm.onEvent(ChatEvent.DismissStopCommand)
        assertNull(vm.state.value.confirmingStop)
        assertTrue(chat.stops.isEmpty())
        vm.onEvent(ChatEvent.StopCommand("shell"))
        vm.onEvent(ChatEvent.ConfirmStopCommand)
        runCurrent()
        assertNull(vm.state.value.confirmingStop)
        assertEquals(listOf("shell"), chat.stops)
        assertTrue(vm.state.value.work.commands.isEmpty())

        settings.settings.value = AppSettings(confirmStopCommand = false)
        chat.runningCommands = listOf(RunningCommand("other", "watch", "/repo", 1, "s1"))
        vm.onEvent(ChatEvent.RefreshRunning)
        runCurrent()
        vm.onEvent(ChatEvent.StopCommand("other"))
        runCurrent()
        assertNull(vm.state.value.confirmingStop)
        assertEquals(listOf("shell", "other"), chat.stops)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `stop all commands stops every command of this session and leaves unassigned ones`() = onScreenTest {
        chat.runningCommands = listOf(
            RunningCommand("build", "build", "/repo", 1, "s1"),
            RunningCommand("test", "test", "/repo", 1, "s1"),
            RunningCommand("watch", "watch", "/repo", 1),
        )
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(listOf("watch"), vm.state.value.unassignedCommands.map { it.id })

        vm.onEvent(ChatEvent.StopAll(RunningGroup.Commands))
        assertEquals(StopAllTarget.Group(RunningGroup.Commands), vm.state.value.confirmingStopAll)
        vm.onEvent(ChatEvent.DismissStopAll)
        assertNull(vm.state.value.confirmingStopAll)
        assertTrue(chat.stops.isEmpty())

        val gate = CompletableDeferred<Unit>()
        chat.stopGate = gate
        vm.onEvent(ChatEvent.StopAll(RunningGroup.Commands))
        vm.onEvent(ChatEvent.ConfirmStopAll)
        runCurrent()
        // Both stops run at once, each with its spinner.
        assertEquals(setOf("build", "test"), chat.stops.toSet())
        assertEquals(setOf("build", "test"), vm.state.value.stoppingCommands)
        gate.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.work.commands.isEmpty())
        assertTrue(vm.state.value.stoppingCommands.isEmpty())
        assertEquals(listOf("watch"), vm.state.value.unassignedCommands.map { it.id })
        assertFalse("watch" in chat.stops)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `stop all subagents interrupts each child and never this session`() = onScreenTest {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val children = listOf("c1", "c2").map { root.copy(id = it, parentId = "s1", title = "Child $it") }
        val sessions = FakeSessions(model, others = children).apply { activeIds = setOf("s1", "c1", "c2") }
        chat.onInterrupt = { sessions.activeIds -= it }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(listOf("c1", "c2"), vm.state.value.work.agents.map { it.session.id })

        vm.onEvent(ChatEvent.StopAll(RunningGroup.Agents))
        assertEquals(StopAllTarget.Group(RunningGroup.Agents), vm.state.value.confirmingStopAll)
        vm.onEvent(ChatEvent.ConfirmStopAll)
        runCurrent()
        assertEquals(setOf("c1", "c2"), chat.interrupts.toSet())
        assertFalse("s1" in chat.interrupts)
        assertTrue(vm.state.value.work.agents.isEmpty())
        assertTrue(vm.state.value.stoppingAgents.isEmpty())
        assertNull(vm.state.value.confirmingStopAll)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `stop everything asks first then stops every subagent and command of this session and leaves unassigned ones`() = onScreenTest {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val children = listOf("c1", "c2").map { root.copy(id = it, parentId = "s1", title = "Child $it") }
        val sessions = FakeSessions(model, others = children).apply { activeIds = setOf("s1", "c1", "c2") }
        chat.onInterrupt = { sessions.activeIds -= it }
        chat.runningCommands = listOf(
            RunningCommand("build", "build", "/repo", 1, "s1"),
            RunningCommand("watch", "watch", "/repo", 1),
        )
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(listOf("c1", "c2"), vm.state.value.work.agents.map { it.session.id })
        assertEquals(listOf("build"), vm.state.value.work.commands.map { it.id })

        vm.onEvent(RunningStop.All.event)
        assertEquals(StopAllTarget.Everything, vm.state.value.confirmingStopAll)
        vm.onEvent(ChatEvent.DismissStopAll)
        assertNull(vm.state.value.confirmingStopAll)
        assertTrue(chat.interrupts.isEmpty())
        assertTrue(chat.stops.isEmpty())

        val gate = CompletableDeferred<Unit>()
        chat.stopGate = gate
        vm.onEvent(ChatEvent.StopAll(StopAllTarget.Everything))
        vm.onEvent(ChatEvent.ConfirmStopAll)
        runCurrent()
        assertNull(vm.state.value.confirmingStopAll)
        // Shells and subagents stop at once; Stop all spins while everything stops.
        assertEquals(setOf("build"), vm.state.value.stoppingCommands)
        assertTrue(RunningStop.Group(RunningGroup.Commands, 1).stopping(vm.state.value))
        gate.complete(Unit)
        runCurrent()
        assertEquals(setOf("c1", "c2"), chat.interrupts.toSet())
        assertFalse("s1" in chat.interrupts)
        assertEquals(listOf("build"), chat.stops)
        assertTrue(vm.state.value.work.isEmpty)
        assertTrue(vm.state.value.stoppingCommands.isEmpty())
        assertTrue(vm.state.value.stoppingAgents.isEmpty())
        assertEquals(listOf("watch"), vm.state.value.unassignedCommands.map { it.id })
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `stopping one subagent interrupts only its child session after confirmation`() = onScreenTest {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val children = listOf("c1", "c2").map { root.copy(id = it, parentId = "s1") }
        val sessions = FakeSessions(model, others = children).apply { activeIds = setOf("c1", "c2") }
        chat.onInterrupt = { sessions.activeIds -= it }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()

        vm.onEvent(ChatEvent.StopAgent("c1"))
        assertEquals("c1", vm.state.value.confirmingStopAgent)
        assertTrue(chat.interrupts.isEmpty())
        vm.onEvent(ChatEvent.ConfirmStopAgent)
        runCurrent()
        assertNull(vm.state.value.confirmingStopAgent)
        assertEquals(listOf("c1"), chat.interrupts)
        assertEquals(listOf("c2"), vm.state.value.work.agents.map { it.session.id })
        // The parent is never stopped from the sheet.
        vm.onEvent(ChatEvent.StopAgent("s1"))
        vm.onEvent(ChatEvent.ConfirmStopAgent)
        runCurrent()
        assertEquals(listOf("c1"), chat.interrupts)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `partial stop failures are counted in one message and keep the failed items`() = onScreenTest {
        val root = FakeSessions(model).get("s1").getOrThrow()
        val children = listOf("c1", "c2", "c3").map { root.copy(id = it, parentId = "s1") }
        val sessions = FakeSessions(model, others = children).apply { activeIds = setOf("c1", "c2", "c3") }
        chat.onInterrupt = { sessions.activeIds -= it }
        chat.interruptFailing = setOf("c2", "c3")
        chat.runningCommands = listOf(
            RunningCommand("build", "build", "/repo", 1, "s1"),
            RunningCommand("test", "test", "/repo", 1, "s1"),
        )
        chat.stopFailing = setOf("test")
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()

        vm.onEvent(ChatEvent.StopAll(RunningGroup.Commands))
        vm.onEvent(ChatEvent.ConfirmStopAll)
        runCurrent()
        assertEquals(listOf("test"), vm.state.value.work.commands.map { it.id })
        assertEquals(
            ChatEffect.ShowMessage(UiText.Plural(Res.plurals.chat_running_stop_commands_failed, 1, listOf(1))),
            vm.effect.first(),
        )

        vm.onEvent(ChatEvent.StopAll(RunningGroup.Agents))
        vm.onEvent(ChatEvent.ConfirmStopAll)
        runCurrent()
        assertEquals(listOf("c2", "c3"), vm.state.value.work.agents.map { it.session.id })
        assertEquals(
            ChatEffect.ShowMessage(UiText.Plural(Res.plurals.chat_running_stop_agents_failed, 2, listOf(2))),
            vm.effect.first(),
        )
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `chat polls running work every 15 s and every 5 s with live output open`() = onScreenTest {
        chat.runningCommands = listOf(RunningCommand("shell", "build", "/repo", 1, "s1"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(1, chat.runningReads)
        advanceTimeBy(14_000)
        runCurrent()
        assertEquals(1, chat.runningReads)
        advanceTimeBy(1_100)
        runCurrent()
        assertEquals(2, chat.runningReads)
        vm.onEvent(ChatEvent.ShowRunningItem(RunningGroup.Commands, "shell"))
        runCurrent()
        val opened = chat.runningReads
        advanceTimeBy(15_100)
        runCurrent()
        assertTrue(chat.runningReads >= opened + 3)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `running work is not polled while the server is unreachable`() = onScreenTest {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertEquals(1, chat.runningReads)

        events.connection.value = ConnectionState.Reconnecting
        advanceTimeBy(120_000)
        runCurrent()
        assertEquals(1, chat.runningReads)

        events.connection.value = ConnectionState.Connected
        events.flow.emit(ServerEvent.Connected)
        advanceTimeBy(16_000)
        runCurrent()
        assertTrue(chat.runningReads >= 2)
        vm.onEvent(ChatEvent.Visible(false))
    }

    @Test
    fun `MCP menu and slash open the same project panel without prompting`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertTrue(mcps.directories.isEmpty())
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        assertEquals(listOf("/repo"), mcps.directories)
        assertEquals(mcps.servers, vm.state.value.mcps?.servers)
        vm.onEvent(ChatEvent.CloseMcps)
        assertNull(vm.state.value.mcps)
        vm.onEvent(ChatEvent.DraftChanged("/mcps"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(mcps.servers, vm.state.value.mcps?.servers)
        assertEquals("", vm.state.value.draft)
        assertTrue(chat.prompts.isEmpty())
        assertTrue(chat.commands.isEmpty())
        vm.onEvent(ChatEvent.CloseMcps)
        vm.onEvent(ChatEvent.DraftChanged("/mc"))
        vm.onEvent(ChatEvent.PickSuggestion(vm.state.value.suggestions.single()))
        advanceUntilIdle()
        assertEquals(mcps.servers, vm.state.value.mcps?.servers)
    }

    @Test
    fun `MCP connection is reloaded and duplicate requests are ignored while pending`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        mcps.gate = gate
        vm.onEvent(ChatEvent.SetMcpConnected("test", false))
        vm.onEvent(ChatEvent.SetMcpConnected("test", false))
        runCurrent()
        assertEquals(setOf("test"), vm.state.value.mcps?.changing)
        assertEquals(listOf(Triple("/repo", "test", false)), mcps.changes)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(McpStatus.Disabled, vm.state.value.mcps?.servers?.single()?.status)
        assertEquals(emptySet<String>(), vm.state.value.mcps?.changing)
        vm.onEvent(ChatEvent.SetMcpConnected("test", true))
        advanceUntilIdle()
        assertEquals(McpStatus.Connected, vm.state.value.mcps?.servers?.single()?.status)
    }

    @Test
    fun `MCP refresh failure retains content and can be retried`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        mcps.listFailure = OpenCodeError.Unreachable("offline")
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        assertTrue(vm.state.value.mcps?.error != null)
        assertFalse(vm.state.value.mcps!!.loading)
        mcps.listFailure = null
        vm.onEvent(ChatEvent.RefreshMcps)
        advanceUntilIdle()
        assertNull(vm.state.value.mcps?.error)
        mcps.listFailure = OpenCodeError.Unreachable("offline")
        vm.onEvent(ChatEvent.RefreshMcps)
        advanceUntilIdle()
        assertEquals(mcps.servers, vm.state.value.mcps?.servers)
        assertTrue(vm.state.value.mcps?.error != null)
    }

    @Test
    fun `MCP connection failure does not fake success and reports the error`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        mcps.changeFailure = OpenCodeError.Unreachable("offline")
        vm.onEvent(ChatEvent.SetMcpConnected("test", false))
        advanceUntilIdle()
        assertTrue(vm.effect.first() is ChatEffect.ShowMessage)
        assertEquals(McpStatus.Connected, vm.state.value.mcps?.servers?.single()?.status)
        assertTrue(vm.state.value.mcps!!.changing.isEmpty())
    }

    @Test
    fun `MCP status events update an open panel but do not fetch when closed`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        mcps.servers = listOf(McpServer("test", McpStatus.NeedsAuth))
        events.flow.emit(ServerEvent.McpsChanged)
        advanceUntilIdle()
        assertEquals(McpStatus.NeedsAuth, vm.state.value.mcps?.servers?.single()?.status)
        vm.onEvent(ChatEvent.CloseMcps)
        val requests = mcps.directories.size
        events.flow.emit(ServerEvent.McpsChanged)
        advanceUntilIdle()
        assertEquals(requests, mcps.directories.size)
    }

    @Test
    fun `closing the MCP panel during a change does not reopen it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        val gate = CompletableDeferred<Unit>()
        mcps.gate = gate
        vm.onEvent(ChatEvent.SetMcpConnected("test", false))
        runCurrent()
        vm.onEvent(ChatEvent.CloseMcps)
        gate.complete(Unit)
        advanceUntilIdle()
        assertNull(vm.state.value.mcps)
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        assertEquals(McpStatus.Disabled, vm.state.value.mcps?.servers?.single()?.status)
    }

    @Test
    fun `MCP panel opened before the session directory is known loads once it is`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply {
            uncached = true
            loaded = CompletableDeferred()
        }
        val vm = vm(sessions)
        runCurrent()
        vm.onEvent(ChatEvent.DraftChanged("/mcps"))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        assertTrue(mcps.directories.isEmpty())
        sessions.loaded!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("/repo"), mcps.directories)
        assertEquals(mcps.servers, vm.state.value.mcps?.servers)
        assertFalse(vm.state.value.mcps!!.loading)
    }

    @Test
    fun `opening MCPs from the menu keeps the unsent prompt and attachments`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val attachment = PromptAttachment("data:text/plain;base64,QQ==", "note.txt", "text/plain")
        vm.onEvent(ChatEvent.DraftChanged("unfinished prompt"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(attachment)))
        mcps.servers = emptyList()
        vm.onEvent(ChatEvent.OpenMcps)
        advanceUntilIdle()
        assertEquals(emptyList<McpServer>(), vm.state.value.mcps?.servers)
        assertEquals("unfinished prompt", vm.state.value.draft)
        assertEquals(listOf(attachment), vm.state.value.attachments)
        assertFalse(vm.state.value.mcps!!.loading)
    }

    @Test
    fun `quoting puts the selection in the composer and asks for the keyboard`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("Why"))
        vm.onEvent(ChatEvent.Quote("  the selected\npart "))
        assertEquals("Why\n↳ \"the selected part\" ", vm.state.value.draft)
        assertEquals(1, vm.state.value.composerFocus)
        assertTrue(chat.prompts.isEmpty())

        vm.onEvent(ChatEvent.Quote("   "))
        assertEquals(1, vm.state.value.composerFocus)
    }

    private val reviewedApp = FileDiff("/repo/app/Main.kt", "modified", 1, 1, "@@ -1,2 +1,2 @@\n fun main() {\n-    old()\n+    new()")
    private val reviewedLib = FileDiff("/repo/lib/Main.kt", "deleted", 0, 1, "@@ -1 +0,0 @@\n-gone")

    private fun ChatViewModel.comment(path: String, vararg lines: Int, text: String) {
        lines.forEach { onEvent(ChatEvent.SelectDiffLine(path, it)) }
        onEvent(ChatEvent.CommentOnSelection)
        onEvent(ChatEvent.ReviewCommentChanged(text))
        onEvent(ChatEvent.SaveReviewNote)
    }

    @Test
    fun `review comments on several files join the draft with its text and attachments and wait for Send`() = runTest(main.testDispatcher) {
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(reviewedApp, reviewedLib))
        val vm = vm()
        advanceUntilIdle()
        val attachment = PromptAttachment("data:text/plain;base64,QQ==", "note.txt", "text/plain")
        vm.onEvent(ChatEvent.DraftChanged("Also check the tests"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(attachment)))
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()

        vm.comment(reviewedApp.path, 2, 3, text = "Rename")
        vm.comment(reviewedLib.path, 1, text = "Still used?")
        assertEquals(2, vm.state.value.review.size)
        assertNull(vm.state.value.diffSelection)
        assertNull(vm.state.value.reviewEditor)

        // Edited from the list; a blank comment is not saved.
        val first = vm.state.value.review.first { it.path == reviewedApp.path }
        vm.onEvent(ChatEvent.EditReviewNote(first.id))
        assertEquals("Rename", vm.state.value.reviewEditor?.comment)
        vm.onEvent(ChatEvent.ReviewCommentChanged("Rename it"))
        vm.onEvent(ChatEvent.SaveReviewNote)
        vm.comment(reviewedApp.path, 1, text = "  ")
        assertEquals(2, vm.state.value.review.size)
        vm.onEvent(ChatEvent.CloseReviewEditor)
        assertEquals(listOf("Rename it", "Still used?"), vm.state.value.review.map { it.comment })

        vm.onEvent(ChatEvent.AddReviewToDraft)
        // The text stays as typed; the review waits on a card above it.
        assertEquals("Also check the tests", vm.state.value.draft)
        assertEquals(listOf("Rename it", "Still used?"), vm.state.value.reviewDraft.map { it.comment })
        assertEquals(listOf(attachment), vm.state.value.attachments)
        assertTrue(vm.state.value.review.isEmpty())
        assertNull(vm.state.value.changes)
        assertEquals(1, vm.state.value.composerFocus)
        assertTrue(chat.prompts.isEmpty())
        // Another opening of the chat finds the card.
        assertEquals(2, vm().state.value.reviewDraft.size)

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(
            listOf(
                "Also check the tests\n\nReview comments on the changes:\n\n" +
                    "1. `app/Main.kt` old line 2, new line 2\n```diff\n-    old()\n+    new()\n```\nRename it\n\n" +
                    "2. `lib/Main.kt` old line 1 (removed)\n```diff\n-gone\n```\nStill used?",
            ),
            chat.prompts.map { it.first },
        )
        assertTrue(vm.state.value.reviewDraft.isEmpty())
        assertEquals("", vm.state.value.draft)
    }

    @Test
    fun `the review comes after attachment captions so the transcript shows it as a card`() = runTest(main.testDispatcher) {
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(reviewedApp))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("See the file"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(PromptAttachment("data:text/plain;base64,QQ==", "note.txt", "text/plain", caption = "The log"))))
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()
        vm.comment(reviewedApp.path, 2, text = "Keep it")
        vm.onEvent(ChatEvent.AddReviewToDraft)

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        val sent = chat.prompts.single().first
        val read = parseReviewMessage(sent)
        assertNotNull(sent, read)
        assertEquals("See the file\n\n[File 1: note.txt] The log", read!!.text)
        assertEquals(listOf("Keep it"), read.notes.map { it.comment })
    }

    @Test
    fun `removing the review card from the message puts its comments back in the review`() = runTest(main.testDispatcher) {
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(reviewedApp))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()
        vm.comment(reviewedApp.path, 2, text = "Keep it")
        vm.onEvent(ChatEvent.AddReviewToDraft)
        assertEquals(1, vm.state.value.reviewDraft.size)
        assertTrue(vm.state.value.canSend)

        vm.onEvent(ChatEvent.RemoveReviewFromDraft)
        assertTrue(vm.state.value.reviewDraft.isEmpty())
        assertEquals(listOf("Keep it"), vm.state.value.review.map { it.comment })
        assertFalse(vm.state.value.canSend)
    }

    @Test
    fun `a command draft with a review is sent as a prompt instead of running`() = runTest(main.testDispatcher) {
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(reviewedApp))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/undo"))
        vm.onEvent(ChatEvent.BtwMode(true))
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()
        vm.comment(reviewedApp.path, 3, text = "Why?")

        vm.onEvent(ChatEvent.AddReviewToDraft)
        assertEquals("/undo", vm.state.value.draft)
        assertFalse(vm.state.value.isShell || vm.state.value.isBtw)

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        val sent = chat.prompts.single().first
        assertTrue(sent, sent.startsWith("/undo\n\nReview comments on the changes:"))
        assertTrue(sent, sent.endsWith("Why?"))
        assertEquals(0, vm.state.value.revertedCount)
    }

    @Test
    fun `review comments stay with their chat and outdate when the diff changes`() = runTest(main.testDispatcher) {
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(reviewedApp))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()
        vm.comment(reviewedApp.path, 2, text = "Keep it")
        val note = vm.state.value.review.single()
        assertEquals(listOf(DiffLine(DiffLineKind.Removed, 2, null, "    old()")), note.lines)

        assertTrue(vm(sessionId = "s2").state.value.review.isEmpty())
        assertTrue(vm(serverId = "other").state.value.review.isEmpty())
        val reopened = vm()
        assertEquals(listOf(note), reopened.state.value.review)

        // The agent rewrote the line: the note keeps its excerpt and is marked outdated, and a
        // selection on the old diff is dropped.
        vm.onEvent(ChatEvent.SelectDiffLine(reviewedApp.path, 3))
        assertNotNull(vm.state.value.diffSelection)
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(reviewedApp.copy(patch = "@@ -1,2 +1,2 @@\n fun main() {\n-    older()\n+    new()")))
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()
        assertNull(vm.state.value.diffSelection)
        assertTrue(vm.state.value.review.single().outdated)
        assertTrue(reopened.state.value.review.single().outdated)
        assertEquals(note.lines, reopened.state.value.review.single().lines)

        reopened.onEvent(ChatEvent.RemoveReviewNote(note.id))
        assertTrue(reopened.state.value.review.isEmpty())
        advanceUntilIdle()
        assertTrue(vm.state.value.review.isEmpty())
    }

    @Test
    fun `an outdated note of the folder is neither marked nor reopened in the session changes`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vcs.diffs = listOf(reviewedApp)
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Folder))
        advanceUntilIdle()
        vm.comment(reviewedApp.path, 2, text = "Folder note")
        // The folder moved on; the session still shows the lines the note was written on.
        vcs.diffs = listOf(reviewedApp.copy(patch = "@@ -1,2 +1,2 @@\n fun main() {\n-    older()\n+    new()"))
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Folder))
        advanceUntilIdle()
        assertTrue(vm.state.value.review.single().outdated)
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(reviewedApp))
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()

        val lines = UnifiedDiff.parse(reviewedApp.patch)
        assertEquals(emptySet<Int>(), lines.notedIndices(reviewedApp.path, vm.state.value.review))
        vm.onEvent(ChatEvent.SelectDiffLine(reviewedApp.path, 2))
        vm.onEvent(ChatEvent.CommentOnSelection)
        assertNull(vm.state.value.reviewEditor?.noteId)
        assertEquals("", vm.state.value.reviewEditor?.comment)
        vm.onEvent(ChatEvent.ReviewCommentChanged("Session note"))
        vm.onEvent(ChatEvent.SaveReviewNote)
        assertEquals(listOf("Folder note", "Session note"), vm.state.value.review.map { it.comment })
        assertEquals(listOf(true, false), vm.state.value.review.map { it.outdated })
    }

    @Test
    fun `the reading position is kept for the next opening of the chat`() = runTest(main.testDispatcher) {
        vm().onEvent(ChatEvent.ScrollMoved(ScrollMemory.Anchor("u1", 12)))
        assertEquals(ScrollMemory.Anchor("u1", 12), vm().state.value.savedScroll)

        vm().onEvent(ChatEvent.ScrollMoved(null))
        assertEquals(null, vm().state.value.savedScroll)
    }

    @Test
    fun `export reads the complete server transcript and can retry after failure`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        backgroundScope.launch { vm.effect.collect { effects += it } }
        runCurrent()
        vm.onEvent(ChatEvent.DraftChanged("keep draft"))
        vm.onEvent(ChatEvent.ExportSheet(true))
        vm.onEvent(ChatEvent.Export(save = true))
        vm.onEvent(ChatEvent.Export(save = true))
        advanceUntilIdle()
        assertEquals(1, sessions.exports)
        assertTrue(vm.state.value.exportOpen)
        assertFalse(vm.state.value.exporting)
        sessions.exportResult = Result.success(listOf(Message.User("older", 0, "not loaded in chat")))
        vm.onEvent(ChatEvent.Export(save = false))
        advanceUntilIdle()
        runCurrent()
        val exported = effects.filterIsInstance<ChatEffect.ExportTranscript>().single()
        assertTrue(exported.file.content.contains("not loaded in chat"))
        assertEquals(TranscriptFormat.Markdown, exported.file.format)
        assertFalse(exported.save)
        assertTrue(vm.state.value.exporting)
        assertTrue(vm.state.value.exportOpen)
        assertEquals(ExportPhase.PreparingFile, vm.state.value.exportPhase)
        vm.onEvent(ChatEvent.ExportReady)
        assertFalse(vm.state.value.exportOpen)
        assertEquals("keep draft", vm.state.value.draft)
    }

    @Test
    fun `JSON export uses the native document without the Markdown projection and can retry`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        backgroundScope.launch { vm.effect.collect { effects += it } }
        runCurrent()
        vm.onEvent(ChatEvent.DraftChanged("keep draft"))
        vm.onEvent(ChatEvent.ExportSheet(true))
        vm.onEvent(ChatEvent.SelectExportFormat(TranscriptFormat.Json))
        vm.onEvent(ChatEvent.Export(save = true))
        vm.onEvent(ChatEvent.Export(save = true))
        vm.onEvent(ChatEvent.SelectExportFormat(TranscriptFormat.Markdown))
        advanceUntilIdle()
        assertEquals(1, sessions.jsonExports)
        assertEquals(0, sessions.exports)
        assertTrue(vm.state.value.exportOpen)
        assertFalse(vm.state.value.exporting)
        assertEquals(TranscriptFormat.Json, vm.state.value.exportFormat)
        val native = """{"info":{"id":"s1"},"messages":[],"future":"retained"}"""
        sessions.jsonExportResult = Result.success(native)
        vm.onEvent(ChatEvent.Export(save = true))
        advanceUntilIdle()
        runCurrent()
        val exported = effects.filterIsInstance<ChatEffect.ExportTranscript>().single()
        assertEquals(native, exported.file.content)
        assertEquals(TranscriptFormat.Json, exported.file.format)
        assertTrue(exported.file.name.endsWith(".json"))
        assertTrue(exported.save)
        assertTrue(vm.state.value.exporting)
        assertTrue(vm.state.value.exportOpen)
        vm.onEvent(ChatEvent.ExportReady)
        assertFalse(vm.state.value.exportOpen)
        assertEquals("keep draft", vm.state.value.draft)
        vm.onEvent(ChatEvent.ExportSheet(true))
        vm.onEvent(ChatEvent.SelectExportFormat(TranscriptFormat.Markdown))
        assertEquals(TranscriptFormat.Markdown, vm.state.value.exportFormat)
    }

    private val pins = InMemoryPinnedSessions()
    private val mutes = io.github.beppe2880.opencodemobile.core.domain.InMemoryMutedSessions()
    private val unread = InMemoryUnreadSessions()
    private val catalog = FakeCatalog(model)

    @Test
    fun `export shows real stages until the native file is ready and native failure allows retry`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val responseStarted = kotlinx.coroutines.CompletableDeferred<Unit>()
        val downloaded = kotlinx.coroutines.CompletableDeferred<Unit>()
        val prepared = kotlinx.coroutines.CompletableDeferred<Unit>()
        sessions.exportResult = Result.success(listOf(Message.User("u", 0, "text")))
        sessions.exportWork = { progress ->
            progress(SessionExportProgress(SessionExportStage.WaitingForServer))
            responseStarted.await()
            progress(SessionExportProgress(SessionExportStage.Downloading, 30, 100))
            downloaded.await()
            progress(SessionExportProgress(SessionExportStage.PreparingMessages, 1, 4))
            prepared.await()
        }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.ExportSheet(true))
        vm.onEvent(ChatEvent.Export(save = false))
        runCurrent()
        assertEquals(ExportPhase.WaitingForServer, vm.state.value.exportPhase)
        assertNull(vm.state.value.exportFraction)
        responseStarted.complete(Unit)
        runCurrent()
        assertEquals(ExportPhase.Downloading, vm.state.value.exportPhase)
        assertEquals(0.3f, vm.state.value.exportFraction)
        assertTrue(vm.state.value.exportOpen)
        downloaded.complete(Unit)
        runCurrent()
        assertEquals(ExportPhase.PreparingMessages, vm.state.value.exportPhase)
        assertEquals(0.25f, vm.state.value.exportFraction)
        prepared.complete(Unit)
        advanceUntilIdle()
        assertEquals(ExportPhase.PreparingFile, vm.state.value.exportPhase)
        assertNull(vm.state.value.exportFraction)
        vm.onEvent(ChatEvent.ExportFileProgress(1, 2))
        assertEquals(0.5f, vm.state.value.exportFraction)
        assertTrue(vm.state.value.exporting)
        vm.onEvent(ChatEvent.Export(save = false))
        assertEquals(1, sessions.exports)
        vm.onEvent(ChatEvent.ExportFailed)
        assertFalse(vm.state.value.exporting)
        assertTrue(vm.state.value.exportOpen)
        vm.onEvent(ChatEvent.Export(save = false))
        advanceUntilIdle()
        assertEquals(2, sessions.exports)
        vm.onEvent(ChatEvent.ExportReady)
        assertFalse(vm.state.value.exportOpen)
        assertFalse(vm.state.value.exporting)
    }

    private val savedOnly = ModelInfo(ModelRef("gone", "anthropic"), "Gone", "anthropic", null, 1, false, emptyList(), 0, true, "active")

    @Test
    fun `the saved models show while the server is slow and the open picker is then updated`() = runTest(main.testDispatcher) {
        catalog.saved["/repo"] = listOf(savedOnly)
        catalog.modelsGate = CompletableDeferred()
        val vm = vm()
        vm.onEvent(ChatEvent.ModelSheet(true))
        advanceUntilIdle()
        assertEquals(listOf(savedOnly), vm.state.value.models)

        catalog.modelsGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(catalog.offered, vm.state.value.models)
        assertTrue(vm.state.value.modelSheetOpen)
    }

    @Test
    fun `offline the saved models show and the next connection refreshes them`() = runTest(main.testDispatcher) {
        catalog.saved["/repo"] = listOf(savedOnly)
        catalog.modelsResult = Result.failure(OpenCodeError.Unreachable("offline"))
        val sessions = FakeSessions(model).apply { failing = setOf("s1") }
        val vm = vm(sessions)
        advanceUntilIdle()
        assertEquals(listOf(savedOnly), vm.state.value.models)

        sessions.failing = emptySet()
        catalog.modelsResult = Result.success(catalog.offered)
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()
        assertEquals(catalog.offered, vm.state.value.models)
    }

    @Test
    fun `a failed or empty refresh keeps the saved models`() = runTest(main.testDispatcher) {
        catalog.saved["/repo"] = listOf(savedOnly)
        for (answer in listOf(Result.failure(OpenCodeError.Unreachable("offline")), Result.success(emptyList<ModelInfo>()))) {
            catalog.modelsResult = answer
            val vm = vm()
            advanceUntilIdle()
            vm.onEvent(ChatEvent.ProvidersConnected)
            advanceUntilIdle()
            assertEquals(listOf(savedOnly), vm.state.value.models)
        }
    }

    @Test
    fun `a provider connected or removed updates the models of an open chat`() = runTest(main.testDispatcher) {
        catalog.saved["/repo"] = listOf(savedOnly)
        val vm = vm()
        advanceUntilIdle()

        catalog.modelsResult = Result.success(catalog.offered.take(1))
        events.flow.emit(ServerEvent.ModelsChanged)
        advanceUntilIdle()
        assertEquals(catalog.offered.take(1), vm.state.value.models)

        catalog.modelsResult = Result.success(catalog.offered)
        vm.onEvent(ChatEvent.ProvidersConnected)
        advanceUntilIdle()
        assertEquals(catalog.offered, vm.state.value.models)
    }

    @Test
    fun `a chat moved to another folder shows the models saved for that one`() = runTest(main.testDispatcher) {
        val other = savedOnly.copy(name = "Other")
        catalog.saved["/repo"] = listOf(savedOnly)
        catalog.saved["/other"] = listOf(other)
        catalog.modelsResult = Result.failure(OpenCodeError.Unreachable("offline"))
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()

        sessions.sessionInfo = sessions.sessionInfo.copy(directory = "/other")
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()

        assertEquals(listOf(other), vm.state.value.models)
    }

    @Test
    fun `a saved model picked for the next message is dropped when the server no longer has it`() = runTest(main.testDispatcher) {
        catalog.saved["/repo"] = listOf(savedOnly)
        catalog.modelsGate = CompletableDeferred()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectModel(savedOnly.ref))
        assertEquals(savedOnly.ref, vm.state.value.model)

        catalog.modelsGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(model, vm.state.value.model)
        assertTrue(vm.effect.first() is ChatEffect.ShowMessage)
    }

    @Test
    fun `a new chat never starts with a model that is only saved`() = runTest(main.testDispatcher) {
        catalog.saved["/repo"] = listOf(savedOnly)
        catalog.configured = Result.success(savedOnly.ref)
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.NewSession)
        advanceUntilIdle()
        assertTrue(sessions.creates.single().third != savedOnly.ref)
    }

    @Test
    fun `opening a chat passes the session timestamp and running state to the sync`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        sessions.sessionInfo = sessions.sessionInfo.copy(updatedAt = 7)
        sessions.activeIds = setOf("s1")

        vm(sessions)
        advanceUntilIdle()

        assertEquals(Triple("s1", 7L, true), chat.messageSyncs.last())
    }

    @Test
    fun `the reload after a step ends fetches without the skip`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        vm(sessions)
        advanceUntilIdle()
        chat.messageSyncs.clear()

        events.flow.emit(ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded, at = 84))
        advanceUntilIdle()

        assertEquals(Triple("s1", null, null), chat.messageSyncs.last())
    }

    @Test
    fun `running counts show before the first read without exposing old commands`() = onScreenTest {
        val work = RunningWork(commands = listOf(RunningCommand("shell", "watch", "/repo", 1, "s1")))
        // What the session list last read, a moment ago.
        live.state("server").value = ServerSessionState(
            serverId = "server",
            sessions = mapOf("s1" to FakeSessions(model).sessionInfo),
            running = Tracked.Known(emptySet()),
            shells = mapOf("/repo" to Tracked.Known(work.commands, stale = true)),
            work = mapOf("s1" to work),
            runningAt = 40,
            shellsAt = mapOf("/repo" to 40L),
        )
        val vm = vm(serverId = "server")
        val initial = vm.state.value
        assertEquals(listOf(RunningChip(RunningGroup.Commands, 1)), initial.displayCounts.chips(true))
        assertTrue(initial.work.isEmpty)
        assertNull(initial.runningEntry(RunningGroup.Commands, "shell"))
        vm.onEvent(ChatEvent.Visible(true))
        runCurrent()
        assertTrue(vm.state.value.displayCounts.isEmpty)
        leave(vm)
    }

    /** Every chat a test opened, to take them off screen when it ends. */
    private val opened = mutableListOf<ChatViewModel>()

    /**
     * A test that puts a chat on screen, which starts its polling. The chats are taken off screen
     * and closed however the test ends: an assertion that fails then fails the test, instead of
     * leaving a loop that the test's clock runs for ever.
     */
    private fun onScreenTest(body: suspend TestScope.() -> Unit) = runTest(main.testDispatcher) {
        try {
            body()
        } finally {
            opened.forEach { chat ->
                chat.onEvent(ChatEvent.Visible(false))
                leave(chat)
            }
        }
    }

    private fun vm(
        sessions: FakeSessions = FakeSessions(model),
        sessionId: String = "s1",
        serverId: String = "",
        draftOnly: Boolean = false,
    ): ChatViewModel =
        ChatViewModel(
            sessionId, sessions, chat, catalog, events, settings, drafts, ImageMemory(), scroll, mcps, recents, vcs, shares, pins,
            mutes = mutes,
            clock = { 42 },
            btwMemory = btwMemory,
            serverId = serverId,
            recentChats = recentChats,
            live = live,
            unreadStore = unread,
            exportDispatcher = main.testDispatcher,
            searchDispatcher = main.testDispatcher,
            reviews = reviews,
            sourcesVisibility = sources,
            draftOnly = draftOnly,
        ).also { opened += it }

    private val web = ReplySource("https://a.dev/x", "X", "a.dev")
    private val gitHub = ReplySource("https://github.com/o/r", "o/r", "github.com")
    private val sources = io.github.beppe2880.opencodemobile.core.domain.InMemorySourcesVisibility()

    @Test
    fun `hiding the sources offers all chats for a moment and both can be undone`() = runTest(main.testDispatcher) {
        val vm = vm(FakeSessions(model))
        runCurrent()
        assertTrue(vm.state.value.lists(listOf(web)))
        vm.onEvent(ChatEvent.HideSources("row", offerMs = 1_000))
        runCurrent()
        assertFalse(vm.state.value.lists(listOf(web)))
        assertEquals(SourcesOffer("row", HiddenSources.ThisChat), vm.state.value.sourcesOffer)
        assertTrue(settings.settings.value.replySources)
        advanceTimeBy(1_100)
        assertNull(vm.state.value.sourcesOffer)
        assertEquals(mapOf("s1" to false), sources.chats.value)
        vm.onEvent(ChatEvent.ShowSources(true))
        runCurrent()
        assertTrue(vm.state.value.lists(listOf(web)))
        assertEquals(emptyMap<String, Boolean>(), sources.chats.value)

        vm.onEvent(ChatEvent.HideSources("row", offerMs = 1_000))
        vm.onEvent(ChatEvent.HideSourcesEverywhere(offerMs = 1_000))
        runCurrent()
        assertFalse(settings.settings.value.replySources)
        // The setting alone brings them back, here too.
        assertEquals(emptyMap<String, Boolean>(), sources.chats.value)
        assertFalse(vm.state.value.lists(listOf(web)))
        vm.onEvent(ChatEvent.UndoHideSources)
        runCurrent()
        assertTrue(settings.settings.value.replySources)
        assertTrue(vm.state.value.lists(listOf(web)))
    }

    @Test
    fun `choices left unused after hiding get shorter and then stop`() = runTest(main.testDispatcher) {
        val vm = vm(FakeSessions(model))
        runCurrent()
        val times = List(22) {
            val ms = vm.state.value.sourcesOfferMs
            vm.onEvent(ChatEvent.HideSources("row", ms))
            runCurrent()
            assertEquals(ms > 0, vm.state.value.sourcesOffer != null)
            advanceTimeBy(ms + 1)
            ms
        }
        assertEquals(List(10) { 5_000L } + List(5) { 3_000L } + List(5) { 2_000L } + List(2) { 0L }, times)

        // A time picked by hand stays, and what is used does not count.
        settings.update { it.copy(sourcesOfferTime = SourcesOfferTime.Short) }
        runCurrent()
        assertEquals(2_000L, vm.state.value.sourcesOfferMs)
        vm.onEvent(ChatEvent.HideSources("row", 2_000))
        vm.onEvent(ChatEvent.UndoHideSources)
        advanceTimeBy(3_000)
        assertEquals(20, sources.ignoredOffers.value)
    }

    @Test
    fun `hiding only GitHub links keeps the lists with other sites`() = runTest(main.testDispatcher) {
        val vm = vm(FakeSessions(model))
        runCurrent()
        vm.onEvent(ChatEvent.HideSources("row", offerMs = 1_000))
        vm.onEvent(ChatEvent.HideGitHubOnlySources(offerMs = 1_000))
        runCurrent()
        assertEquals(SourcesOffer("row", HiddenSources.GitHubOnly), vm.state.value.sourcesOffer)
        assertFalse(vm.state.value.lists(listOf(gitHub)))
        assertTrue(vm.state.value.lists(listOf(gitHub, web)))
        assertTrue(settings.settings.value.replySources)
        assertEquals(emptyMap<String, Boolean>(), sources.chats.value)
        vm.onEvent(ChatEvent.UndoHideSources)
        runCurrent()
        assertTrue(vm.state.value.lists(listOf(gitHub)))

        // The chat menu brings them back in one chat, whatever the setting.
        settings.update { it.copy(gitHubOnlySources = false) }
        runCurrent()
        vm.onEvent(ChatEvent.ShowSources(true))
        runCurrent()
        assertTrue(vm.state.value.lists(listOf(gitHub)))
        assertFalse(settings.settings.value.gitHubOnlySources)
        // Undo gives back what the chat had chosen.
        vm.onEvent(ChatEvent.HideSources("row", offerMs = 1_000))
        vm.onEvent(ChatEvent.UndoHideSources)
        runCurrent()
        assertTrue(vm.state.value.lists(listOf(gitHub)))
    }

    @Test
    fun `with the setting off one chat can still show its sources`() = runTest(main.testDispatcher) {
        settings.update { it.copy(replySources = false) }
        val vm = vm(FakeSessions(model))
        runCurrent()
        vm.onEvent(ChatEvent.ShowSources(true))
        runCurrent()
        assertTrue(vm.state.value.lists(listOf(web)))
        assertFalse(settings.settings.value.replySources)
    }

    /** The chat leaves the screen for good, as when navigation disposes it. */
    private fun leave(vm: ChatViewModel) = ViewModelStore().apply { put("chat", vm) }.clear()

    @Test
    fun `a cold chat shows the disk tail before the full stored transcript and sync`() = runTest(main.testDispatcher) {
        val transcript = longChat()
        chat.diskPreview = transcript.takeLast(6)
        chat.cachedGate = CompletableDeferred()
        val first = vm(FakeSessions(model))
        runCurrent()
        val preview = first.state.value.items
        assertTrue(preview.isNotEmpty())
        assertFalse(first.state.value.synced)
        assertTrue(chat.messageSyncs.isEmpty())
        chat.cachedGate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(first.state.value.items.size > preview.size)
        // The catalog can replace model IDs with display names in the footer.
        val finalRows = first.state.value.items.takeLast(preview.size)
        assertEquals(preview.map { it.key }, finalRows.map { it.key })
        assertEquals(preview.filterNot { it is ChatItem.Footer }, finalRows.filterNot { it is ChatItem.Footer })
        assertEquals(1, chat.messageSyncs.size)
        leave(first)
    }

    /** A stored conversation of four closed turns: more than a preview holds. */
    private fun longChat(): List<Message> = TranscriptFixture.closedTurns(4).also {
        chat.transcript = it
        chat.cached = it
    }

    /** Opens the chat, waits until it is whole and synced, leaves it; the rows it showed. */
    private fun TestScope.visit(sessions: FakeSessions = FakeSessions(model), sessionId: String = "s1", serverId: String = ""): List<ChatItem> {
        val vm = vm(sessions, sessionId, serverId)
        advanceUntilIdle()
        return vm.state.value.items.also { leave(vm) }
    }

    @Test
    fun `a chat opened again shows the rows it ended with while its stored transcript is read`() = runTest(main.testDispatcher) {
        val transcript = longChat()
        val rows = visit()
        chat.cachedGate = CompletableDeferred()
        val sessions = FakeSessions(model)

        val again = vm(sessions)

        // Before anything was read or asked.
        val shown = again.state.value.items
        assertTrue(shown.isNotEmpty() && shown.size < rows.size)
        assertEquals(rows.takeLast(shown.size), shown)
        val from = ArrayList<String>().also { ids -> shown.forEach { it.messageIds(ids) } }.toSet()
        assertTrue(from.size <= RecentChats.PREVIEW_MESSAGES)
        assertTrue(transcript.map { it.id }.containsAll(from))
        assertFalse(again.state.value.loading)
        assertFalse(again.state.value.synced)

        again.onEvent(ChatEvent.DraftChanged("typed meanwhile"))
        runCurrent()
        // The server is asked while the stored transcript is still being read.
        assertEquals(1, sessions.getCalls)
        assertEquals(shown, again.state.value.items)
        // The chat on screen holds no preview: it leaves a new one.
        assertEquals(0, recentChats.stats().previews)

        chat.cachedGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(rows, again.state.value.items)
        assertTrue(again.state.value.synced)
        assertEquals("typed meanwhile", again.state.value.draft)
        // One sync a visit: showing the last rows first asks the server nothing more.
        assertEquals(2, chat.messageSyncs.size)
    }

    @Test
    fun `an eleventh chat forgets the one opened longest ago`() = runTest(main.testDispatcher) {
        longChat()
        val ids = (1..RecentChats.MAX_CHATS + 1).map { "c$it" }
        val sessions = FakeSessions(model, titles = ids.associateWith { "Chat $it" })
        ids.forEach { visit(sessions, it) }
        assertEquals(RecentChats.MAX_CHATS, recentChats.stats().chats)
        assertEquals(RecentChats.MAX_CHATS, recentChats.stats().previews)
        assertTrue(recentChats.stats().messages <= RecentChats.MAX_CHATS * RecentChats.PREVIEW_MESSAGES)

        val second = vm(sessions, "c2")
        assertTrue(second.state.value.items.isNotEmpty())
        leave(second)
        // The first one was dropped when the eleventh opened: it opens from its stored transcript.
        val first = vm(sessions, "c1")
        assertTrue(first.state.value.items.isEmpty())
        assertTrue(first.state.value.loading)
        advanceUntilIdle()
        assertTrue(first.state.value.items.isNotEmpty())
        assertEquals(RecentChats.MAX_CHATS, recentChats.stats().chats)
    }

    @Test
    fun `a session known to have changed does not show the rows of its last visit`() = runTest(main.testDispatcher) {
        longChat()
        visit()
        val sessions = FakeSessions(model)
        sessions.sessionInfo = sessions.sessionInfo.copy(updatedAt = 9)

        val again = vm(sessions)

        assertTrue(again.state.value.items.isEmpty())
        assertTrue(again.state.value.loading)
    }

    @Test
    fun `prompts known to be undone elsewhere do not show from the last visit`() = runTest(main.testDispatcher) {
        val transcript = longChat()
        visit()
        val sessions = FakeSessions(model)
        sessions.sessionInfo = sessions.sessionInfo.copy(revertMessageId = transcript.last { it is Message.User }.id)

        assertTrue(vm(sessions).state.value.items.isEmpty())
    }

    @Test
    fun `prompts undone elsewhere leave as soon as the server says so and do not come back`() = runTest(main.testDispatcher) {
        val transcript = longChat()
        val rows = visit()
        val undone = transcript.last { it is Message.User }.id
        val kept = rows.takeWhile { it.key != undone }
        chat.cachedGate = CompletableDeferred()
        chat.gate = CompletableDeferred()
        val sessions = FakeSessions(model)
        val again = vm(sessions)
        val shown = again.state.value.items
        assertTrue(shown.any { it.key == undone })

        // The session list did not know: the server's answer does. What came before the prompt stays.
        sessions.sessionInfo = sessions.sessionInfo.copy(revertMessageId = undone)
        runCurrent()
        assertEquals(shown.takeWhile { it.key != undone }, again.state.value.items)
        assertTrue(again.state.value.items.isNotEmpty())
        assertFalse(again.state.value.loading)

        // The stored transcript still has the undone turn: it shows without it, before the server's transcript is in.
        chat.cachedGate!!.complete(Unit)
        runCurrent()
        assertFalse(again.state.value.synced)
        assertEquals(kept, again.state.value.items)
        assertTrue(again.state.value.canRedo)

        chat.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(kept, again.state.value.items)
        // With an undo staged it leaves nothing for the next visit.
        leave(again)
        assertEquals(0, recentChats.stats().previews)
    }

    @Test
    fun `a session the server reports changed keeps its last rows on screen but not for another visit`() = runTest(main.testDispatcher) {
        longChat()
        visit()
        chat.cachedGate = CompletableDeferred()
        val sessions = FakeSessions(model)
        val again = vm(sessions)
        val shown = again.state.value.items

        sessions.sessionInfo = sessions.sessionInfo.copy(updatedAt = 9)
        runCurrent()

        // No blank chat in between: the rows stay until the transcript replaces them.
        assertEquals(shown, again.state.value.items)
        assertFalse(again.state.value.loading)
        // Closed before that, they are not put back.
        leave(again)
        assertEquals(RecentChats.Stats(chats = 1, previews = 0, weight = 0, messages = 0, rows = 0), recentChats.stats())
    }

    @Test
    fun `a prompt sent while only the last rows show appears below them`() = runTest(main.testDispatcher) {
        longChat()
        val rows = visit()
        chat.cachedGate = CompletableDeferred()
        chat.promptGate = CompletableDeferred()
        val again = vm()
        val shown = again.state.value.items

        again.onEvent(ChatEvent.DraftChanged("one more"))
        again.onEvent(ChatEvent.Send)
        runCurrent()

        val withPrompt = again.state.value.items
        assertEquals(shown, withPrompt.dropLast(1))
        assertEquals("one more", (withPrompt.last() as ChatItem.User).text)
        assertTrue((withPrompt.last() as ChatItem.User).pending)

        // The stored transcript takes the place of the last rows; the prompt stays after it.
        chat.cachedGate!!.complete(Unit)
        runCurrent()
        assertEquals(rows, again.state.value.items.dropLast(1))
        assertEquals(withPrompt.last(), again.state.value.items.last())
        // Left now, the rows of the visit before are not its end anymore.
        leave(again)
        assertEquals(0, recentChats.stats().previews)
    }

    @Test
    fun `a chat left with a prompt sent over its last rows does not keep them`() = runTest(main.testDispatcher) {
        longChat()
        visit()
        chat.cachedGate = CompletableDeferred()
        chat.promptGate = CompletableDeferred()
        val again = vm()
        again.onEvent(ChatEvent.DraftChanged("one more"))
        again.onEvent(ChatEvent.Send)
        runCurrent()

        leave(again)

        assertEquals(0, recentChats.stats().previews)
    }

    @Test
    fun `a chat that is not settled leaves nothing for its next visit`() = runTest(main.testDispatcher) {
        longChat()
        // Running.
        val running = FakeSessions(model).apply { activeIds = setOf("s1") }
        visit(running)
        assertEquals(0, recentChats.stats().previews)

        // An undo staged.
        val undo = vm()
        advanceUntilIdle()
        events.flow.emit(ServerEvent.RevertChanged("s1", TranscriptFixture.id(4, 0)))
        runCurrent()
        leave(undo)
        assertEquals(0, recentChats.stats().previews)

        // A turn that ended, left before the server confirmed the transcript.
        val ended = vm()
        advanceUntilIdle()
        events.flow.emit(ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded, at = 84))
        runCurrent()
        leave(ended)
        assertEquals(0, recentChats.stats().previews)

        // A prompt still on its way.
        val sending = vm()
        advanceUntilIdle()
        chat.promptGate = CompletableDeferred()
        sending.onEvent(ChatEvent.DraftChanged("one more"))
        sending.onEvent(ChatEvent.Send)
        runCurrent()
        leave(sending)
        assertEquals(0, recentChats.stats().previews)

        // Settled again, it leaves its newest rows.
        chat.promptGate = null
        visit()
        assertEquals(1, recentChats.stats().previews)
    }

    @Test
    fun `the same session on another server is another chat`() = runTest(main.testDispatcher) {
        longChat()
        val first = vm(serverId = "a")
        advanceUntilIdle()
        val anchor = ScrollMemory.Anchor(first.state.value.items.last().key, 12)
        first.onEvent(ChatEvent.ScrollMoved(anchor))
        leave(first)

        val other = vm(serverId = "b")
        assertTrue(other.state.value.items.isEmpty())
        assertNull(other.state.value.savedScroll)
        leave(other)

        val again = vm(serverId = "a")
        assertTrue(again.state.value.items.isNotEmpty())
        assertEquals(anchor, again.state.value.savedScroll)
    }

    @Test
    fun `the rows of the last visit show only when the place being read is among them`() = runTest(main.testDispatcher) {
        longChat()
        val first = vm()
        advanceUntilIdle()
        val rows = first.state.value.items
        // Reading far back: the stored transcript has that row, the preview does not.
        first.onEvent(ChatEvent.ScrollMoved(ScrollMemory.Anchor(rows.first().key, 0)))
        leave(first)

        val far = vm()
        assertTrue(far.state.value.items.isEmpty())
        advanceUntilIdle()
        assertEquals(rows, far.state.value.items)
        // Reading near the end.
        far.onEvent(ChatEvent.ScrollMoved(ScrollMemory.Anchor(rows[rows.size - 2].key, 40)))
        leave(far)

        val near = vm()
        assertTrue(near.state.value.items.any { it.key == rows[rows.size - 2].key })
        assertEquals(ScrollMemory.Anchor(rows[rows.size - 2].key, 40), near.state.value.savedScroll)
    }

    @Test
    fun `rows built with other settings do not show`() = runTest(main.testDispatcher) {
        longChat()
        visit()
        settings.update { it.copy(showReasoning = !it.showReasoning) }

        assertTrue(vm().state.value.items.isEmpty())
    }

    @Test
    fun `without a transcript the rows of the last visit give way to the error`() = runTest(main.testDispatcher) {
        longChat()
        visit()
        // The stored transcript was evicted and the server cannot be reached.
        chat.cached = emptyList()
        chat.messagesResult = Result.failure(OpenCodeError.Unreachable("offline"))

        val again = vm()
        assertTrue(again.state.value.items.isNotEmpty())
        advanceUntilIdle()

        assertTrue(again.state.value.items.isEmpty())
        assertNotNull(again.state.value.error)
        // Left like this, it has nothing to show next time.
        leave(again)
        assertEquals(0, recentChats.stats().previews)
    }

    @Test
    fun `a chat left before its transcript was read keeps what it showed`() = runTest(main.testDispatcher) {
        longChat()
        visit()
        chat.cachedGate = CompletableDeferred()
        val again = vm()
        val shown = again.state.value.items
        runCurrent()

        leave(again)

        assertEquals(1, recentChats.stats().previews)
        assertEquals(shown, vm().state.value.items)
    }

    @Test
    fun `a step that starts while the stored transcript is read shows after it`() = runTest(main.testDispatcher) {
        chat.cached = listOf(Message.User("u0", 0, "from cache"))
        chat.cachedGate = CompletableDeferred()
        chat.gate = CompletableDeferred()
        val vm = vm()
        runCurrent()

        events.flow.emit(ServerEvent.StepStarted("s1", "a1", "build", model, 5))
        events.flow.emit(ServerEvent.TextStarted("s1", "a1", 0))
        events.flow.emit(ServerEvent.TextDelta("s1", "a1", 0, "live"))
        runCurrent()
        chat.cachedGate!!.complete(Unit)
        runCurrent()

        // The server has not answered yet: the stored prompt and the live answer are both there.
        assertFalse(vm.state.value.synced)
        assertEquals(listOf("u0", "a1/text-0"), vm.state.value.items.map { it.key })
    }

    @Test
    fun `mute toggles are shared with the session list`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SetMuted(true))
        runCurrent()
        assertEquals(setOf("s1"), mutes.muted.value)
        assertTrue(vm.state.value.muted)
        mutes.setMuted("s1", false)
        runCurrent()
        assertFalse(vm.state.value.muted)
    }

    @Test
    fun `menu new and fork reuse the existing behavior without consuming the draft`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("keep my draft"))
        vm.onEvent(ChatEvent.NewSession)
        vm.onEvent(ChatEvent.NewSession)
        advanceUntilIdle()
        assertEquals(1, sessions.creates.size)
        assertEquals("/repo", sessions.creates.single().first)
        assertNull(sessions.creates.single().second)
        assertEquals("keep my draft", vm.state.value.draft)
        vm.onEvent(ChatEvent.Fork())
        advanceUntilIdle()
        assertEquals(listOf("s1" to null), sessions.forks)
        assertEquals("keep my draft", vm.state.value.draft)
    }

    @Test
    fun `failed menu new preserves text typed while creating and can retry`() = runTest(main.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val sessions = FakeSessions(model).apply {
            createGate = gate
            createResult = Result.failure(OpenCodeError.Unreachable("offline"))
        }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("original draft"))
        vm.onEvent(ChatEvent.NewSession)
        runCurrent()
        assertTrue(vm.state.value.creatingSession)
        vm.onEvent(ChatEvent.DraftChanged("edited draft"))
        vm.onEvent(ChatEvent.NewSession)
        gate.complete(Unit)
        advanceUntilIdle()
        assertFalse(vm.state.value.creatingSession)
        assertEquals("edited draft", vm.state.value.draft)
        assertEquals(1, sessions.creates.size)
        vm.onEvent(ChatEvent.NewSession)
        advanceUntilIdle()
        assertEquals(2, sessions.creates.size)
    }

    @Test
    fun `menu undo and redo use the existing revert and restore paths`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.canUndo)
        assertFalse(vm.state.value.canRedo)
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        assertTrue(vm.state.value.canRedo)
        assertEquals(1, vm.state.value.revertedCount)
        assertEquals("hello", vm.state.value.draft)
        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertFalse(vm.state.value.canRedo)
        assertEquals(0, vm.state.value.revertedCount)
    }

    @Test
    fun `a visible chat reports the session idle as viewed once it loaded`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model, idleAt = 42)
        val vm = vm(sessions)
        vm.setChatVisible(true)
        advanceUntilIdle()

        assertEquals(listOf("s1" to 42L), sessions.viewed)
    }

    @Test
    fun `a hidden chat does not report the idle as viewed`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model, idleAt = 42)
        val vm = vm(sessions)
        vm.setChatVisible(false)
        advanceUntilIdle()
        assertTrue(sessions.viewed.isEmpty())

        vm.setChatVisible(true)
        advanceUntilIdle()

        assertEquals(listOf("s1" to 42L), sessions.viewed)
    }

    @Test
    fun `opening a chat clears a hand-set unread mark even at the same idle`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model, idleAt = 42)
        sessions.sessionInfo = sessions.sessionInfo.copy(viewedAt = 42)
        unread.setUnread("s1", true)
        val vm = vm(sessions)
        advanceUntilIdle()

        vm.setChatVisible(true)
        runCurrent()

        assertFalse("s1" in unread.unread())
        assertTrue(sessions.viewed.isEmpty())
    }

    @Test
    fun `a turn ending while the chat is visible reports the new idle`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model, idleAt = 42)
        val vm = vm(sessions)
        vm.setChatVisible(true)
        advanceUntilIdle()
        assertEquals(listOf("s1" to 42L), sessions.viewed)

        sessions.sessionInfo = sessions.sessionInfo.copy(idleAt = 84)
        events.flow.emit(ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded, at = 84))
        advanceUntilIdle()

        assertEquals(listOf("s1" to 42L, "s1" to 84L), sessions.viewed)
    }

    @Test
    fun `the menu pins and unpins the session and follows pins changed in the list`() = runTest(main.testDispatcher) {
        pins.setPinned("other", true)
        val vm = vm()
        advanceUntilIdle()
        assertFalse(vm.state.value.pinned)

        vm.onEvent(ChatEvent.SetPinned(true))
        assertTrue(vm.state.value.pinned)
        assertEquals(setOf("other", "s1"), pins.pinned())
        // A chat opened on a pinned session shows it at once.
        assertTrue(vm().state.value.pinned)

        vm.onEvent(ChatEvent.SetPinned(false))
        assertFalse(vm.state.value.pinned)
        assertEquals(setOf("other"), pins.pinned())

        // Pinned from the session list beside the chat.
        pins.setPinned("s1", true)
        advanceUntilIdle()
        assertTrue(vm.state.value.pinned)
    }

    @Test
    fun `content shared to this chat goes into the composer after the draft`() = runTest(main.testDispatcher) {
        val image = PromptAttachment("data:image/png;base64,AAAA", "shot.png", "image/png")
        val shared = SharedContent(text = "https://github.com/o/r/issues/1", attachments = listOf(image))
        drafts.save("s1", "half a thought")
        shares.pending.value = PendingShare(1, shared, sessionId = "s1", serverId = "srv")
        val vm = vm()
        advanceUntilIdle()

        assertEquals("half a thought\n\nhttps://github.com/o/r/issues/1", vm.state.value.draft)
        assertEquals(listOf(image), vm.state.value.attachments)
        assertEquals(null, shares.pending.value)
        // Nothing is sent until the user does.
        assertTrue(chat.prompts.isEmpty())

        // A share for another chat, arriving while this one is open, stays for that chat.
        shares.pending.value = PendingShare(2, SharedContent(text = "other"), sessionId = "s2", serverId = "srv")
        advanceUntilIdle()
        assertEquals("half a thought\n\nhttps://github.com/o/r/issues/1", vm.state.value.draft)
        assertNotNull(shares.pending.value)

        // One handed to this chat while it is open joins the composer too.
        shares.pending.value = PendingShare(3, SharedContent(text = "more"), sessionId = "s1", serverId = "srv")
        advanceUntilIdle()
        assertTrue(vm.state.value.draft.endsWith("\n\nmore"))
    }

    @Test
    fun `the header line shows folder, branch and changed files and follows step ends`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertEquals(VcsLine("repo", "main", 2), vm.state.value.vcs)
        assertTrue(vm.state.value.folderChanges)
        assertEquals(listOf("/repo"), vcs.branchRequests)

        vcs.files = listOf("a.kt")
        events.flow.emit(ServerEvent.StepEnded("s1", "m1", "stop", 0.0, TokenUsage(), 0))
        events.flow.emit(ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded))
        advanceUntilIdle()
        assertEquals(VcsLine("repo", "main", 1), vm.state.value.vcs)
        // Both events settle into one read.
        assertEquals(2, vcs.statusRequests)
    }

    @Test
    fun `Diff initially opens the folder changes which match the header count`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val diffs = listOf(
            FileDiff("a.kt", "modified", 1, 1, "@@ -1 +1 @@"),
            FileDiff("new.kt", "added", 2, 0, "@@ -0,0 +1,2 @@"),
            FileDiff("c.kt", "deleted", 0, 3, ""),
        )
        vcs.diffs = diffs
        vm.onEvent(ChatEvent.OpenChanges)
        advanceUntilIdle()
        assertEquals(ChangesPanel(ChangesScope.Folder, diffs, loading = false), vm.state.value.changes)
        assertEquals(listOf("/repo"), vcs.diffRequests)
        assertTrue(chat.changesRequests.isEmpty())
        assertEquals(3, vm.state.value.vcs?.files)

        // Session and turn scopes are unchanged.
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Session))
        advanceUntilIdle()
        assertEquals(listOf(ChangesScope.Session), chat.changesRequests)

        // A step reloads the open folder scope.
        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.Folder))
        advanceUntilIdle()
        events.flow.emit(ServerEvent.StepEnded("s1", "m1", "stop", 0.0, TokenUsage(), 0))
        advanceUntilIdle()
        assertEquals(3, vcs.diffRequests.size)
    }

    @Test
    fun `Diff uses the saved session scope instead of folder changes`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(headerOpens = ChangesScope.Session)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.OpenChanges)
        advanceUntilIdle()
        assertEquals(ChangesScope.Session, vm.state.value.changes?.scope)
        assertTrue(vcs.diffRequests.isEmpty())
    }

    @Test
    fun `branch switches of this project arrive from the event stream`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        events.flow.emit(ServerEvent.BranchChanged("/other", "feature"))
        advanceUntilIdle()
        assertEquals("main", vm.state.value.vcs?.branch)

        vcs.files = emptyList()
        events.flow.emit(ServerEvent.BranchChanged("/repo", "feature"))
        advanceUntilIdle()
        assertEquals(VcsLine("repo", "feature", 0), vm.state.value.vcs)
        assertEquals(1, vcs.branchRequests.size)
    }

    @Test
    fun `outside a repository only files the agent edited are counted and the session opens`() = runTest(main.testDispatcher) {
        vcs.branch = null
        val edit = Part.Tool(
            "c1", "edit", ToolStatus.Completed, "{}",
            diffs = listOf(FileDiff("a.kt", null, 1, 0, ""), FileDiff("b.kt", null, 1, 0, "")),
        )
        val again = Part.Tool("c2", "write", ToolStatus.Completed, "{}", diffs = listOf(FileDiff("a.kt", null, 1, 0, "")))
        val vm = vm()
        advanceUntilIdle()
        assertNull(vm.state.value.vcs)
        assertFalse(vm.state.value.folderChanges)
        assertEquals(0, vcs.statusRequests)

        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(edit, again), completedAt = 6)
        events.flow.emit(ServerEvent.StepEnded("s1", "a1", "stop", 0.0, TokenUsage(), 0))
        advanceUntilIdle()
        assertEquals(VcsLine("repo", null, 2, agentEdits = true), vm.state.value.vcs)
        assertEquals(0, vcs.statusRequests)

        vm.onEvent(ChatEvent.OpenChanges)
        advanceUntilIdle()
        // The server has no session diff outside a repository: the sheet lists the same files as the header.
        val changes = vm.state.value.changes!!
        assertEquals(ChangesScope.Session, changes.scope)
        assertTrue(changes.fromTranscript)
        assertEquals(listOf("a.kt" to 2, "b.kt" to 1), changes.files?.map { it.path to it.additions })
    }

    @Test
    fun `the header line content follows the setting`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(chatHeaderLine = ChatHeaderLine.Folder)
        val vm = vm()
        advanceUntilIdle()
        assertNull(vm.state.value.vcs)
        assertTrue(vcs.branchRequests.isEmpty())

        settings.settings.value = AppSettings(chatHeaderLine = ChatHeaderLine.BranchFiles)
        advanceUntilIdle()
        assertEquals(VcsLine(null, "main", 2), vm.state.value.vcs)

        settings.settings.value = AppSettings(chatHeaderLine = ChatHeaderLine.FolderBranchFiles)
        advanceUntilIdle()
        assertEquals(VcsLine("repo", "main", 2), vm.state.value.vcs)

        settings.settings.value = AppSettings(chatHeaderLine = ChatHeaderLine.Folder)
        advanceUntilIdle()
        assertNull(vm.state.value.vcs)
    }

    @Test
    fun `the changes button finds out whether the folder can be shown even without the header line`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(chatHeaderLine = ChatHeaderLine.Folder)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.OpenChanges)
        advanceUntilIdle()
        assertTrue(vm.state.value.folderChanges)
        assertEquals(ChangesScope.Folder, vm.state.value.changes?.scope)
        assertNull(vm.state.value.vcs)
        assertEquals(0, vcs.statusRequests)
    }

    @Test
    fun `the microphone follows the voice input setting`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.dictation)

        settings.settings.value = AppSettings(dictation = false)
        advanceUntilIdle()
        assertFalse(vm.state.value.dictation)
    }

    @Test
    fun `the draft is restored, kept while typing and cleared once sent`() = runTest(main.testDispatcher) {
        drafts.save("s1", "half a thought")
        val vm = vm()
        advanceUntilIdle()
        assertEquals("half a thought", vm.state.value.draft)

        vm.onEvent(ChatEvent.DraftChanged("half a thought, finished"))
        advanceUntilIdle()
        assertEquals("half a thought, finished", drafts.load("s1"))

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals("", drafts.load("s1"))
    }

    @Test
    fun `neighbors follow the session list order and swiping switches session`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(chatSwipe = ChatSwipe.SwitchChats)
        val sessions = FakeSessions(model, order = listOf("s0", "s1", "s2"), titles = mapOf("s0" to "Newer", "s2" to "Older"))
        val vm = vm(sessions)
        advanceUntilIdle()
        assertEquals(SessionPeek("s0", "Newer"), vm.state.value.previousSession)
        assertEquals(SessionPeek("s2", "Older"), vm.state.value.nextSession)

        vm.onEvent(ChatEvent.SwitchSession("s2"))
        assertEquals(ChatEffect.SwitchSession("s2"), vm.effect.first())

        // Opened outside the list (e.g. a subagent): nothing to swipe to.
        val alone = vm(FakeSessions(model, order = listOf("x")))
        assertNull(alone.state.value.previousSession)
        assertNull(alone.state.value.nextSession)
    }

    @Test
    fun `the swipe setting chooses between switching chats, the chat list drawer and nothing`() = runTest(main.testDispatcher) {
        // The chat list is the default.
        assertEquals(ChatSwipe.SessionDrawer, AppSettings().chatSwipe)
        settings.settings.value = AppSettings(chatSwipe = ChatSwipe.SwitchChats)
        val vm = vm(FakeSessions(model, order = listOf("s0", "s1", "s2")))
        advanceUntilIdle()
        assertEquals(ChatSwipe.SwitchChats, vm.state.value.swipe)
        val effects = mutableListOf<ChatEffect>()
        val collector = launch {
            vm.effect.collect { if (it is ChatEffect.SwitchSession) effects += it }
        }

        vm.onEvent(ChatEvent.SwitchSession("s2"))
        advanceUntilIdle()
        assertEquals(listOf<ChatEffect>(ChatEffect.SwitchSession("s2")), effects)

        // Changed in Settings while the chat is open: the drawer pulls the list, never switching session.
        effects.clear()
        settings.settings.value = AppSettings(chatSwipe = ChatSwipe.SessionDrawer)
        advanceUntilIdle()
        assertEquals(ChatSwipe.SessionDrawer, vm.state.value.swipe)
        vm.onEvent(ChatEvent.SwitchSession("s2"))
        advanceUntilIdle()
        assertTrue(effects.isEmpty())
        // A chat opened afterwards starts with the new choice.
        val later = vm(FakeSessions(model, order = listOf("s0", "s1", "s2")))
        advanceUntilIdle()
        assertEquals(ChatSwipe.SessionDrawer, later.state.value.swipe)

        // Off: nothing.
        settings.settings.value = AppSettings(chatSwipe = ChatSwipe.Off)
        advanceUntilIdle()
        assertEquals(ChatSwipe.Off, vm.state.value.swipe)
        vm.onEvent(ChatEvent.SwitchSession("s2"))
        advanceUntilIdle()
        assertTrue(effects.isEmpty())
        collector.cancel()
    }

    @Test
    fun `the swipe sensitivity follows the setting while the chat is open`() = runTest(main.testDispatcher) {
        assertEquals(SwipeSensitivity.Medium, AppSettings().swipeSensitivity)
        val vm = vm()
        advanceUntilIdle()
        assertEquals(SwipeSensitivity.Medium, vm.state.value.swipeSensitivity)

        settings.settings.value = AppSettings(swipeSensitivity = SwipeSensitivity.High)
        advanceUntilIdle()
        assertEquals(SwipeSensitivity.High, vm.state.value.swipeSensitivity)

        settings.settings.value = AppSettings(swipeSensitivity = SwipeSensitivity.Low)
        advanceUntilIdle()
        assertEquals(SwipeSensitivity.Low, vm.state.value.swipeSensitivity)
    }

    @Test
    fun `queued prompts show above the composer and can be sent now, edited or removed`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(
            QueuedPrompt("q1", "add tests", PromptDelivery.Queue, 1),
            QueuedPrompt("q2", "then lint", PromptDelivery.Queue, 2),
            QueuedPrompt("q3", "steering", PromptDelivery.Steer, 3),
        )
        val vm = vm()
        advanceUntilIdle()
        assertEquals(listOf("q1", "q2"), vm.state.value.queued.map { it.id })

        // The enqueued prompt is not repeated as a pending bubble in the transcript.
        events.flow.emit(ServerEvent.InboxEnqueued("s1", "q1", "add tests", 1))
        advanceUntilIdle()
        assertFalse(vm.state.value.items.any { it.key == "q1" })

        vm.onEvent(ChatEvent.SteerQueued("q1"))
        advanceUntilIdle()
        assertEquals(listOf("q1"), chat.steered)
        assertEquals(listOf("q2"), vm.state.value.queued.map { it.id })
        assertTrue(vm.state.value.items.any { it.key == "q1" })

        vm.onEvent(ChatEvent.DraftChanged("and docs"))
        vm.onEvent(ChatEvent.EditQueued("q2"))
        advanceUntilIdle()
        assertEquals(listOf("q2"), chat.cancelled)
        assertEquals("then lint\n\nand docs", vm.state.value.draft)
        assertTrue(vm.state.value.queued.isEmpty())
    }

    private fun ChatViewModel.users() = state.value.items.filterIsInstance<ChatItem.User>()

    @Test
    fun `a queued prompt opens its actions and can be steered from them`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(QueuedPrompt("q1", "add tests", PromptDelivery.Queue, 1))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.QueuedActionsFor("q1"))
        assertEquals(QueuedActions("q1", "add tests", steerable = true, aside = true), vm.state.value.queuedActions)

        vm.onEvent(ChatEvent.SteerQueued("q1"))
        advanceUntilIdle()
        assertEquals(listOf("q1"), chat.steered)
        assertNull(vm.state.value.queuedActions)
    }

    @Test
    fun `a steered prompt waiting in the transcript can be edited or removed but not steered again`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(
            QueuedPrompt("s2", "stop that", PromptDelivery.Steer, 20),
            QueuedPrompt("s3", "and this", PromptDelivery.Steer, 30),
        )
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.QueuedActionsFor("s2"))
        assertEquals(QueuedActions("s2", "stop that", steerable = false, aside = true), vm.state.value.queuedActions)
        vm.onEvent(ChatEvent.DraftChanged("typed"))
        vm.onEvent(ChatEvent.EditQueued("s2"))
        advanceUntilIdle()
        assertEquals(listOf("s2"), chat.cancelled)
        assertEquals("stop that\n\ntyped", vm.state.value.draft)
        assertNull(vm.state.value.queuedActions)
        assertEquals(listOf("u1", "s3"), vm.users().map { it.key })

        vm.onEvent(ChatEvent.RemoveQueued("s3"))
        advanceUntilIdle()
        assertEquals(listOf("s2", "s3"), chat.cancelled)
        assertEquals(listOf("u1"), vm.users().map { it.key })
    }

    @Test
    fun `prompts still being sent or already delivered open no actions`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        chat.promptGate = CompletableDeferred()
        vm.onEvent(ChatEvent.DraftChanged("look"))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        val sending = vm.users().last()
        assertTrue(sending.sending)

        vm.onEvent(ChatEvent.QueuedActionsFor(sending.key))
        assertNull(vm.state.value.queuedActions)
        vm.onEvent(ChatEvent.QueuedActionsFor("u1"))
        assertNull(vm.state.value.queuedActions)
        chat.promptGate!!.complete(Unit)
    }

    @Test
    fun `the actions close when the session takes the prompt meanwhile`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(QueuedPrompt("s2", "stop that", PromptDelivery.Steer, 20))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.QueuedActionsFor("s2"))
        assertNotNull(vm.state.value.queuedActions)

        chat.inbox = emptyList()
        events.flow.emit(ServerEvent.InboxDelivered("s1", "s2"))
        advanceUntilIdle()
        assertNull(vm.state.value.queuedActions)

        // Too late to act: nothing goes to the server.
        vm.onEvent(ChatEvent.AskQueuedAside("s2"))
        vm.onEvent(ChatEvent.RemoveQueued("s2"))
        advanceUntilIdle()
        assertTrue(chat.generations.isEmpty())
        assertTrue(chat.cancelled.isEmpty())
    }

    @Test
    fun `asking a queued prompt aside starts a side question then removes it from the inbox`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(QueuedPrompt("q1", "which file?", PromptDelivery.Queue, 1))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.QueuedActionsFor("q1"))

        vm.onEvent(ChatEvent.AskQueuedAside("q1"))
        advanceUntilIdle()
        assertTrue(chat.generations.single().endsWith("which file?"))
        assertEquals("A short answer", vm.state.value.btw!!.answer)
        assertEquals(listOf("q1"), chat.cancelled)
        assertTrue(vm.state.value.queued.isEmpty())
        assertNull(vm.state.value.queuedActions)
        assertTrue(chat.prompts.isEmpty())
    }

    @Test
    fun `a queued prompt stays queued when its side question cannot start`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(QueuedPrompt("q1", "which file?", PromptDelivery.Queue, 1))
        chat.generateGate = CompletableDeferred()
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/btw first question"))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        assertTrue(vm.state.value.btw!!.loading)

        vm.onEvent(ChatEvent.QueuedActionsFor("q1"))
        vm.onEvent(ChatEvent.AskQueuedAside("q1"))
        advanceUntilIdle()
        assertEquals(1, chat.generations.size)
        assertTrue(chat.cancelled.isEmpty())
        assertEquals(listOf("q1"), vm.state.value.queued.map { it.id })
        assertNull(vm.state.value.queuedActions)
        chat.generateGate!!.complete(Unit)
    }

    @Test
    fun `steered prompts waiting in the inbox show as pending when the chat opens`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(
            QueuedPrompt("s3", "later", PromptDelivery.Steer, 30),
            QueuedPrompt("q1", "queued", PromptDelivery.Queue, 10),
            QueuedPrompt("s2", "stop that", PromptDelivery.Steer, 20),
        )
        val vm = vm()
        advanceUntilIdle()

        assertEquals(listOf("u1", "s2", "s3"), vm.users().map { it.key })
        assertTrue(vm.users().drop(1).all { it.pending && !it.sending })
        assertEquals(listOf("q1"), vm.state.value.queued.map { it.id })

        // A reload while they still wait, and the live event arriving late, keep each once.
        events.flow.emit(ServerEvent.InboxEnqueued("s1", "s2", "stop that", 20))
        events.flow.emit(ServerEvent.StepEnded("s1", "a9", "stop", 0.0, TokenUsage(), 60))
        advanceUntilIdle()
        assertEquals(listOf("u1", "s2", "s3"), vm.users().map { it.key })

        // Delivered: the server's copy takes its place.
        chat.inbox = chat.inbox.filterNot { it.id == "s2" }
        chat.transcript += Message.User("s2", 20, "stop that")
        events.flow.emit(ServerEvent.InboxDelivered("s1", "s2"))
        advanceUntilIdle()
        assertEquals(listOf("u1", "s2", "s3"), vm.users().map { it.key })
        assertEquals(listOf(false, false, true), vm.users().map { it.pending })

        chat.inbox = chat.inbox.filterNot { it.id == "s3" }
        events.flow.emit(ServerEvent.InboxCancelled("s1", "s3"))
        events.flow.emit(ServerEvent.StepEnded("s1", "a9", "stop", 0.0, TokenUsage(), 60))
        advanceUntilIdle()
        assertEquals(listOf("u1", "s2"), vm.users().map { it.key })
        assertEquals(listOf("q1"), vm.state.value.queued.map { it.id })
    }

    @Test
    fun `a prompt moved between queue and steer elsewhere moves between the queue and the transcript`() = runTest(main.testDispatcher) {
        chat.inbox = listOf(QueuedPrompt("q1", "queued", PromptDelivery.Queue, 10))
        val vm = vm()
        advanceUntilIdle()
        assertEquals(listOf("u1"), vm.users().map { it.key })

        chat.inbox = listOf(QueuedPrompt("q1", "queued", PromptDelivery.Steer, 10))
        events.flow.emit(ServerEvent.InboxDeliveryChanged("s1", "q1", PromptDelivery.Steer))
        advanceUntilIdle()
        assertTrue(vm.state.value.queued.isEmpty())
        assertEquals(listOf("u1", "q1"), vm.users().map { it.key })
        assertTrue(vm.users().last().pending)

        chat.inbox = listOf(QueuedPrompt("q1", "queued", PromptDelivery.Queue, 10))
        events.flow.emit(ServerEvent.InboxDeliveryChanged("s1", "q1", PromptDelivery.Queue))
        advanceUntilIdle()
        assertEquals(listOf("q1"), vm.state.value.queued.map { it.id })
        assertEquals(listOf("u1"), vm.users().map { it.key })
    }

    @Test
    fun `a steered prompt sent from here shows once when the inbox is read before its event`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("look"))
        vm.onEvent(ChatEvent.Send)
        chat.inbox = listOf(QueuedPrompt("msg_9", "look", PromptDelivery.Steer, 50))
        // Another inbox change makes the chat read the inbox first.
        events.flow.emit(ServerEvent.InboxCancelled("s1", "other"))
        advanceUntilIdle()
        assertEquals(listOf("u1", "msg_9"), vm.users().map { it.key })

        events.flow.emit(ServerEvent.InboxEnqueued("s1", "msg_9", "look", 50))
        advanceUntilIdle()
        assertEquals(listOf("u1", "msg_9"), vm.users().map { it.key })
        assertTrue(vm.users().last().pending)
    }

    @Test
    fun `a bang draft runs in the shell instead of going to the agent`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("!"))
        assertTrue(vm.state.value.isShell)
        assertFalse(vm.state.value.canSend)

        vm.onEvent(ChatEvent.DraftChanged("!git status"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("git status"), chat.shells)
        assertTrue(chat.prompts.isEmpty())
        assertEquals("", vm.state.value.draft)

        // A failed command gives the draft back.
        chat.shellResult = Result.failure(OpenCodeError.Unreachable("offline"))
        vm.onEvent(ChatEvent.DraftChanged("!ls"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals("!ls", vm.state.value.draft)
    }

    @Test
    fun `the changes sheet loads the whole session first, then the chosen range`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(headerOpens = ChangesScope.Session)
        val edit = FileDiff("src/a.kt", "modified", 1, 1, "@@ -1 +1 @@\n-a\n+b")
        chat.changesByScope[ChangesScope.Session] = Result.success(listOf(edit))
        chat.changesByScope[ChangesScope.LastTurn] = Result.failure(OpenCodeError.Unreachable("offline"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.OpenChanges)
        advanceUntilIdle()
        assertEquals(ChangesPanel(ChangesScope.Session, files = listOf(edit), loading = false), vm.state.value.changes)

        vm.onEvent(ChatEvent.LoadChanges(ChangesScope.LastTurn))
        advanceUntilIdle()
        val failed = vm.state.value.changes!!
        assertNull(failed.files)
        assertTrue(failed.error != null)

        // A finished step may have edited files: the open sheet reloads its range.
        events.flow.emit(ServerEvent.StepEnded("s1", "m1", "stop", 0.0, TokenUsage(), 0))
        advanceUntilIdle()
        assertEquals(listOf(ChangesScope.Session, ChangesScope.LastTurn, ChangesScope.LastTurn), chat.changesRequests)

        vm.onEvent(ChatEvent.CloseChanges)
        assertNull(vm.state.value.changes)
    }

    @Test
    fun `loads session, transcript, catalog and permissions`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals("Title", state.title)
        assertEquals("plan", state.agent)
        assertEquals(ModelLabel("Claude Haiku", "Anthropic"), state.modelLabel)
        assertEquals(listOf("u1"), state.items.map { it.key })
        assertEquals(listOf("build", "plan", "review"), state.agents.map { it.id })
        assertEquals(1, state.permissions.size)
    }

    @Test
    fun `the cached transcript shows before the server sync completes`() = runTest(main.testDispatcher) {
        chat.cached = listOf(Message.User("u0", 0, "from cache"))
        chat.gate = CompletableDeferred()
        val vm = vm()
        runCurrent()

        assertFalse(vm.state.value.loading)
        assertEquals(listOf("u0"), vm.state.value.items.map { it.key })

        chat.gate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })
    }

    @Test
    fun `a prompt delivered from another client while the chat opens stays when the fetch is skipped`() = runTest(main.testDispatcher) {
        // The session and what runs were read before the prompt: the sync answers with the stored transcript.
        chat.cached = chat.transcript
        chat.gate = CompletableDeferred()
        val vm = vm()
        runCurrent()

        events.flow.emit(ServerEvent.InboxEnqueued("s1", "u2", "from the laptop", 50))
        events.flow.emit(ServerEvent.InboxDelivered("s1", "u2"))
        runCurrent()
        assertEquals(listOf("u1", "u2"), vm.users().map { it.key })

        chat.gate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.state.value.synced)
        assertEquals(listOf("u1", "u2"), vm.users().map { it.key })
        assertFalse(vm.users().last().pending)

        // The next reload has the prompt: it shows once, and a transcript without it is believed again.
        chat.transcript += Message.User("u2", 50, "from the laptop")
        events.flow.emit(ServerEvent.StepEnded("s1", "a9", "stop", 0.0, TokenUsage(), 60))
        advanceUntilIdle()
        assertEquals(listOf("u1", "u2"), vm.users().map { it.key })
        chat.transcript = chat.transcript.dropLast(1)
        events.flow.emit(ServerEvent.StepEnded("s1", "a9", "stop", 0.0, TokenUsage(), 70))
        advanceUntilIdle()
        assertEquals(listOf("u1"), vm.users().map { it.key })
    }

    @Test
    fun `a prompt delivered while the stored transcript is read stays`() = runTest(main.testDispatcher) {
        chat.cached = chat.transcript
        chat.cachedGate = CompletableDeferred()
        val vm = vm()
        runCurrent()

        events.flow.emit(ServerEvent.InboxEnqueued("s1", "u2", "from the laptop", 50))
        events.flow.emit(ServerEvent.InboxDelivered("s1", "u2"))
        chat.cachedGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("u1", "u2"), vm.users().map { it.key })
    }

    @Test
    fun `the header comes from the cached session before anything loads`() = runTest(main.testDispatcher) {
        chat.gate = CompletableDeferred()
        val vm = vm()

        assertEquals("Title", vm.state.value.title)
        assertEquals("/repo", vm.state.value.directory)
    }

    @Test
    fun `a confirmed first prompt reaches just its new session with both files`() = runTest(main.testDispatcher) {
        val files = listOf(PromptAttachment("data:,example", "example.txt"), PromptAttachment("data:,settings", "settings.txt"))
        val pending = FirstPrompt.Pending()
        pending.put("home", "s1", FirstPrompt("change theme", files, emptyList(), emptyList()))
        assertNull(pending.take("work", "s1"))
        assertNull(pending.take("home", "other"))
        vm().sendFirst(pending.take("home", "s1")!!)
        advanceUntilIdle()
        assertNull(pending.take("home", "s1"))
        assertEquals(listOf("change theme" to PromptDelivery.Steer), chat.prompts)
        assertEquals(files, chat.sentAttachments)
    }

    @Test
    fun `a first slash command uses the command endpoint before the catalog loads`() = runTest(main.testDispatcher) {
        val files = listOf(PromptAttachment("data:,settings", "settings.txt"))
        vm().sendFirst(FirstPrompt("/review the diff", files, emptyList(), listOf(Command("review"))))
        advanceUntilIdle()
        assertEquals(listOf("review" to "the diff"), chat.commands)
        assertEquals(files, chat.sentAttachments)
        assertTrue(chat.prompts.isEmpty())
    }

    @Test
    fun `a first command sent before the transcript loads shows once`() = runTest(main.testDispatcher) {
        chat.transcript = emptyList()
        val sync = CompletableDeferred<Unit>().also { chat.gate = it }
        val vm = vm()
        vm.sendFirst(FirstPrompt("/review the diff", emptyList(), emptyList(), listOf(Command("review"))))
        runCurrent()
        // The server stores the command's own text, never what was typed.
        events.flow.emit(ServerEvent.InboxEnqueued("s1", "msg_1", "You are a reviewer. Input: the diff", 50))
        events.flow.emit(ServerEvent.InboxDelivered("s1", "msg_1"))
        runCurrent()
        chat.transcript = listOf(Message.User("msg_1", 50, "You are a reviewer. Input: the diff"))
        sync.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("msg_1"), vm.state.value.items.filterIsInstance<ChatItem.User>().map { it.key })
    }

    @Test
    fun `a first prompt the server never got waits in the box of the new chat with its files`() = runTest(main.testDispatcher) {
        val files = listOf(PromptAttachment("data:,settings", "settings.txt"))
        chat.promptResult = Result.failure(OpenCodeError.Unreachable("slow"))
        val vm = vm()
        vm.sendFirst(FirstPrompt("change theme", files, emptyList(), emptyList()))
        advanceUntilIdle()
        assertEquals("change theme", vm.state.value.draft)
        assertEquals(files, vm.state.value.attachments)
        assertEquals("change theme", drafts.load("s1"))
    }

    @Test
    fun `the box of a draft empties while its chat starts and gets everything back when it fails`() = runTest(main.testDispatcher) {
        val vm = vm(sessionId = "", draftOnly = true)
        val file = PromptAttachment("data:,a", "a.txt")
        vm.prepareDraft("/srv", emptyList(), prefill = "", starting = false)
        vm.onEvent(ChatEvent.DraftChanged("no costs"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(file)))

        vm.prepareDraft("/srv", emptyList(), prefill = "", starting = true)
        assertEquals("" to emptyList<PromptAttachment>(), vm.state.value.let { it.draft to it.attachments })
        vm.onEvent(ChatEvent.DraftChanged("and bigger text"))

        vm.prepareDraft("/srv", emptyList(), prefill = "no costs", starting = false)
        assertEquals("no costs\n\nand bigger text" to listOf(file), vm.state.value.let { it.draft to it.attachments })
        advanceUntilIdle()
        assertEquals("", drafts.load(""))
    }

    @Test
    fun `a prefill never replaces what was typed in a draft`() = runTest(main.testDispatcher) {
        val vm = vm(sessionId = "", draftOnly = true)
        vm.prepareDraft("/srv", emptyList(), prefill = "dark", starting = false)
        assertEquals("dark", vm.state.value.draft)
        vm.onEvent(ChatEvent.DraftChanged("darker"))
        vm.prepareDraft("/srv", emptyList(), prefill = "", starting = false)
        vm.prepareDraft("/srv", emptyList(), prefill = "Make the chat more compact", starting = false)
        assertEquals("darker", vm.state.value.draft)
    }

    @Test
    fun `two first prompts waiting for their chats are both kept`() {
        val pending = FirstPrompt.Pending()
        listOf("s1", "s2").forEach { pending.put("home", it, FirstPrompt(it, emptyList(), emptyList(), emptyList())) }
        assertEquals(listOf("s1", "s2"), listOf("s1", "s2").map { pending.take("home", it)?.text })
    }

    @Test
    fun `slash suggestions list builtins and server commands, and known commands run as commands`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("/"))
        assertEquals(
            listOf("new", "btw", "undo", "redo", "compact", "fork", "mcps", "connect", "review"),
            vm.state.value.suggestions.map {
                (it as Suggestion.Slash).name
            },
        )
        vm.onEvent(ChatEvent.PickSuggestion(vm.state.value.suggestions.last()))
        assertEquals("/review ", vm.state.value.draft)

        vm.onEvent(ChatEvent.DraftChanged("/review the diff"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("review" to "the diff"), chat.commands)
        assertTrue(chat.prompts.isEmpty())

        // Unknown commands are sent as plain prompts.
        vm.onEvent(ChatEvent.DraftChanged("/nope x"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("/nope x" to PromptDelivery.Steer), chat.prompts)
    }

    @Test
    fun `connect opens locally and never sends a prompt or server command`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/connect"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(ChatEffect.OpenProviders, vm.effect.first())
        assertTrue(chat.prompts.isEmpty())
        assertTrue(chat.commands.isEmpty())
    }

    @Test
    fun `picking an at-mention completes the path and attaches the file`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("look at @comp"))
        advanceUntilIdle()
        assertEquals(Triple("/repo", "comp", 20), catalog.lastFileSearch)
        assertEquals(listOf(Suggestion.File("src/Composer.kt")), vm.state.value.suggestions)

        vm.onEvent(ChatEvent.PickSuggestion(Suggestion.File("src/Composer.kt")))
        assertEquals("look at @src/Composer.kt ", vm.state.value.draft)
        assertEquals(
            listOf(PromptAttachment("file:///repo/src/Composer.kt", "src/Composer.kt", mention = "@src/Composer.kt")),
            vm.state.value.attachments,
        )
        assertTrue(vm.state.value.suggestions.isEmpty())

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals("@src/Composer.kt", chat.sentAttachments.single().mention)
        assertTrue(vm.state.value.attachments.isEmpty())
    }

    @Test
    fun `the at menu offers agents skills and sessions of the folder and sends them as references`() = runTest(main.testDispatcher) {
        val other = Session("s2", null, "p", "Fix login bug", "/repo", null, model, 0.0, TokenUsage(), null, 0, 5, null)
        val child = Session("s3", "s2", "p", "Subtask", "/repo", null, model, 0.0, TokenUsage(), null, 0, 6, null)
        val vm = vm(FakeSessions(model, others = listOf(other, child)))
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("ask @"))
        advanceUntilIdle()
        val keys = vm.state.value.suggestions.map { it.key }
        assertTrue(keys.toString(), keys.containsAll(listOf("agent:explore", "agent:plan", "skill:pdf", "session:s2")))
        // Primary agents are picked in the agent picker; the open chat and subagent sessions are not offered.
        assertTrue(keys.toString(), keys.none { it == "agent:build" || it == "session:s1" || it == "session:s3" })

        vm.onEvent(ChatEvent.MentionFilterChanged(MentionKind.Session))
        advanceUntilIdle()
        assertEquals(MentionKind.Session, vm.state.value.mentionMenu?.filter)
        assertEquals(listOf("session:s2"), vm.state.value.suggestions.map { it.key })
        vm.onEvent(ChatEvent.PickSuggestion(vm.state.value.suggestions.single()))
        assertEquals("ask @Fix login bug ", vm.state.value.draft)
        assertNull(vm.state.value.mentionMenu)

        vm.onEvent(ChatEvent.DraftChanged("ask @Fix login bug and @expl"))
        advanceUntilIdle()
        assertEquals("agent:explore", vm.state.value.suggestions.first().key)
        vm.onEvent(ChatEvent.PickSuggestion(vm.state.value.suggestions.first()))
        assertEquals("ask @Fix login bug and @explore ", vm.state.value.draft)
        assertEquals(
            listOf(PromptReference.Session("s2", "Fix login bug", "@Fix login bug"), PromptReference.Agent("explore", "@explore")),
            vm.state.value.references,
        )

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf<PromptReference>(PromptReference.Agent("explore", "@explore")), chat.sentReferences)
        assertEquals(
            "ask @Fix login bug and @explore\n\n${ReferenceText.HEADER}\n- session \"Fix login bug\" (s2)",
            chat.prompts.last().first,
        )
        assertTrue(vm.state.value.references.isEmpty())

        // Picked choices come first next time, in this folder only.
        vm.onEvent(ChatEvent.DraftChanged("@"))
        advanceUntilIdle()
        assertEquals(listOf("agent:explore", "session:s2"), vm.state.value.suggestions.filter { it.recent }.map { it.key })
    }

    @Test
    fun `deleting the at text of a reference drops it before sending`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("use @pd"))
        advanceUntilIdle()
        vm.onEvent(ChatEvent.PickSuggestion(Suggestion.Skill("pdf", "pdf", null)))
        assertEquals(listOf<PromptReference>(PromptReference.Skill("pdf", "pdf", "@pdf")), vm.state.value.references)

        vm.onEvent(ChatEvent.DraftChanged("use it"))
        assertTrue(vm.state.value.references.isEmpty())
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals("use it", chat.prompts.last().first)
        assertTrue(chat.sentReferences.isEmpty())
    }

    @Test
    fun `a server that refuses agent references gets them as text and the user is told`() = runTest(main.testDispatcher) {
        chat.refuseReferences = true
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("ask @expl"))
        advanceUntilIdle()
        vm.onEvent(ChatEvent.PickSuggestion(Suggestion.Agent("explore", null)))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        assertEquals("ask @explore\n\n${ReferenceText.HEADER}\n- agent \"explore\"", chat.prompts.single().first)
        assertTrue(chat.sentReferences.isEmpty())
        assertFalse(vm.state.value.nativeReferences)
        assertEquals(ChatEffect.PromptSent, vm.effect.first())
        assertEquals(ChatEffect.ShowMessage(UiText.Resource(Res.string.mentions_sent_as_text)), vm.effect.first())
        // The pending copy shows what was sent, so it is matched when the server confirms it.
        assertEquals(chat.prompts.single().first, vm.state.value.items.filterIsInstance<ChatItem.User>().last().text)
    }

    @Test
    fun `uploads alone can be sent and count on the pending prompt`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AA==", "shot.png", "image/png")

        vm.onEvent(ChatEvent.AddAttachments(listOf(photo, photo)))
        assertEquals(listOf(photo), vm.state.value.uploads)
        assertTrue(vm.state.value.canSend)
        vm.onEvent(ChatEvent.Send)

        assertEquals(1, vm.state.value.items.filterIsInstance<ChatItem.User>().last().attachments)
        advanceUntilIdle()
        assertEquals(listOf(photo), chat.sentAttachments)
    }

    @Test
    fun `adding more than five uploads keeps the first five and says so`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photos = (1..6).map { PromptAttachment("data:image/png;base64,AA==$it", "shot$it.png", "image/png") }

        vm.onEvent(ChatEvent.AddAttachments(photos))

        assertEquals(photos.take(5), vm.state.value.uploads)
        assertEquals(
            ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachments_limit, listOf(5))),
            vm.effect.first(),
        )
    }

    @Test
    fun `the upload cap never drops mentions`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val note = PromptAttachment("data:text/plain;base64,QQ==", "note.txt", "text/plain", mention = "note.txt")
        val photos = (1..6).map { PromptAttachment("data:image/png;base64,AA==$it", "shot$it.png", "image/png") }

        vm.onEvent(ChatEvent.AddAttachments(listOf(note) + photos))

        assertEquals(listOf(note) + photos.take(5), vm.state.value.attachments)
        assertTrue(vm.state.value.uploads.none { it.mention != null })
    }

    @Test
    fun `a failed read shows the attachment error and keeps the readable files`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AA==", "shot.png", "image/png")

        vm.onEvent(ChatEvent.ReadAttachments(listOf(null, photo).toReadResult()))

        assertEquals(listOf(photo), vm.state.value.uploads)
        assertEquals(
            ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_failed)),
            vm.effect.first(),
        )
    }

    @Test
    fun `a file the model cannot read is named and not attached`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Unsupported("backup.zip")).toPickResult()))

        assertTrue(vm.state.value.uploads.isEmpty())
        assertEquals(
            ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_unsupported, listOf("backup.zip"))),
            vm.effect.first(),
        )
    }

    @Test
    fun `a web archive is attached as its page and says so`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val page = PromptAttachment("data:text/html;base64,QQ==", "trip.html", "text/html")

        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Ready(page, pageOnlyOf = "trip.mht")).toPickResult()))

        assertEquals(listOf(page), vm.state.value.uploads)
        assertEquals(
            ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_attachment_page_only, listOf("trip.mht"))),
            vm.effect.first(),
        )
    }

    @Test
    fun `a paste without an image says the clipboard holds none`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.ReadAttachments(AttachmentReadResult.NoImage))

        assertTrue(vm.state.value.uploads.isEmpty())
        assertEquals(
            ChatEffect.ShowMessage(UiText.Resource(Res.string.chat_paste_no_image)),
            vm.effect.first(),
        )
    }

    @Test
    fun `revert hides the prompt and what follows, restores its text, and can be undone`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.Revert("u1"))
        advanceUntilIdle()
        assertEquals(listOf("u1"), chat.reverts)
        assertEquals("hello", vm.state.value.draft)
        assertTrue(vm.state.value.items.isEmpty())
        assertEquals(1, vm.state.value.revertedCount)

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })
        assertEquals(0, vm.state.value.revertedCount)
    }

    @Test
    fun `restore after undo empties the message box and the draft`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        assertEquals("hello", drafts.load("s1"))

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals("", vm.state.value.draft)
        assertEquals("", drafts.load("s1"))
    }

    @Test
    fun `restore brings back the text undo replaced`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("half written"))
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        assertEquals("hello", vm.state.value.draft)

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals("half written", vm.state.value.draft)
    }

    @Test
    fun `restore keeps what was written after undo`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("hello, but shorter"))

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals("hello, but shorter", vm.state.value.draft)
        assertEquals("hello, but shorter", drafts.load("s1"))
    }

    @Test
    fun `restore after several undos goes back to before the first`() = runTest(main.testDispatcher) {
        val photo = ImageAttachment("photo.png", "image/png", "data:image/png;base64,AA==")
        chat.transcript = listOf(
            Message.User("msg_01", 1, "first"),
            Message.Assistant("msg_02", 2, "build", model, emptyList(), completedAt = 3),
            Message.User("msg_03", 4, "second", images = listOf(photo)),
            Message.Assistant("msg_04", 5, "build", model, emptyList(), completedAt = 6),
        )
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("half written"))
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        assertEquals("second", vm.state.value.draft)
        assertEquals(listOf("photo.png"), vm.state.value.attachments.map { it.name })
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        assertEquals("first", vm.state.value.draft)

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals("half written", vm.state.value.draft)
        assertTrue(vm.state.value.attachments.isEmpty())
    }

    @Test
    fun `restore removes the images undo put back and keeps the others`() = runTest(main.testDispatcher) {
        val photo = ImageAttachment("photo.png", "image/png", "data:image/png;base64,AA==")
        chat.transcript = listOf(Message.User("u1", 1, "hello", images = listOf(photo)))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        val mine = PromptAttachment("data:image/png;base64,BB==", "mine.png", "image/png")
        vm.onEvent(ChatEvent.AddAttachments(listOf(mine)))
        assertEquals(listOf("photo.png", "mine.png"), vm.state.value.attachments.map { it.name })

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals("", vm.state.value.draft)
        assertEquals(listOf("mine.png"), vm.state.value.attachments.map { it.name })
    }

    @Test
    fun `restore in a chat opened again removes the prompt kept as its draft`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val first = vm(sessions)
        advanceUntilIdle()
        first.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        leave(first)
        sessions.sessionInfo = sessions.sessionInfo.copy(revertMessageId = "u1")

        val again = vm(sessions)
        advanceUntilIdle()
        assertEquals("hello", again.state.value.draft)
        again.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals("", again.state.value.draft)
        assertEquals("", drafts.load("s1"))
    }

    @Test
    fun `a restore the server refuses leaves the undone prompt in the message box`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        chat.clearRevertResult = Result.failure(OpenCodeError.Unreachable("offline"))

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        assertEquals("hello", vm.state.value.draft)
        assertEquals(1, vm.state.value.revertedCount)
    }

    @Test
    fun `by default undo focuses the message box with the restored prompt`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.openKeyboardAfterUndo)
        val effects = effectsOf(vm)

        vm.onEvent(ChatEvent.Revert("u1"))
        advanceUntilIdle()
        assertEquals("hello", vm.state.value.draft)
        assertEquals(1, vm.state.value.composerFocus)
        assertFalse(ChatEffect.HideKeyboard in effects)

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        assertEquals(2, vm.state.value.composerFocus)
    }

    @Test
    fun `with the setting off undo restores the prompt and keeps the keyboard closed`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(openKeyboardAfterUndo = false)
        val vm = vm()
        advanceUntilIdle()
        assertFalse(vm.state.value.openKeyboardAfterUndo)
        val effects = effectsOf(vm)

        vm.onEvent(ChatEvent.Revert("u1"))
        advanceUntilIdle()
        assertEquals("hello", vm.state.value.draft)
        assertEquals(1, vm.state.value.revertedCount)
        assertEquals(0, vm.state.value.composerFocus)
        assertEquals(listOf<ChatEffect>(ChatEffect.HideKeyboard), effects)

        vm.onEvent(ChatEvent.RestoreRevert)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Undo)
        advanceUntilIdle()
        assertEquals("hello", vm.state.value.draft)
        assertEquals(0, vm.state.value.composerFocus)
        assertEquals(listOf<ChatEffect>(ChatEffect.HideKeyboard, ChatEffect.HideKeyboard), effects)
    }

    @Test
    fun `with the setting off quoting still opens the keyboard`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(openKeyboardAfterUndo = false)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Quote("part"))
        assertEquals(1, vm.state.value.composerFocus)
    }

    @Test
    fun `fork copies the history before the prompt and opens it with the prompt as draft`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()

        vm.onEvent(ChatEvent.Fork("u1"))
        advanceUntilIdle()
        assertEquals(listOf("s1" to "u1"), sessions.forks)
        assertEquals("hello", drafts.load("s2"))
        assertEquals(ChatEffect.OpenSession("s2"), vm.effect.first())
        // The original chat is untouched.
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })
        assertEquals("", vm.state.value.draft)
        assertFalse(vm.state.value.forking)
    }

    @Test
    fun `slash fork copies the whole session and opens it`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("/fork"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf<Pair<String, String?>>("s1" to null), sessions.forks)
        assertEquals(ChatEffect.OpenSession("s2"), vm.effect.first())
        assertEquals("", drafts.load("s2"))
        assertTrue(chat.prompts.isEmpty())
        assertEquals("", vm.state.value.draft)
    }

    @Test
    fun `slash new creates in the same directory with the last used model and no copied history`() = runTest(main.testDispatcher) {
        val sonnet = ModelRef("sonnet", "anthropic")
        recents.models += sonnet
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.AddAttachments(listOf(PromptAttachment("data:image/png;base64,AA==", "photo.png", "image/png"))))

        vm.onEvent(ChatEvent.DraftChanged("/new"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        // The agent stays the server's choice.
        assertEquals(listOf(Triple("/repo", null, sonnet)), sessions.creates)
        assertEquals(ChatEffect.OpenSession("s-new"), vm.effect.first())
        assertTrue(sessions.forks.isEmpty())
        assertTrue(chat.prompts.isEmpty())
        assertTrue(chat.commands.isEmpty())
        assertTrue(chat.stops.isEmpty())
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })
        assertEquals(1, vm.state.value.attachments.size)
        assertEquals("", drafts.load("s-new"))
        assertEquals("", vm.state.value.draft)
        assertFalse(vm.state.value.creatingSession)
    }

    @Test
    fun `slash new picks the model like the new session sheet`() = runTest(main.testDispatcher) {
        val sonnet = ModelRef("sonnet", "anthropic")
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()
        fun new(): ModelRef? {
            vm.onEvent(ChatEvent.DraftChanged("/new"))
            vm.onEvent(ChatEvent.Send)
            advanceUntilIdle()
            return sessions.creates.last().third
        }

        // Nothing used on this device yet: the model of the latest session.
        assertEquals(model, new())
        // The model configured on the server comes before the last used one, when it is available.
        catalog.configured = Result.success(sonnet)
        assertEquals(sonnet, new())
        catalog.configured = Result.success(ModelRef("gone", "openai"))
        assertEquals(model, new())
        // A config that cannot be read only skips its step.
        catalog.configured = Result.failure(OpenCodeError.Unreachable("down"))
        assertEquals(model, new())
    }

    @Test
    fun `slash new leaves the model to the server with the server default setting`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(newChatModel = NewChatModel.ServerDefault)
        recents.models += model
        catalog.configured = Result.success(ModelRef("sonnet", "anthropic"))
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("/new"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        assertEquals(listOf(Triple("/repo", null, null)), sessions.creates)
        assertEquals(ChatEffect.OpenSession("s-new"), vm.effect.first())
    }

    @Test
    fun `picking new creates once while pending and does not send a prompt`() = runTest(main.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val sessions = FakeSessions(model).apply { createGate = gate }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/ne"))
        val suggestion = vm.state.value.suggestions.single()
        vm.onEvent(ChatEvent.PickSuggestion(suggestion))
        runCurrent()
        assertTrue(vm.state.value.creatingSession)
        assertFalse(vm.state.value.canSend)

        vm.onEvent(ChatEvent.PickSuggestion(suggestion))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        assertEquals(1, sessions.creates.size)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(ChatEffect.OpenSession("s-new"), vm.effect.first())
        assertFalse(vm.state.value.creatingSession)
        assertTrue(chat.prompts.isEmpty())
    }

    @Test
    fun `failed new keeps the original chat and restores the command for retry`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply { createResult = Result.failure(OpenCodeError.Unreachable("down")) }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/new"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        assertTrue(vm.effect.first() is ChatEffect.ShowMessage)
        assertEquals("/new", vm.state.value.draft)
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })
        assertFalse(vm.state.value.creatingSession)
        assertTrue(vm.state.value.canSend)
        assertTrue(chat.prompts.isEmpty())
    }

    @Test
    fun `failed new does not overwrite text typed while creating`() = runTest(main.testDispatcher) {
        val gate = CompletableDeferred<Unit>()
        val sessions = FakeSessions(model).apply {
            createGate = gate
            createResult = Result.failure(OpenCodeError.Unreachable("down"))
        }
        val vm = vm(sessions)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/new"))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        vm.onEvent(ChatEvent.DraftChanged("keep this"))
        gate.complete(Unit)
        advanceUntilIdle()

        assertTrue(vm.effect.first() is ChatEffect.ShowMessage)
        assertEquals("keep this", vm.state.value.draft)
        assertFalse(vm.state.value.creatingSession)
    }

    @Test
    fun `a failed fork keeps the chat and reports the error`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply { forkResult = Result.failure(OpenCodeError.Unreachable("down")) }
        val vm = vm(sessions)
        advanceUntilIdle()

        vm.onEvent(ChatEvent.Fork("u1"))
        advanceUntilIdle()
        assertTrue(vm.effect.first() is ChatEffect.ShowMessage)
        assertEquals("", drafts.load("s2"))
        assertFalse(vm.state.value.forking)
    }

    @Test
    fun `undo finds the previous prompt on the server when a long turn pushed it out of the loaded history`() = runTest(main.testDispatcher) {
        // Only the newest page is loaded: the photo prompt and the agent's long previous turn.
        chat.transcript = listOf(
            Message.Assistant("msg_02", 2, "build", model, emptyList(), completedAt = 3),
            Message.User("msg_04", 4, "", images = listOf(ImageAttachment("photo.png", "image/png", "data:image/png;base64,AA=="))),
            Message.Assistant("msg_05", 5, "build", model, emptyList(), completedAt = 6),
        )
        chat.serverPrompts = listOf(Message.User("msg_04", 4, ""), Message.User("msg_01", 1, "add the settings"))
        val vm = vm()
        advanceUntilIdle()

        // The first undo hides the photo prompt and puts the photo back in the composer.
        vm.onEvent(ChatEvent.DraftChanged("/undo"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("msg_04"), chat.reverts)
        assertEquals(listOf("photo.png"), vm.state.value.attachments.map { it.name })

        // The second one reverts a prompt that is not loaded: everything loaded is hidden.
        vm.onEvent(ChatEvent.DraftChanged("/undo"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("msg_04", "msg_01"), chat.reverts)
        assertEquals("add the settings", vm.state.value.draft)
        assertTrue(vm.state.value.items.isEmpty())
    }

    @Test
    fun `tapping the undo and redo suggestions runs them at once`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("/un"))
        vm.onEvent(ChatEvent.PickSuggestion(vm.state.value.suggestions.single()))
        advanceUntilIdle()
        assertEquals(listOf("u1"), chat.reverts)
        assertEquals(1, vm.state.value.revertedCount)
        assertEquals("hello", vm.state.value.draft)
        assertTrue(vm.state.value.suggestions.isEmpty())

        vm.onEvent(ChatEvent.DraftChanged("/re"))
        vm.onEvent(ChatEvent.PickSuggestion(Suggestion.Slash("redo", null)))
        advanceUntilIdle()
        assertEquals(0, vm.state.value.revertedCount)
        assertEquals("", vm.state.value.draft)
    }

    @Test
    fun `slash undo reverts the last prompt and a new prompt commits the revert`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.DraftChanged("/undo"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("u1"), chat.reverts)

        vm.onEvent(ChatEvent.DraftChanged("hello again"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(1, chat.commits)
        assertEquals(0, vm.state.value.revertedCount)
    }

    @Test
    fun `forms start from defaults and submit only when required fields are answered`() = runTest(main.testDispatcher) {
        chat.forms = listOf(
            Form(
                id = "f1",
                sessionId = "s1",
                title = "Which storage?",
                fields = listOf(
                    FormField.Text("choice", required = true, options = listOf(FormOption("room", "Room"), FormOption("file", "File"))),
                    FormField.Toggle("tests", default = true),
                    FormField.Text("why", conditions = listOf(FormCondition("choice", equals = true, value = FormAnswer.Text("file")))),
                ),
                presetAnswers = mapOf("source" to FormAnswer.Text("mobile")),
            ),
        )
        val vm = vm()
        advanceUntilIdle()
        assertEquals(mapOf("source" to FormAnswer.Text("mobile"), "tests" to FormAnswer.Bool(true)), vm.state.value.formAnswers)

        vm.onEvent(ChatEvent.SubmitForm)
        advanceUntilIdle()
        assertTrue(chat.formReplies.isEmpty())

        vm.onEvent(ChatEvent.FormAnswerChanged("choice", FormAnswer.Text("room")))
        vm.onEvent(ChatEvent.FormAnswerChanged("why", FormAnswer.Text("hidden, not sent")))
        vm.onEvent(ChatEvent.SubmitForm)
        advanceUntilIdle()

        assertEquals(
            listOf("f1" to mapOf("source" to FormAnswer.Text("mobile"), "choice" to FormAnswer.Text("room"), "tests" to FormAnswer.Bool(true))),
            chat.formReplies,
        )
        assertTrue(vm.state.value.forms.isEmpty())
    }

    @Test
    fun `a question with optional options is not sent until one is picked`() = runTest(main.testDispatcher) {
        chat.forms = listOf(
            Form("f1", "s1", "Which layout?", listOf(FormField.Text("layout", options = listOf(FormOption("planted", "Planted"))))),
        )
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.SubmitForm)
        advanceUntilIdle()
        assertTrue(chat.formReplies.isEmpty())

        vm.onEvent(ChatEvent.FormAnswerChanged("layout", FormAnswer.Text("planted")))
        vm.onEvent(ChatEvent.SubmitForm)
        advanceUntilIdle()
        assertEquals(listOf("f1" to mapOf<String, FormAnswer>("layout" to FormAnswer.Text("planted"))), chat.formReplies)
    }

    @Test
    fun `collapsing a question keeps its answers and tells the server nothing`() = runTest(main.testDispatcher) {
        chat.forms = listOf(Form("f1", "s1", "Which storage?", listOf(FormField.Text("choice", required = true))))
        val vm = vm()
        advanceUntilIdle()
        assertFalse(vm.state.value.isFormCollapsed(vm.state.value.forms.single().id))

        vm.onEvent(ChatEvent.FormAnswerChanged("choice", FormAnswer.Text("room")))
        vm.onEvent(ChatEvent.CollapseForm(vm.state.value.forms.single().id, true))
        events.flow.emit(ServerEvent.FormsChanged("s1"))
        advanceUntilIdle()

        assertTrue(vm.state.value.isFormCollapsed(vm.state.value.forms.single().id))
        assertEquals(mapOf("choice" to FormAnswer.Text("room")), vm.state.value.formAnswers)
        assertEquals("f1", vm.state.value.forms.single().id)
        assertTrue(chat.formReplies.isEmpty())

        vm.onEvent(ChatEvent.CollapseForm(vm.state.value.forms.single().id, false))
        assertFalse(vm.state.value.isFormCollapsed(vm.state.value.forms.single().id))
        assertEquals(mapOf("choice" to FormAnswer.Text("room")), vm.state.value.formAnswers)
    }

    @Test
    fun `collapsing a permission request never replies to it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertFalse(vm.state.value.isPermissionCollapsed("p1"))

        vm.onEvent(ChatEvent.CollapsePermission("p1", true))
        events.flow.emit(ServerEvent.PermissionChanged("s1"))
        advanceUntilIdle()

        assertTrue(vm.state.value.isPermissionCollapsed("p1"))
        assertEquals("p1", vm.state.value.permissions.single().id)
        assertTrue(chat.replies.isEmpty())

        vm.onEvent(ChatEvent.CollapsePermission("p1", false))
        assertFalse(vm.state.value.isPermissionCollapsed("p1"))
        assertTrue(chat.replies.isEmpty())
    }

    @Test
    fun `permission requests start collapsed when the setting says so, each folding on its own`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(permissionsCollapsed = true)
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.isPermissionCollapsed("p1"))
        assertTrue(vm.state.value.isPermissionCollapsed("p2"))

        vm.onEvent(ChatEvent.CollapsePermission("p1", false))
        assertFalse(vm.state.value.isPermissionCollapsed("p1"))
        assertTrue(vm.state.value.isPermissionCollapsed("p2"))
    }

    @Test
    fun `each new question starts collapsed or open as the setting says`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(questionsCollapsed = true)
        chat.forms = listOf(Form("f1", "s1", "First?", listOf(FormField.Toggle("ok"))))
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.isFormCollapsed(vm.state.value.forms.single().id))

        vm.onEvent(ChatEvent.CollapseForm(vm.state.value.forms.single().id, false))
        settings.settings.value = AppSettings(questionsCollapsed = false)
        chat.forms = listOf(Form("f2", "s1", "Second?", listOf(FormField.Toggle("ok"))))
        events.flow.emit(ServerEvent.FormsChanged("s1"))
        advanceUntilIdle()
        assertFalse(vm.state.value.isFormCollapsed(vm.state.value.forms.single().id))

        // Folding one question does not fold the next one.
        vm.onEvent(ChatEvent.CollapseForm(vm.state.value.forms.single().id, true))
        chat.forms = listOf(Form("f3", "s1", "Third?", listOf(FormField.Toggle("ok"))))
        events.flow.emit(ServerEvent.FormsChanged("s1"))
        advanceUntilIdle()
        assertFalse(vm.state.value.isFormCollapsed(vm.state.value.forms.single().id))
        assertEquals("f3", vm.state.value.forms.single().id)
    }

    @Test
    fun `form events refresh the pending questions`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        chat.forms = listOf(Form("f2", "s1", "Continue?", listOf(FormField.Toggle("ok"))))

        events.flow.emit(ServerEvent.FormsChanged("s1"))
        advanceUntilIdle()

        assertEquals("f2", vm.state.value.forms.single().id)
    }

    @Test
    fun `older history loads one page at a time when asked, until it is complete`() = runTest(main.testDispatcher) {
        chat.olderPages += listOf(Message.User("u-1", -1, "older"))
        chat.olderPages += listOf(Message.User("u-3", -3, "oldest"), Message.User("u-2", -2, "old"))
        val vm = vm()
        advanceUntilIdle()
        // Nothing older is fetched until the user scrolls up.
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })

        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertEquals(listOf("u-1", "u1"), vm.state.value.items.map { it.key })

        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertEquals(listOf("u-3", "u-2", "u-1", "u1"), vm.state.value.items.map { it.key })
        assertTrue(vm.state.value.hasOlder)

        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertFalse(vm.state.value.hasOlder)
        assertFalse(vm.state.value.loadingOlder)
    }

    @Test
    fun `older history loaded beyond the cache stays shown when the transcript reloads`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 1, "one"), Message.User("u2", 2, "two"))
        chat.olderPages += listOf(Message.User("u0", 0, "zero"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()

        // The capped cache dropped u1 when u3 arrived; what is already shown is kept.
        chat.transcript = listOf(Message.User("u2", 2, "two"), Message.User("u3", 3, "three"))
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()

        assertEquals(listOf("u0", "u1", "u2", "u3"), vm.state.value.items.map { it.key })
        assertTrue(vm.state.value.hasOlder)
    }

    @Test
    fun `a failed older page offers a retry and keeps the history open`() = runTest(main.testDispatcher) {
        chat.olderResult = Result.failure(OpenCodeError.Unreachable("offline"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertTrue(vm.state.value.olderFailed)
        assertTrue(vm.state.value.hasOlder)

        chat.olderResult = null
        chat.olderPages += listOf(Message.User("u0", -1, "older"))
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertFalse(vm.state.value.olderFailed)
        assertEquals(listOf("u0", "u1"), vm.state.value.items.map { it.key })
    }

    @Test
    fun `older history continues the cached transcript while the sync is still running`() = runTest(main.testDispatcher) {
        chat.cached = listOf(Message.User("u1", 1, "one"))
        chat.olderPages += listOf(Message.User("u0", 0, "zero"))
        chat.gate = CompletableDeferred()
        val vm = vm()
        runCurrent()

        vm.onEvent(ChatEvent.LoadOlder)
        runCurrent()
        assertFalse(vm.state.value.synced)
        assertFalse(vm.state.value.loadingOlder)
        assertEquals(listOf("u0", "u1"), vm.state.value.items.map { it.key })

        chat.gate!!.complete(Unit)
        advanceUntilIdle()
        // The synced transcript starts at u1: the page loaded before it stays.
        assertEquals(listOf("u0", "u1"), vm.state.value.items.map { it.key })
    }

    @Test
    fun `nothing older is asked for before anything is shown`() = runTest(main.testDispatcher) {
        chat.olderPages += listOf(Message.User("u0", 0, "zero"))
        chat.gate = CompletableDeferred()
        val vm = vm()
        runCurrent()

        vm.onEvent(ChatEvent.LoadOlder)
        runCurrent()
        assertEquals(1, chat.olderPages.size)
        assertFalse(vm.state.value.loadingOlder)
        chat.gate!!.complete(Unit)
    }

    @Test
    fun `a page asked twice while it loads is requested once`() = runTest(main.testDispatcher) {
        chat.olderPages += listOf(Message.User("u0", 0, "zero"))
        chat.olderPages += listOf(Message.User("u-1", -1, "older"))
        chat.olderGate = CompletableDeferred()
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.LoadOlder)
        vm.onEvent(ChatEvent.LoadOlder)
        runCurrent()
        assertTrue(vm.state.value.loadingOlder)
        chat.olderGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("u0", "u1"), vm.state.value.items.map { it.key })
        assertEquals(1, chat.olderPages.size)
    }

    @Test
    fun `history the cache ended before the sync is open again once the sync is in`() = runTest(main.testDispatcher) {
        chat.cached = listOf(Message.User("u1", 1, "one"))
        chat.gate = CompletableDeferred()
        val vm = vm()
        runCurrent()
        vm.onEvent(ChatEvent.LoadOlder)
        runCurrent()
        assertFalse(vm.state.value.hasOlder)

        // The sync may have started the cache over from the newest page, with a cursor before it.
        chat.gate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.state.value.hasOlder)
    }

    @Test
    fun `leading tool groups wait for the older page that can extend them`() = runTest(main.testDispatcher) {
        val step = Message.Assistant(
            id = "a2",
            createdAt = 2,
            agent = "build",
            model = model,
            completedAt = 3,
            parts = listOf(Part.Tool("c2", "read", ToolStatus.Completed, "{}")),
        )
        chat.transcript = listOf(step, Message.User("u3", 3, "next"))
        chat.olderPages += listOf(Message.User("u0", 0, "start"), readTool())
        val vm = vm()
        advanceUntilIdle()
        assertEquals("u3", vm.state.value.items.first().key)

        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        // The older step joined the group, which now takes the key of its first tool.
        val group = vm.state.value.items.filterIsInstance<ChatItem.Tools>().single()
        assertEquals("tools-a1/c1", group.key)
        assertEquals(listOf("c1", "c2"), group.tools.map { it.callId })
        assertEquals(listOf("u0", "tools-a1/c1"), vm.state.value.items.take(2).map { it.key })

        // The history is complete: nothing is held back any more.
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertFalse(vm.state.value.hasOlder)
    }

    @Test
    fun `a complete history shows its leading tool group`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(readTool(), Message.User("u3", 3, "next"))
        val vm = vm()
        advanceUntilIdle()
        assertEquals("u3", vm.state.value.items.first().key)

        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertFalse(vm.state.value.hasOlder)
        assertEquals("tools-a1/c1", vm.state.value.items.first().key)
    }

    @Test
    fun `images the cache dropped are fetched once for the thumbnails and the preview`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(
            Message.User(
                "u1", 0, "look", attachments = 2,
                images = listOf(ImageAttachment("a.png", "image/png", "data:image/png;base64,AAAA"), ImageAttachment("b.png", "image/png", null)),
            ),
        )
        chat.images = Result.success(listOf("data:image/png;base64,AAAA", "data:image/png;base64,BBBB"))
        val vm = vm()
        advanceUntilIdle()

        val user = vm.state.value.items.single() as ChatItem.User
        assertEquals(listOf("data:image/png;base64,AAAA", "data:image/png;base64,BBBB"), user.images.map { it.dataUri })
        assertEquals(listOf("u1"), chat.imageRequests)

        vm.onEvent(ChatEvent.OpenImage("u1", 1))
        assertEquals(
            ImagePreview(
                listOf(
                    PreviewImage("a.png", "data:image/png;base64,AAAA", messageId = "u1"),
                    PreviewImage("b.png", "data:image/png;base64,BBBB", messageId = "u1"),
                ),
                index = 1,
            ),
            vm.state.value.preview,
        )
        vm.onEvent(ChatEvent.ClosePreview)
        assertEquals(null, vm.state.value.preview)
        assertEquals(listOf("u1"), chat.imageRequests)
    }

    @Test
    fun `an image that cannot be fetched shows the failure`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "look", attachments = 1, images = listOf(ImageAttachment("b.png", "image/png", null))))
        chat.images = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.OpenImage("u1", 0))
        assertEquals(ImagePreview(listOf(PreviewImage("b.png", null, messageId = "u1"))), vm.state.value.preview)
        advanceUntilIdle()

        assertEquals(ImagePreview(listOf(PreviewImage("b.png", null, failed = true, messageId = "u1"))), vm.state.value.preview)
    }

    private fun readTool(vararg files: ToolFile) = Message.Assistant(
        id = "a1",
        createdAt = 1,
        agent = "build",
        model = model,
        completedAt = 3,
        parts = listOf(Part.Tool("c1", "read", ToolStatus.Completed, "{}", output = "Image read successfully", files = files.toList())),
    )

    @Test
    fun `tool images the cache dropped are fetched once when their card asks`() = runTest(main.testDispatcher) {
        val stored = ToolFile("data:image/png;base64,", "image/png", "shot.png")
        chat.transcript = listOf(Message.User("u1", 0, "look"), readTool(stored))
        chat.toolFiles = Result.success(listOf("data:image/png;base64,AAAA"))
        val vm = vm()
        advanceUntilIdle()

        val before = vm.state.value.items.filterIsInstance<ChatItem.Tools>().single().media.single()
        assertEquals(stored, before.file)
        // Nothing is fetched until a card is on screen.
        assertEquals(emptyList<String>(), chat.toolFileRequests)

        vm.onEvent(ChatEvent.LoadToolMedia("a1", "c1"))
        vm.onEvent(ChatEvent.LoadToolMedia("a1", "c1"))
        advanceUntilIdle()

        assertEquals(listOf("a1/c1"), chat.toolFileRequests)
        val after = vm.state.value.items.filterIsInstance<ChatItem.Tools>().single().media.single()
        assertEquals("data:image/png;base64,AAAA", after.file.uri)
        assertTrue(after.fetchKey in vm.state.value.toolMediaLoaded)

        vm.onEvent(ChatEvent.OpenToolImage("a1", "c1", 0))
        assertEquals(ImagePreview(listOf(PreviewImage("shot.png", "data:image/png;base64,AAAA", messageId = "a1"))), vm.state.value.preview)
        assertEquals(listOf("a1/c1"), chat.toolFileRequests)
    }

    @Test
    fun `a tool image that cannot be fetched is marked loaded and its preview fails`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "look"), readTool(ToolFile("data:image/png;base64,", "image/png", "shot.png")))
        chat.toolFiles = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.LoadToolMedia("a1", "c1"))
        advanceUntilIdle()
        val media = vm.state.value.items.filterIsInstance<ChatItem.Tools>().single().media.single()
        assertFalse(media.file.hasInlinePayload)
        assertTrue(media.fetchKey in vm.state.value.toolMediaLoaded)

        vm.onEvent(ChatEvent.OpenToolImage("a1", "c1", 0))
        advanceUntilIdle()
        assertEquals(ImagePreview(listOf(PreviewImage("shot.png", null, failed = true, messageId = "a1"))), vm.state.value.preview)
    }

    @Test
    fun `an inline tool image opens without a request`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "look"), readTool(ToolFile("data:image/png;base64,AAAA", "image/png", "/repo/shot.png")))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.OpenToolImage("a1", "c1", 0))
        assertEquals(ImagePreview(listOf(PreviewImage("shot.png", "data:image/png;base64,AAAA", messageId = "a1"))), vm.state.value.preview)
        assertEquals(emptyList<String>(), chat.toolFileRequests)
    }

    @Test
    fun `a prompt's images open together and missing ones are fetched once as pages show`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(
            Message.User(
                "u1", 0, "look", attachments = 3,
                images = listOf(
                    ImageAttachment("a.png", "image/png", "data:image/png;base64,AAAA"),
                    ImageAttachment("b.png", "image/png", null),
                    ImageAttachment("c.png", "image/png", null),
                ),
            ),
        )
        // The thumbnails' fetch fails, so the viewer fetches again.
        chat.images = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()
        chat.images = Result.success(listOf("data:image/png;base64,AAAA", "data:image/png;base64,BBBB", "data:image/png;base64,CCCC"))
        val before = chat.imageRequests.size

        vm.onEvent(ChatEvent.OpenImage("u1", 0))
        advanceUntilIdle()
        // The opened image is here: nothing is fetched until a missing one shows.
        assertEquals(before, chat.imageRequests.size)
        assertEquals(listOf("a.png", "b.png", "c.png"), vm.state.value.preview!!.images.map { it.name })
        assertEquals(0, vm.state.value.preview!!.index)

        vm.onEvent(ChatEvent.PreviewPage(1))
        vm.onEvent(ChatEvent.PreviewPage(2))
        advanceUntilIdle()

        assertEquals(before + 1, chat.imageRequests.size)
        val preview = vm.state.value.preview!!
        assertEquals(2, preview.index)
        assertEquals(
            listOf("data:image/png;base64,AAAA", "data:image/png;base64,BBBB", "data:image/png;base64,CCCC"),
            preview.images.map { it.dataUri },
        )
    }

    @Test
    fun `the images of one tool group open together across tool calls`() = runTest(main.testDispatcher) {
        val first = Part.Tool(
            "c1", "read", ToolStatus.Completed, "{}", output = "Image read successfully",
            files = listOf(ToolFile("data:image/png;base64,", "image/png", "one.png")),
        )
        val second = Part.Tool(
            "c2", "read", ToolStatus.Completed, "{}", output = "Image read successfully",
            files = listOf(
                ToolFile("data:image/png;base64,BBBB", "image/png", "two.png"),
                ToolFile("data:text/plain;base64,QQ==", "text/plain", "notes.txt"),
            ),
        )
        chat.transcript = listOf(
            Message.User("u1", 0, "look"),
            Message.Assistant(id = "a1", createdAt = 1, agent = "build", model = model, completedAt = 3, parts = listOf(first, second)),
        )
        chat.toolFiles = Result.success(listOf("data:image/png;base64,AAAA"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.OpenToolImage("a1", "c2", 0))
        val opened = vm.state.value.preview!!
        // The text file is not an image: only the two images, opened at the second.
        assertEquals(listOf("one.png", "two.png"), opened.images.map { it.name })
        assertEquals(1, opened.index)
        assertEquals(emptyList<String>(), chat.toolFileRequests)

        vm.onEvent(ChatEvent.PreviewPage(0))
        advanceUntilIdle()

        assertEquals(listOf("a1/c1"), chat.toolFileRequests)
        assertEquals(listOf("data:image/png;base64,AAAA", "data:image/png;base64,BBBB"), vm.state.value.preview!!.images.map { it.dataUri })
    }

    @Test
    fun `images are selected across messages in the transcript and shared in order`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(
            Message.User(
                "u1", 0, "look", attachments = 2,
                images = listOf(ImageAttachment("a.png", "image/png", "data:image/png;base64,AAAA"), ImageAttachment("b.png", "image/png", null)),
            ),
            readTool(ToolFile("data:image/png;base64,", "image/png", "shot.png")),
        )
        chat.images = Result.success(listOf("data:image/png;base64,AAAA", "data:image/png;base64,BBBB"))
        chat.toolFiles = Result.success(listOf("data:image/png;base64,CCCC"))
        val vm = vm()
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        backgroundScope.launch { vm.effect.collect { effects += it } }
        runCurrent()
        val tool = ChatImageRef.Tool("a1", "c1", 0)

        vm.onEvent(ChatEvent.SelectImage(tool))
        assertEquals(setOf<ChatImageRef>(tool), vm.state.value.imageSelection)
        assertEquals(null, vm.state.value.preview)
        vm.onEvent(ChatEvent.ToggleImage(ChatImageRef.Prompt("u1", 1)))
        vm.onEvent(ChatEvent.SelectMessageImages("u1", true))
        assertEquals(3, vm.state.value.imageSelection!!.size)
        vm.onEvent(ChatEvent.ToggleImage(ChatImageRef.Prompt("u1", 0)))

        // Full screen: every selectable image, at the one selected last, sharing the selection.
        vm.onEvent(ChatEvent.ViewSelectedImages)
        val viewer = vm.state.value.preview!!
        assertEquals(listOf(ChatImageRef.Prompt("u1", 0), ChatImageRef.Prompt("u1", 1), tool), viewer.selectable)
        assertEquals(listOf("a.png", "b.png", "shot.png"), viewer.images.map { it.name })
        assertEquals(1, viewer.index)
        vm.onEvent(ChatEvent.ClosePreview)
        assertEquals(2, vm.state.value.imageSelection!!.size)

        vm.onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Share))
        advanceUntilIdle()
        runCurrent()
        val export = effects.filterIsInstance<ChatEffect.ExportImages>().single()
        assertEquals(ImageExportMode.Share, export.mode)
        // Transcript order, the tool's payload fetched because the cache dropped it.
        assertEquals(listOf("data:image/png;base64,BBBB", "data:image/png;base64,CCCC"), export.images.map { it.dataUri })
        assertEquals(listOf("b.png", "shot.png"), export.images.map { it.name })
        assertTrue(vm.state.value.exportingImages)

        vm.onEvent(ChatEvent.ImagesExported(ok = true))
        assertEquals(null, vm.state.value.imageSelection)
        assertFalse(vm.state.value.exportingImages)
    }

    @Test
    fun `viewer select all keeps the same images when more history arrives`() = runTest(main.testDispatcher) {
        val image = ImageAttachment("sample.png", "image/png", "data:image/png;base64,AAAA")
        chat.transcript = listOf(Message.User("latest", 1, "latest", attachments = 2, images = listOf(image, image)))
        chat.olderPages += listOf(Message.User("older", 0, "older", attachments = 1, images = listOf(image)))
        val vm = vm()
        advanceUntilIdle()

        val first = ChatImageRef.Prompt("latest", 0)
        val second = ChatImageRef.Prompt("latest", 1)
        vm.onEvent(ChatEvent.SelectImage(first))
        vm.onEvent(ChatEvent.ViewSelectedImages)
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()

        assertEquals(3, selectableImages(vm.state.value.items).size)
        vm.onEvent(ChatEvent.SelectAllImages(true))
        assertEquals(setOf(first, second), vm.state.value.imageSelection)
        assertEquals(listOf(first, second), vm.state.value.preview!!.selectable)

        vm.onEvent(ChatEvent.ClosePreview)
        vm.onEvent(ChatEvent.SelectAllImages(true))
        assertEquals(setOf(first, second), vm.state.value.imageSelection)
        vm.onEvent(ChatEvent.SelectMessageImages("latest", false))
        vm.onEvent(ChatEvent.SelectMessageImages("latest", true))
        assertEquals(setOf(first, second), vm.state.value.imageSelection)
        vm.onEvent(ChatEvent.SelectMessageImages("older", true))
        assertEquals(setOf(first, second, ChatImageRef.Prompt("older", 0)), vm.state.value.imageSelection)
        vm.onEvent(ChatEvent.SelectMessageImages("latest", false))
        assertEquals(setOf(ChatImageRef.Prompt("older", 0)), vm.state.value.imageSelection)
    }

    @Test
    fun `images that cannot be loaded are left out of a share with a message`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(
            Message.User("u1", 0, "look", attachments = 1, images = listOf(ImageAttachment("a.png", "image/png", "data:image/png;base64,AAAA"))),
            readTool(ToolFile("data:image/png;base64,", "image/png", "shot.png")),
        )
        chat.toolFiles = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        backgroundScope.launch { vm.effect.collect { effects += it } }
        runCurrent()

        vm.onEvent(ChatEvent.SelectImage(ChatImageRef.Prompt("u1", 0)))
        vm.onEvent(ChatEvent.SelectMessageImages("a1", true))
        // Copy needs exactly one image.
        vm.onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Copy))
        advanceUntilIdle()
        runCurrent()
        assertTrue(effects.isEmpty())

        vm.onEvent(ChatEvent.ExportSelectedImages(ImageExportMode.Share))
        advanceUntilIdle()
        runCurrent()
        assertEquals(listOf("data:image/png;base64,AAAA"), effects.filterIsInstance<ChatEffect.ExportImages>().single().images.map { it.dataUri })
        assertTrue(effects.last() is ChatEffect.ShowMessage)

        vm.onEvent(ChatEvent.ImagesExported(ok = false))
        assertEquals(2, vm.state.value.imageSelection!!.size)
        vm.onEvent(ChatEvent.SelectMessageImages("u1", false))
        vm.onEvent(ChatEvent.SelectMessageImages("a1", false))
        assertEquals(emptySet<ChatImageRef>(), vm.state.value.imageSelection)
        vm.onEvent(ChatEvent.ExitImageSelection)
        assertEquals(null, vm.state.value.imageSelection)
    }

    @Test
    fun `the composer's images open together at the tapped one`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val a = PromptAttachment("data:image/png;base64,AAAA", "a.png", "image/png")
        val note = PromptAttachment("data:text/plain;base64,QQ==", "note.txt", "text/plain")
        val b = PromptAttachment("data:image/png;base64,BBBB", "b.png", "image/png")
        vm.onEvent(ChatEvent.AddAttachments(listOf(a, note, b)))

        vm.onEvent(ChatEvent.PreviewAttachment(note.uri))
        assertNull(vm.state.value.attachmentPreview)
        vm.onEvent(ChatEvent.PreviewAttachment(b.uri))

        assertEquals(b.uri, vm.state.value.attachmentPreview)
        vm.onEvent(ChatEvent.CloseAttachmentPreview)
        assertNull(vm.state.value.attachmentPreview)
    }

    @Test
    fun `an edited picked image replaces the original in its quality and adds its marker notes to the caption`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val first = picked(optimized = 10)
        val second = picked(optimized = 20)
        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(first), PickedFile.Image(second)).toPickResult()))
        val optimized = first.attachment(ImageQuality.Optimized).uri
        vm.onEvent(ChatEvent.AttachmentQuality(optimized, ImageQuality.Compressed))
        val compressed = first.attachment(ImageQuality.Compressed).uri
        vm.onEvent(ChatEvent.CaptionAttachment(compressed, "Please fix"))

        vm.onEvent(ChatEvent.EditAttachment(compressed))
        // The editor starts from the original quality, not the compressed one.
        val request = vm.state.value.imageEditor!!
        assertEquals(compressed, request.attachment.uri)
        assertEquals(1, request.firstMarker)
        assertSame(first.variant(ImageQuality.Original), request.source)

        val edited = picked(original = 31, optimized = 21, compressed = 11)
        vm.onEvent(ChatEvent.SaveEditedImage(compressed, edited, markers = 2, notes = "1. One\n2. Two"))

        assertNull(vm.state.value.imageEditor)
        val replaced = edited.attachment(ImageQuality.Compressed, "Please fix\n1. One\n2. Two")
        assertEquals(listOf(replaced, second.attachment(ImageQuality.Optimized)), vm.state.value.pickedImages)
        assertEquals(ComposerImage(edited, ImageQuality.Compressed, markers = 2), vm.state.value.composerImages[replaced.uri])
        assertFalse(compressed in vm.state.value.composerImages)

        // Editing the copy again numbers new markers after those already drawn into it.
        vm.onEvent(ChatEvent.EditAttachment(replaced.uri))
        assertEquals(3, vm.state.value.imageEditor?.firstMarker)
    }

    @Test
    fun `an image of the composer is edited from its preview and stays open there`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AAAA", "a.png", "image/png")
        vm.onEvent(ChatEvent.AddAttachments(listOf(photo)))
        vm.onEvent(ChatEvent.DraftChanged("Look"))
        vm.onEvent(ChatEvent.PreviewAttachment(photo.uri))

        vm.onEvent(ChatEvent.EditAttachment(photo.uri))
        assertEquals(ImageEditorRequest(photo), vm.state.value.imageEditor)
        val edited = picked()
        vm.onEvent(ChatEvent.SaveEditedImage(photo.uri, edited, markers = 1, notes = "1. One"))

        // Without other qualities before, the copy is optimized; the draft stays as typed.
        val replaced = edited.attachment(ImageQuality.Optimized, "1. One")
        assertEquals(listOf(replaced), vm.state.value.uploads)
        assertEquals(replaced.uri, vm.state.value.attachmentPreview)
        assertEquals("Look", vm.state.value.draft)
    }

    @Test
    fun `closing the image editor keeps the original attachment and draft`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AAAA", "a.png", "image/png")
        val note = PromptAttachment("data:text/plain;base64,QQ==", "note.txt", "text/plain")
        vm.onEvent(ChatEvent.AddAttachments(listOf(photo, note)))

        vm.onEvent(ChatEvent.EditAttachment(note.uri))
        assertEquals(null, vm.state.value.imageEditor)
        vm.onEvent(ChatEvent.EditAttachment(photo.uri))
        vm.onEvent(ChatEvent.CloseImageEditor)

        assertEquals(null, vm.state.value.imageEditor)
        assertEquals(listOf(photo, note), vm.state.value.attachments)
        assertEquals("", vm.state.value.draft)
    }

    @Test
    fun `the neighbors are prefetched once the chat has loaded`() = runTest(main.testDispatcher) {
        vm(FakeSessions(model, order = listOf("s0", "s1", "s2")))
        advanceUntilIdle()

        assertEquals(listOf(listOf("s0", "s2") to 50), chat.prefetched)
    }

    @Test
    fun `an offline sync keeps the cached transcript without a full-screen error`() = runTest(main.testDispatcher) {
        chat.cached = listOf(Message.User("u0", 0, "from cache"))
        chat.messagesResult = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()

        assertEquals(null, vm.state.value.error)
        assertEquals(listOf("u0"), vm.state.value.items.map { it.key })
    }

    @Test
    fun `live events stream text into the transcript`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        events.flow.emit(ServerEvent.ExecutionStarted("s1"))
        events.flow.emit(ServerEvent.StepStarted("s1", "a1", "build", model, 10))
        events.flow.emit(ServerEvent.TextDelta("s1", "a1", 0, "Hel"))
        events.flow.emit(ServerEvent.TextDelta("s1", "a1", 0, "lo"))
        events.flow.emit(ServerEvent.TextDelta("other", "x", 0, "ignored"))
        runCurrent()

        val state = vm.state.value
        assertTrue(state.running)
        val text = state.items.filterIsInstance<ChatItem.Text>().single()
        assertEquals("Hello", text.text)
        assertTrue(text.streaming)
    }

    @Test
    fun `a running shell command can be moved to the background`() = runTest(main.testDispatcher) {
        val shell = Part.Tool("c1", "shell", ToolStatus.Running, input = "{}", startedAt = 7)
        val read = Part.Tool("c0", "read", ToolStatus.Running, input = "{}")
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(read, shell))
        val vm = vm()
        advanceUntilIdle()
        assertEquals(BackgroundableWork("a1:c1", 7), vm.state.value.backgroundable)

        vm.onEvent(ChatEvent.MoveToBackground)
        advanceUntilIdle()

        assertEquals(1, chat.backgrounds)
        assertNull(vm.state.value.backgroundable)
    }

    @Test
    fun `a running bash tool shows its shell output live until it finishes`() = runTest(main.testDispatcher) {
        val bash = Part.Tool("c1", "bash", ToolStatus.Running, input = "{}", metadata = mapOf("shellID" to "sh_1"))
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(bash))
        chat.shellPages += listOf("line 1\n", "line 2\n")
        val vm = vm()
        advanceTimeBy(2_000)
        runCurrent()

        assertEquals("line 1\nline 2\n", vm.tool("c1").output)
        assertEquals(listOf(0L, 7L, 14L), chat.shellReads.take(3).map { it.second })
        assertTrue(chat.shellReads.all { it.first == "sh_1" })

        events.flow.emit(ServerEvent.ToolSucceeded("s1", "a1", "c1", "line 1\nline 2\nline 3\n", emptyMap(), 9))
        runCurrent()
        val reads = chat.shellReads.size
        advanceTimeBy(5_000)
        runCurrent()

        assertEquals("line 1\nline 2\nline 3\n", vm.tool("c1").output)
        assertEquals(reads, chat.shellReads.size)
    }

    @Test
    fun `a running bash tool loaded without its shell id shows live output from the session shells`() = onScreenTest {
        // As the server stores it (2.2.1): no shellID; the shell list names the session instead.
        val bash = Part.Tool("c1", "shell", ToolStatus.Running, input = """{"command":"for i in 1 2; do echo line ${'$'}i; done"}""", startedAt = 5)
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(bash))
        chat.runningCommands = listOf(
            RunningCommand("sh_other", "for i in 1 2; do echo line \$i; done", "/repo", 6, sessionId = "s2"),
            RunningCommand("sh_1", "for i in 1 2; do echo line \$i; done", "/repo", 6, sessionId = "s1"),
        )
        chat.shellPages += listOf("line 1\n", "line 2\n")
        val vm = vm()
        runCurrent()
        assertTrue(chat.shellReads.isEmpty())

        vm.onEvent(ChatEvent.Visible(true))
        try {
            runCurrent()
            advanceTimeBy(700)
            runCurrent()

            assertEquals("line 1\nline 2\n", vm.tool("c1").output)
            assertEquals(listOf("sh_1" to 0L, "sh_1" to 7L), chat.shellReads.take(2))
        } finally {
            // Stops both polls, so a failure ends the test instead of running them forever.
            events.flow.emit(ServerEvent.ToolSucceeded("s1", "a1", "c1", "line 1\nline 2\n", emptyMap(), 9))
            vm.onEvent(ChatEvent.Visible(false))
            runCurrent()
        }
    }

    @Test
    fun `a reload that drops the shell id keeps reading the same shell from the cursor`() = runTest(main.testDispatcher) {
        val stored = Part.Tool("c1", "shell", ToolStatus.Running, input = """{"command":"make"}""")
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(stored.copy(metadata = mapOf("shellID" to "sh_1"))))
        chat.shellPages += listOf("line 1\n", "line 2\n")
        val vm = vm()
        try {
            runCurrent()
            assertEquals(listOf("sh_1" to 0L), chat.shellReads)

            // Reconnected: the transcript comes back from the server without the id.
            chat.transcript = chat.transcript.map { if (it is Message.Assistant) it.copy(parts = listOf(stored)) else it }
            events.flow.emit(ServerEvent.Connected)
            runCurrent()
            advanceTimeBy(700)
            runCurrent()

            assertEquals(listOf("sh_1" to 0L, "sh_1" to 7L), chat.shellReads.take(2))
            assertEquals("line 1\nline 2\n", vm.tool("c1").output)
        } finally {
            events.flow.emit(ServerEvent.ToolSucceeded("s1", "a1", "c1", "", emptyMap(), 9))
            runCurrent()
        }
    }

    @Test
    fun `a hidden chat reads what its steps changed once when it shows again`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.OpenChanges)
        advanceUntilIdle()
        fun reads() = Triple(chat.messageSyncs.size, vcs.statusRequests, vcs.diffRequests.size)
        val (messages, status, diffs) = reads()

        vm.setChatVisible(false)
        repeat(3) {
            events.flow.emit(ServerEvent.StepEnded("s1", "m1", "tool-calls", 0.0, TokenUsage(), 0))
            advanceUntilIdle()
        }
        assertEquals(Triple(messages, status, diffs), reads())

        vm.setChatVisible(true)
        advanceUntilIdle()
        assertEquals(Triple(messages + 1, status + 1, diffs + 1), reads())

        events.flow.emit(ServerEvent.StepEnded("s1", "m1", "stop", 0.0, TokenUsage(), 0))
        advanceUntilIdle()
        assertEquals(Triple(messages + 2, status + 2, diffs + 2), reads())
    }

    @Test
    fun `a hidden chat reads its messages once when a run ends`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val reads = chat.messageSyncs.size

        vm.setChatVisible(false)
        events.flow.emit(ServerEvent.StepEnded("s1", "m1", "stop", 0.0, TokenUsage(), 0))
        advanceUntilIdle()
        assertEquals(reads, chat.messageSyncs.size)

        events.flow.emit(ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded, at = 84))
        advanceUntilIdle()
        assertEquals(reads + 1, chat.messageSyncs.size)

        vm.setChatVisible(true)
        advanceUntilIdle()
        assertEquals(reads + 1, chat.messageSyncs.size)
    }

    @Test
    fun `a hidden chat reads its messages once when a permission or a question is asked`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val reads = chat.messageSyncs.size
        vm.setChatVisible(false)

        val asked = PermissionRequest("p9", "s1", "edit", listOf("a.kt"), null, canSave = false)
        events.flow.emit(ServerEvent.PermissionChanged("s1", asked = asked))
        advanceUntilIdle()
        assertEquals(reads + 1, chat.messageSyncs.size)

        events.flow.emit(ServerEvent.FormsChanged("s1", created = form("f9")))
        advanceUntilIdle()
        assertEquals(reads + 2, chat.messageSyncs.size)

        events.flow.emit(ServerEvent.FormsChanged("s1", removedId = "f9"))
        advanceUntilIdle()
        assertEquals(reads + 2, chat.messageSyncs.size)
    }

    @Test
    fun `shell output pauses while the chat is hidden and resumes from the cursor`() = runTest(main.testDispatcher) {
        val bash = Part.Tool("c1", "bash", ToolStatus.Running, input = "{}", metadata = mapOf("shellID" to "sh_1"))
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(bash))
        chat.shellPages += listOf("line 1\n", "line 2\n")
        val vm = vm()
        runCurrent()

        assertEquals(1, chat.shellReads.size)
        vm.setChatVisible(false)
        val readsWhenHidden = chat.shellReads.size
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(readsWhenHidden, chat.shellReads.size)

        vm.setChatVisible(true)
        runCurrent()
        advanceTimeBy(700)
        runCurrent()
        assertEquals(listOf(0L, 7L), chat.shellReads.take(2).map { it.second })
        assertEquals("line 1\nline 2\n", vm.tool("c1").output)

        // The tool ends, so the reading stops and the test can finish.
        events.flow.emit(ServerEvent.ToolSucceeded("s1", "a1", "c1", "", emptyMap(), 9))
        runCurrent()
    }

    @Test
    fun `shell output pauses while the server is unreachable and resumes from the cursor`() = runTest(main.testDispatcher) {
        val bash = Part.Tool("c1", "bash", ToolStatus.Running, input = "{}", metadata = mapOf("shellID" to "sh_1"))
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(bash))
        chat.shellPages += listOf("line 1\n", "line 2\n")
        val vm = vm()
        runCurrent()
        assertEquals(1, chat.shellReads.size)

        events.connection.value = ConnectionState.Reconnecting
        advanceTimeBy(700)
        runCurrent()
        val readsWhenOffline = chat.shellReads.size
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(readsWhenOffline, chat.shellReads.size)

        events.connection.value = ConnectionState.Connected
        runCurrent()
        assertEquals(listOf(0L, 7L), chat.shellReads.take(2).map { it.second })
        assertEquals("line 1\nline 2\n", vm.tool("c1").output)

        events.flow.emit(ServerEvent.ToolSucceeded("s1", "a1", "c1", "", emptyMap(), 9))
        runCurrent()
    }

    @Test
    fun `running tools are not followed when the setting is off`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(followRunningTools = false)
        val bash = Part.Tool("c1", "bash", ToolStatus.Running, input = "{}", metadata = mapOf("shellID" to "sh_1"))
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(bash))
        chat.shellPages += "line 1\n"
        val vm = vm()
        advanceTimeBy(2_000)
        runCurrent()

        assertTrue(chat.shellReads.isEmpty())
        assertNull(vm.tool("c1").output)
        assertNull(vm.state.value.live)
    }

    @Test
    fun `shell output is read at the interval from the settings`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(liveOutputIntervalMs = 3_000)
        val bash = Part.Tool("c1", "bash", ToolStatus.Running, input = "{}", metadata = mapOf("shellID" to "sh_1"))
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(bash))
        vm()
        advanceTimeBy(5_000)
        runCurrent()

        // Reads at 0 and 3 s; the default 700 ms would have read 8 times.
        assertEquals(2, chat.shellReads.size)
        // The tool ends, so the reading stops and the test can finish.
        events.flow.emit(ServerEvent.ToolSucceeded("s1", "a1", "c1", "", emptyMap(), 9))
        runCurrent()
    }

    @Test
    fun `shell output is not read when shell commands are not followed`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(liveShell = false)
        val bash = Part.Tool("c1", "bash", ToolStatus.Running, input = "{}", metadata = mapOf("shellID" to "sh_1"))
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, listOf(bash))
        val vm = vm()
        advanceTimeBy(2_000)
        runCurrent()

        assertTrue(chat.shellReads.isEmpty())
        assertEquals(LiveFollow(shell = false), vm.state.value.live)
    }

    private fun ChatViewModel.tool(callId: String): Part.Tool = state.value.items
        .flatMap { item ->
            when (item) {
                is ChatItem.Tools -> item.tools
                is ChatItem.Activity -> item.tools
                else -> emptyList()
            }
        }
        .single { it.callId == callId }

    @Test
    fun `execution end reloads messages from the server`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        chat.transcript = chat.transcript + Message.Assistant("a1", 5, "build", model, emptyList(), completedAt = 9)
        events.flow.emit(ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded))
        advanceUntilIdle()

        assertFalse(vm.state.value.running)
        assertTrue(vm.state.value.items.any { it is ChatItem.Footer })
    }

    @Test
    fun `send adds a pending prompt and clears the draft`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("  do it  "))
        vm.onEvent(ChatEvent.Send)

        val pending = vm.state.value.items.filterIsInstance<ChatItem.User>().last()
        assertTrue(pending.pending)
        assertEquals("", vm.state.value.draft)
        assertEquals(ChatEffect.PromptSent, vm.effect.first())
        runCurrent()
        assertEquals(listOf("do it" to PromptDelivery.Steer), chat.prompts)
    }

    @Test
    fun `a missed execution end leaves stop usable after reconnecting`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply { activeIds = setOf("s1") }
        val vm = vm(sessions)
        advanceUntilIdle()
        events.flow.emit(ServerEvent.ExecutionStarted("s1"))
        runCurrent()
        assertTrue(vm.state.value.running)

        vm.onEvent(ChatEvent.Stop)
        advanceUntilIdle()
        assertTrue(vm.state.value.stopping)

        // The connection drops before ExecutionEnded arrives; on reconnect the server still
        // reports the session as running.
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()

        assertTrue(vm.state.value.running)
        assertFalse(vm.state.value.stopping)
    }

    @Test
    fun `images of a prompt show while it uploads and stay when the server confirms it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AAAA", "shot.png", "image/png")
        val shown = listOf(ImageAttachment("shot.png", "image/png", photo.uri))
        chat.promptGate = CompletableDeferred()
        vm.onEvent(ChatEvent.DraftChanged("look"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(photo)))
        vm.onEvent(ChatEvent.Send)
        runCurrent()

        // The upload is still running.
        assertEquals(listOf("look" to PromptDelivery.Steer), chat.prompts)
        val sending = vm.state.value.items.filterIsInstance<ChatItem.User>().last()
        assertTrue(sending.pending)
        assertTrue(sending.sending)
        assertEquals(shown, sending.images)

        chat.promptGate!!.complete(Unit)
        events.flow.emit(ServerEvent.InboxEnqueued("s1", "msg_9", "look", 50))
        runCurrent()
        val queued = vm.state.value.items.filterIsInstance<ChatItem.User>().last()
        assertEquals("msg_9", queued.key)
        assertTrue(queued.pending)
        assertFalse(queued.sending)
        assertEquals(shown, queued.images)
        assertEquals(1, queued.attachments)

        // The server's copy comes without the payload, which the cache drops.
        chat.transcript += Message.User("msg_9", 50, "look", attachments = 1, images = listOf(ImageAttachment("shot.png", "image/png", null)))
        events.flow.emit(ServerEvent.InboxDelivered("s1", "msg_9"))
        advanceUntilIdle()
        val confirmed = vm.state.value.items.filterIsInstance<ChatItem.User>().last()
        assertEquals("msg_9", confirmed.key)
        assertFalse(confirmed.pending)
        assertEquals(shown, confirmed.images)
        assertTrue(chat.imageRequests.isEmpty())
    }

    @Test
    fun `a delivered prompt keeps showing its images while the server copy has none yet`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AAAA", "shot.png", "image/png")
        val shown = listOf(ImageAttachment("shot.png", "image/png", photo.uri))
        vm.onEvent(ChatEvent.DraftChanged("look"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(photo)))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        events.flow.emit(ServerEvent.InboxEnqueued("s1", "msg_9", "look", 50))
        events.flow.emit(ServerEvent.InboxDelivered("s1", "msg_9"))
        // The first reload has the prompt before its file parts.
        chat.transcript += Message.User("msg_9", 50, "look")
        advanceUntilIdle()
        val early = vm.state.value.items.filterIsInstance<ChatItem.User>().last()
        assertEquals("msg_9", early.key)
        assertFalse(early.pending)
        assertEquals(shown, early.images)

        // A later reload has them, without the payload the cache drops.
        chat.transcript = chat.transcript.dropLast(1) +
            Message.User("msg_9", 50, "look", attachments = 1, images = listOf(ImageAttachment("shot.png", "image/png", null)))
        events.flow.emit(ServerEvent.StepEnded("s1", "a9", "stop", 0.0, TokenUsage(), 60))
        advanceUntilIdle()
        assertEquals(shown, vm.state.value.items.filterIsInstance<ChatItem.User>().last().images)
        assertTrue(chat.imageRequests.isEmpty())
    }

    @Test
    fun `a prompt confirmed by a reload before its inbox event keeps the images it sent`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AAAA", "shot.png", "image/png")
        vm.onEvent(ChatEvent.DraftChanged("look"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(photo)))
        vm.onEvent(ChatEvent.Send)
        // Without its images at first, then with them but without their payload.
        chat.transcript += Message.User("msg_9", 50, "look")
        advanceUntilIdle()
        var users = vm.state.value.items.filterIsInstance<ChatItem.User>()
        assertEquals(listOf("u1", "msg_9"), users.map { it.key })
        assertEquals(listOf(photo.uri), users.last().images.map { it.dataUri })

        chat.transcript = chat.transcript.dropLast(1) +
            Message.User("msg_9", 50, "look", attachments = 1, images = listOf(ImageAttachment("shot.png", "image/png", null)))
        events.flow.emit(ServerEvent.StepEnded("s1", "a9", "stop", 0.0, TokenUsage(), 60))
        advanceUntilIdle()
        users = vm.state.value.items.filterIsInstance<ChatItem.User>()
        assertEquals(listOf("u1", "msg_9"), users.map { it.key })
        assertEquals(listOf(photo.uri), users.last().images.map { it.dataUri })
        assertTrue(chat.imageRequests.isEmpty())
    }

    private fun variant(tag: String, size: Int, mime: String = "image/jpeg") =
        ImageVariant(ByteArray(size) { tag.first().code.toByte() }, mime, "shot-$tag.${mime.substringAfter('/')}", 100, 100)

    private fun picked(original: Int = 300, optimized: Int = 200, compressed: Int = 100) = PickedImage(
        mapOf(
            ImageQuality.Original to variant("o", original, "image/png"),
            ImageQuality.Optimized to variant("p", optimized),
            ImageQuality.Compressed to variant("c", compressed),
        ),
    )

    @Test
    fun `picked images open full screen optimized and join the composer when added`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val note = PromptAttachment("data:text/plain;base64,QQ==", "note.txt", "text/plain")
        val image = picked()

        vm.onEvent(ChatEvent.ReadAttachments(listOf(PickedFile.Ready(note), PickedFile.Image(image)).toPickResult()))

        // Other files go straight to the composer; the image waits full screen, optimized.
        val optimized = image.attachment(ImageQuality.Optimized)
        assertEquals(listOf(note), vm.state.value.uploads)
        assertEquals(listOf(optimized), vm.state.value.pickedImages)
        assertEquals(mapOf(optimized.uri to ComposerImage(image)), vm.state.value.composerImages)

        vm.onEvent(ChatEvent.AddPickedImages)

        assertTrue(vm.state.value.pickedImages.isEmpty())
        assertEquals(listOf(note, optimized), vm.state.value.uploads)
        assertEquals(setOf(optimized.uri), vm.state.value.composerImages.keys)
    }

    @Test
    fun `discarding picked images leaves the composer as it was`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val kept = picked(optimized = 10)
        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(kept)).toPickResult()))
        vm.onEvent(ChatEvent.AddPickedImages)

        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(picked(optimized = 20))).toPickResult()))
        vm.onEvent(ChatEvent.DiscardPickedImages)

        val uri = kept.attachment(ImageQuality.Optimized).uri
        assertTrue(vm.state.value.pickedImages.isEmpty())
        assertEquals(listOf(uri), vm.state.value.uploads.map { it.uri })
        assertEquals(setOf(uri), vm.state.value.composerImages.keys)
    }

    @Test
    fun `picked images change quality, caption and order and can be removed before they are added`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val first = picked(optimized = 10)
        val second = picked(optimized = 20)
        val third = picked(optimized = 30)
        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(first), PickedFile.Image(second)).toPickResult()))
        // Images read while the screen is open join it.
        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(third)).toPickResult()))
        val optimized = first.attachment(ImageQuality.Optimized).uri

        vm.onEvent(ChatEvent.CaptionAttachment(optimized, "the error dialog "))
        vm.onEvent(ChatEvent.AttachmentQuality(optimized, ImageQuality.Original))
        vm.onEvent(ChatEvent.MoveAttachment(third.attachment(ImageQuality.Optimized).uri, -1))
        vm.onEvent(ChatEvent.RemoveAttachment(second.attachment(ImageQuality.Optimized).uri))

        val original = first.attachment(ImageQuality.Original, "the error dialog ")
        val last = third.attachment(ImageQuality.Optimized)
        assertEquals(listOf(original, last), vm.state.value.pickedImages)
        assertEquals(ImageQuality.Original, vm.state.value.composerImages.getValue(original.uri).quality)
        assertEquals(setOf(original.uri, last.uri), vm.state.value.composerImages.keys)
        assertTrue(vm.state.value.uploads.isEmpty())

        vm.onEvent(ChatEvent.AddPickedImages)
        assertEquals(listOf(original, last), vm.state.value.uploads)
    }

    @Test
    fun `an image of the composer opens again to change its quality and caption or remove it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val first = picked(optimized = 10)
        val second = picked(optimized = 20)
        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(first), PickedFile.Image(second)).toPickResult()))
        vm.onEvent(ChatEvent.AddPickedImages)
        val optimized = first.attachment(ImageQuality.Optimized).uri

        vm.onEvent(ChatEvent.PreviewAttachment(optimized))
        assertEquals(optimized, vm.state.value.attachmentPreview)
        vm.onEvent(ChatEvent.CaptionAttachment(optimized, "the error dialog "))
        vm.onEvent(ChatEvent.AttachmentQuality(optimized, ImageQuality.Compressed))

        // The same image, in place, now sending its compressed bytes with its caption.
        val compressed = first.attachment(ImageQuality.Compressed, "the error dialog ")
        assertEquals(listOf(compressed.uri, second.attachment(ImageQuality.Optimized).uri), vm.state.value.uploads.map { it.uri })
        assertEquals(compressed, vm.state.value.uploads.first())
        assertEquals(compressed.uri, vm.state.value.attachmentPreview)
        assertEquals(ImageQuality.Compressed, vm.state.value.composerImages.getValue(compressed.uri).quality)
        assertFalse(optimized in vm.state.value.composerImages)

        vm.onEvent(ChatEvent.RemoveAttachment(compressed.uri))
        // The preview moves to the image left, and closes with the last one.
        val left = second.attachment(ImageQuality.Optimized).uri
        assertEquals(listOf(left), vm.state.value.uploads.map { it.uri })
        assertEquals(setOf(left), vm.state.value.composerImages.keys)
        assertEquals(left, vm.state.value.attachmentPreview)
        vm.onEvent(ChatEvent.RemoveAttachment(left))
        assertNull(vm.state.value.attachmentPreview)
        assertTrue(vm.state.value.composerImages.isEmpty())
    }

    @Test
    fun `an unavailable quality cannot be chosen`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val large = PickedImage(mapOf(ImageQuality.Optimized to variant("p", 20), ImageQuality.Compressed to variant("c", 10)))
        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(large)).toPickResult()))
        val uri = vm.state.value.pickedImages.single().uri

        vm.onEvent(ChatEvent.AttachmentQuality(uri, ImageQuality.Original))

        assertEquals(listOf(uri), vm.state.value.pickedImages.map { it.uri })
        assertEquals(ImageQuality.Optimized, vm.state.value.composerImages.getValue(uri).quality)
    }

    @Test
    fun `a failed send keeps the qualities of its images and a sent one lets them go`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val image = picked()
        vm.onEvent(ChatEvent.ReadAttachments(listOf<PickedFile?>(PickedFile.Image(image)).toPickResult()))
        vm.onEvent(ChatEvent.AddPickedImages)
        chat.promptResult = Result.failure(OpenCodeError.Unreachable("down"))

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        val uri = image.attachment(ImageQuality.Optimized).uri
        assertEquals(listOf(uri), vm.state.value.uploads.map { it.uri })
        vm.onEvent(ChatEvent.AttachmentQuality(uri, ImageQuality.Compressed))
        val compressed = image.attachment(ImageQuality.Compressed).uri
        assertEquals(listOf(compressed), vm.state.value.uploads.map { it.uri })

        chat.promptResult = Result.success(Unit)
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(compressed, chat.sentAttachments.last().uri)
        assertTrue(vm.state.value.composerImages.isEmpty())
    }

    @Test
    fun `captions travel with the prompt and a failed send keeps them without repeating them`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AAAA", "shot.png", "image/png")
        val chart = PromptAttachment("data:image/png;base64,BBBB", "chart.png", "image/png")
        vm.onEvent(ChatEvent.AddAttachments(listOf(photo, chart)))
        vm.onEvent(ChatEvent.CaptionAttachment(chart.uri, " Look at the spike "))
        vm.onEvent(ChatEvent.MoveAttachment(chart.uri, -1))
        vm.onEvent(ChatEvent.DraftChanged("Why?"))
        chat.promptResult = Result.failure(OpenCodeError.Unreachable("down"))

        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        val sent = "Why?\n\n[Image 1: chart.png] Look at the spike"
        assertEquals(listOf(sent to PromptDelivery.Steer), chat.prompts)
        assertEquals(listOf("Look at the spike", null), chat.sentAttachments.map { it.caption })
        // Back in the composer as typed, with the captions still on the images.
        assertEquals("Why?", vm.state.value.draft)
        assertEquals(listOf(chart.uri, photo.uri), vm.state.value.uploads.map { it.uri })
        assertEquals("Look at the spike", vm.state.value.uploads.first().caption)

        chat.promptResult = Result.success(Unit)
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf(sent, sent), chat.prompts.map { it.first })
    }

    @Test
    fun `the attachment menu offers this chat's earlier images and attaches them again`() = runTest(main.testDispatcher) {
        val image = ImageAttachment("old.png", "image/png", "data:image/png;base64,OLD")
        chat.transcript = listOf(Message.User("u1", 0, "hello", attachments = 1, images = listOf(image)))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.AttachMenuOpen(true))
        val recent = vm.state.value.attachMenu!!.recents.single()
        assertEquals("old.png", recent.name)
        vm.onEvent(ChatEvent.AttachRecent(recent.messageId, recent.index))
        advanceUntilIdle()

        assertNull(vm.state.value.attachMenu)
        // Shown full screen first, like any picked image.
        val again = PromptAttachment(image.dataUri!!, "old.png", "image/png")
        assertEquals(listOf(again), vm.state.value.pickedImages)
        vm.onEvent(ChatEvent.AddPickedImages)
        assertEquals(listOf(again), vm.state.value.uploads)
        // Already attached: not offered again.
        vm.onEvent(ChatEvent.AttachMenuOpen(true))
        assertTrue(vm.state.value.attachMenu!!.recents.isEmpty())
    }

    @Test
    fun `a refused camera says how to allow it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.ReadAttachments(AttachmentReadResult.CameraDenied))

        assertEquals(ChatEffect.ShowMessage(UiText.Resource(Res.string.attach_camera_denied)), vm.effect.first())
    }

    @Test
    fun `a prompt of images alone shows at once and returns to the composer when it fails`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val photo = PromptAttachment("data:image/png;base64,AAAA", "shot.png", "image/png")
        chat.promptGate = CompletableDeferred()
        chat.promptResult = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(ChatEvent.AddAttachments(listOf(photo)))
        vm.onEvent(ChatEvent.Send)
        runCurrent()

        val sending = vm.state.value.items.filterIsInstance<ChatItem.User>().last()
        assertEquals("", sending.text)
        assertTrue(sending.sending)
        assertEquals(listOf(photo.uri), sending.images.map { it.dataUri })
        assertTrue(vm.state.value.attachments.isEmpty())

        chat.promptGate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.state.value.items.none { it is ChatItem.User && it.pending })
        assertEquals(listOf("u1"), vm.state.value.items.filterIsInstance<ChatItem.User>().map { it.key })
        assertEquals(listOf(photo), vm.state.value.attachments)
        assertEquals("", vm.state.value.draft)
    }

    @Test
    fun `failed send restores the draft and removes the pending prompt`() = runTest(main.testDispatcher) {
        chat.promptResult = Result.failure(OpenCodeError.Unreachable("down"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("retry me"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        assertEquals("retry me", vm.state.value.draft)
        assertTrue(vm.state.value.items.none { it is ChatItem.User && it.pending })
    }

    @Test
    fun `reverted messages stay gone while the prompt that commits the revert is sent and after it fails`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/undo"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(emptyList<String>(), vm.state.value.items.map { it.key })

        chat.promptResult = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(ChatEvent.DraftChanged("hello again"))
        vm.onEvent(ChatEvent.Send)
        assertTrue(vm.state.value.items.none { it.key == "u1" })

        advanceUntilIdle()
        // The commit went through, so the server no longer has u1.
        assertEquals(1, chat.commits)
        assertEquals(emptyList<String>(), vm.state.value.items.map { it.key })
        assertEquals(0, vm.state.value.revertedCount)
        assertEquals("hello again", vm.state.value.draft)
    }

    @Test
    fun `a failed revert commit keeps the revert staged`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/undo"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        chat.commitResult = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(ChatEvent.DraftChanged("hello again"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        assertEquals(emptyList<String>(), vm.state.value.items.map { it.key })
        assertEquals(1, vm.state.value.revertedCount)
        assertEquals("hello again", vm.state.value.draft)
        // Redo still brings the staged messages back.
        vm.onEvent(ChatEvent.DraftChanged("/redo"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })
    }

    @Test
    fun `a failed shell command after a committed revert does not bring the reverted messages back`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/undo"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        chat.shellResult = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(ChatEvent.DraftChanged("!ls"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()

        assertEquals(1, chat.commits)
        assertEquals(emptyList<String>(), vm.state.value.items.map { it.key })
        assertEquals(0, vm.state.value.revertedCount)
    }

    @Test
    fun `permission reply removes the request`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.ReplyPermission("p1", PermissionDecision.Once))
        advanceUntilIdle()

        assertEquals(listOf("p1" to PermissionDecision.Once), chat.replies)
        assertTrue(vm.state.value.permissions.isEmpty())
    }

    @Test
    fun `toggle flips expansion relative to the default`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Toggle("o:x"))
        assertTrue(vm.state.value.isExpanded("o:x"))
        assertFalse(vm.state.value.isExpanded("o:x", defaultExpanded = true))
    }

    @Test
    fun `immediately, variants switch the reasoning level and a new model starts from its default`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(selectionApply = SelectionApply.Immediately)
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.SelectVariant("high"))
        advanceUntilIdle()
        assertEquals(model.copy(variant = "high"), chat.switched.last())
        assertEquals("high", vm.state.value.model?.variant)

        // Re-picking the same model keeps the variant and sends nothing.
        vm.onEvent(ChatEvent.SelectModel(model))
        advanceUntilIdle()
        assertEquals(1, chat.switched.size)
        assertEquals("high", vm.state.value.model?.variant)

        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic", variant = "low")))
        advanceUntilIdle()
        assertEquals(ModelRef("sonnet", "anthropic"), chat.switched.last())
    }

    @Test
    fun `recent models come from recently updated sessions, current first`() = runTest(main.testDispatcher) {
        fun other(id: String, updated: Long, ref: ModelRef?) =
            Session(id, null, "p", id, "/other", "build", ref, 0.0, TokenUsage(), null, 0, updated, null)
        val opus = ModelRef("opus", "anthropic", "medium")
        val gpt = ModelRef("gpt", "openai")
        val sessions = FakeSessions(model, listOf(other("s2", 5, gpt), other("s3", 9, opus), other("s4", 8, null), other("s5", 1, opus)))
        val vm = vm(sessions)
        advanceUntilIdle()

        assertEquals(listOf(model.key, opus.key, gpt.key), vm.state.value.recentModels.map { it.key })
    }

    @Test
    fun `model picker closes on model taps by default but not reasoning taps`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.closeModelPickerOnSelect)

        vm.onEvent(ChatEvent.ModelSheet(true))
        vm.onEvent(ChatEvent.SelectVariant("high"))
        assertTrue(vm.state.value.modelSheetOpen)
        vm.onEvent(ChatEvent.SelectModel(model))
        assertFalse(vm.state.value.modelSheetOpen)
        assertEquals("high", vm.state.value.model?.variant)

        vm.onEvent(ChatEvent.ModelSheet(true))
        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic", "low")))
        assertFalse(vm.state.value.modelSheetOpen)
        assertEquals(ModelRef("sonnet", "anthropic"), vm.state.value.model)
        assertTrue(chat.switched.isEmpty())
    }

    @Test
    fun `manual closing keeps model and reasoning pending until send`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(closeModelPickerOnSelect = false)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.ModelSheet(true))
        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic", "low")))
        assertTrue(vm.state.value.modelSheetOpen)
        assertEquals(ModelRef("sonnet", "anthropic"), vm.state.value.model)
        vm.onEvent(ChatEvent.SelectVariant("high"))
        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic")))
        assertTrue(vm.state.value.modelSheetOpen)
        assertEquals("high", vm.state.value.model?.variant)
        vm.onEvent(ChatEvent.ModelSheet(false))
        advanceUntilIdle()
        assertFalse(vm.state.value.modelSheetOpen)
        assertEquals(ModelRef("sonnet", "anthropic", "high"), vm.state.value.model)
        assertTrue(chat.calls.isEmpty())

        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("model:anthropic/sonnet/high", "prompt:go"), chat.calls)
    }

    @Test
    fun `keeping the picker open does not defer immediate model changes`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(closeModelPickerOnSelect = false, selectionApply = SelectionApply.Immediately)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.ModelSheet(true))
        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic")))
        vm.onEvent(ChatEvent.SelectVariant("high"))
        advanceUntilIdle()
        assertTrue(vm.state.value.modelSheetOpen)
        assertEquals(listOf(ModelRef("sonnet", "anthropic"), ModelRef("sonnet", "anthropic", "high")), chat.switched)
        vm.onEvent(ChatEvent.ModelSheet(false))
        advanceUntilIdle()
        assertEquals(2, chat.switched.size)
    }

    @Test
    fun `picker closing preference changes live without altering the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        settings.settings.value = AppSettings(closeModelPickerOnSelect = false)
        advanceUntilIdle()
        assertFalse(vm.state.value.closeModelPickerOnSelect)
        vm.onEvent(ChatEvent.ModelSheet(true))
        // Models without variants are selectable and can still be closed manually.
        vm.onEvent(ChatEvent.SelectModel(model))
        assertTrue(vm.state.value.modelSheetOpen)
        vm.onEvent(ChatEvent.SelectVariant("high"))
        settings.settings.value = AppSettings(closeModelPickerOnSelect = true)
        advanceUntilIdle()
        assertTrue(vm.state.value.modelSheetOpen)
        assertEquals("high", vm.state.value.model?.variant)
        vm.onEvent(ChatEvent.SelectModel(model))
        assertFalse(vm.state.value.modelSheetOpen)
        assertEquals("high", vm.state.value.model?.variant)
    }

    @Test
    fun `the picker reads favorites when it opens and the star toggles them`() = runTest(main.testDispatcher) {
        recents.starred += ModelRef("sonnet", "anthropic")
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.ModelSheet(true))
        assertEquals(listOf(ModelRef("sonnet", "anthropic")), vm.state.value.favoriteModels)
        vm.onEvent(ChatEvent.ToggleFavoriteModel(model.copy(variant = "low")))
        assertEquals(listOf(ModelRef("sonnet", "anthropic"), model), vm.state.value.favoriteModels)
        vm.onEvent(ChatEvent.ToggleFavoriteModel(ModelRef("sonnet", "anthropic", "high")))
        assertEquals(listOf(model), vm.state.value.favoriteModels)
        assertEquals(listOf(model), recents.starred)
        // Starring changes nothing about the selection.
        assertEquals(model, vm.state.value.model)
        assertTrue(chat.calls.isEmpty())
    }

    @Test
    fun `another model gets the reasoning level it was last used with when it still offers it`() = runTest(main.testDispatcher) {
        recents.models += ModelRef("sonnet", "anthropic", "high")
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic")))
        assertEquals(ModelRef("sonnet", "anthropic", "high"), vm.state.value.model)

        // A level the model no longer offers falls back to its default.
        recents.models.clear()
        recents.models += model.copy(variant = "max")
        vm.onEvent(ChatEvent.SelectModel(model))
        assertEquals(model, vm.state.value.model)
    }

    private fun ChatViewModel.searchFor(query: String) {
        onEvent(ChatEvent.OpenSearch)
        onEvent(ChatEvent.SearchQuery(query))
    }

    @Test
    fun `search counts the whole history with its own pager, leaving the transcript's paging alone`() = runTest(main.testDispatcher) {
        chat.olderPages += listOf(Message.User("u-1", -1, "older"))
        chat.olderPages += listOf(Message.User("u-3", -3, "oldest find"), Message.User("u-2", -2, "old two find"))
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.hasOlder)
        val shownBefore = vm.state.value.items.map { it.key }

        vm.searchFor("two")
        advanceUntilIdle()
        // The pager read from the newest page to the first one.
        assertNull(chat.historyCursors.first())
        assertEquals(listOf("u-2"), vm.state.value.search!!.matches.map { it.messageId })

        // Another query is searched in what the index kept, without reading the history again.
        val reads = chat.historyCursors.size
        vm.onEvent(ChatEvent.SearchQuery("find"))
        advanceUntilIdle()
        assertEquals(reads, chat.historyCursors.size)
        val search = vm.state.value.search!!
        assertFalse(search.searching)
        assertEquals(listOf("u-2", "u-3"), search.matches.map { it.messageId })

        // Showing the newest match loaded the transcript's pages up to it, the usual way.
        assertTrue(chat.olderPages.isEmpty())
        assertEquals(listOf("u-3", "u-2", "u-1"), vm.state.value.items.map { it.key }.filter { it !in shownBefore })
        assertEquals("u-2", search.shownRow)
    }

    @Test
    fun `the previous prompt loads older pages until one is above the row being read`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.Assistant("a1", 1, "build", model, listOf(Part.Text(0, "answer")), completedAt = 2))
        chat.olderPages += listOf(Message.Assistant("a0", 0, "build", model, listOf(Part.Text(0, "older answer")), completedAt = 1))
        chat.olderPages += listOf(Message.User("u-1", -1, "the question"))
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.items.none { it is ChatItem.User })

        vm.onEvent(ChatEvent.PreviousPrompt(vm.state.value.items.first().key))
        advanceUntilIdle()

        // Both pages were needed: the first one had only an answer.
        assertTrue(chat.olderPages.isEmpty())
        assertEquals(PromptJump("u-1", 1), vm.state.value.promptJump)
        assertEquals("u-1", vm.state.value.items.first().key)
    }

    @Test
    fun `the previous prompt goes nowhere at the start of the history`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.Assistant("a1", 1, "build", model, listOf(Part.Text(0, "answer")), completedAt = 2))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.PreviousPrompt(vm.state.value.items.first().key))
        advanceUntilIdle()

        assertNull(vm.state.value.promptJump)
        assertFalse(vm.state.value.hasOlder)
    }

    @Test
    fun `the previous prompt on screen is shown without loading anything`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(
            Message.User("u1", 1, "first"),
            Message.Assistant("a1", 2, "build", model, listOf(Part.Text(0, "answer")), completedAt = 3),
            Message.User("u2", 4, "second"),
        )
        chat.olderPages += listOf(Message.User("u0", 0, "older"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.PreviousPrompt("u2"))
        advanceUntilIdle()
        assertEquals("u1", vm.state.value.promptJump?.rowKey)
        assertEquals(1, chat.olderPages.size)

        // Each move counts, so the transcript scrolls again to the same prompt.
        vm.onEvent(ChatEvent.PreviousPrompt("u2"))
        advanceUntilIdle()
        assertEquals(PromptJump("u1", 2), vm.state.value.promptJump)
    }

    @Test
    fun `the prompt index lists every prompt from the server without loading the transcript`() = runTest(main.testDispatcher) {
        chat.olderPages += listOf(Message.User("u-1", -1, "older"))
        chat.olderPages += listOf(Message.User("u-3", -3, "oldest"), Message.User("u-2", -2, "old"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.PromptIndex(true))
        advanceUntilIdle()

        val index = vm.state.value.promptIndex!!
        assertFalse(index.loading)
        assertFalse(index.partial)
        assertEquals(listOf("u-3", "u-2", "u-1", "u1"), index.entries.map { it.id })
        assertEquals(listOf(null, "2"), chat.promptCursors)
        assertEquals(listOf("u1"), vm.state.value.items.map { it.key })
        assertEquals(2, chat.olderPages.size)

        // Picking one closes the index and loads the transcript's pages up to it.
        vm.onEvent(ChatEvent.JumpToPrompt("u-2"))
        advanceUntilIdle()
        assertNull(vm.state.value.promptIndex)
        assertTrue(chat.olderPages.isEmpty())
        assertEquals("u-2", vm.state.value.promptJump?.rowKey)
        assertTrue(vm.state.value.items.any { it.key == "u-2" })
    }

    @Test
    fun `without a prompt list from the server the index shows the loaded prompts`() = runTest(main.testDispatcher) {
        chat.promptPageResult = Result.failure(OpenCodeError.Unreachable("offline"))
        chat.olderPages += listOf(Message.User("u-1", -1, "older"))
        val vm = vm()
        advanceUntilIdle()

        vm.onEvent(ChatEvent.PromptIndex(true))
        advanceUntilIdle()

        val index = vm.state.value.promptIndex!!
        assertTrue(index.partial)
        assertFalse(index.loading)
        assertEquals(listOf("u1"), index.entries.map { it.id })

        // Older history loaded meanwhile joins the open index.
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertEquals(listOf("u-1", "u1"), vm.state.value.promptIndex!!.entries.map { it.id })

        vm.onEvent(ChatEvent.PromptIndex(false))
        assertNull(vm.state.value.promptIndex)
    }

    @Test
    fun `clearing the query keeps the page in flight and pauses the history pager`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find newest"))
        chat.olderPages += listOf(Message.User("u-1", -1, "find older"))
        chat.olderPages += listOf(Message.User("u-2", -2, "find oldest"))
        val gate = CompletableDeferred<Unit>()
        chat.historyGate = gate
        val vm = vm()
        advanceUntilIdle()

        vm.searchFor("other")
        runCurrent()
        assertEquals(listOf(null), chat.historyCursors)
        vm.onEvent(ChatEvent.SearchQuery(""))
        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.state.value.search!!.searching)
        assertTrue(vm.state.value.search!!.matches.isEmpty())
        assertEquals(listOf(null), chat.historyCursors)

        vm.onEvent(ChatEvent.SearchQuery("find"))
        advanceUntilIdle()
        assertEquals(listOf(null, "2"), chat.historyCursors)
        assertEquals(listOf("u1", "u-1", "u-2"), vm.state.value.search!!.matches.map { it.messageId })
        assertFalse(vm.state.value.search!!.searching)
    }

    @Test
    fun `a query retyped before the history page arrives uses the pending read`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find newest"))
        chat.olderPages += listOf(Message.User("u-1", -1, "find older"))
        val gate = CompletableDeferred<Unit>()
        chat.historyGate = gate
        val vm = vm()
        advanceUntilIdle()

        vm.searchFor("other")
        runCurrent()
        assertEquals(listOf(null), chat.historyCursors)
        vm.onEvent(ChatEvent.SearchQuery(""))
        vm.onEvent(ChatEvent.SearchQuery("f"))
        vm.onEvent(ChatEvent.SearchQuery("find"))
        advanceUntilIdle()
        assertEquals(listOf("u1"), vm.state.value.search!!.matches.map { it.messageId })

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf(null), chat.historyCursors)
        assertEquals(listOf("u1", "u-1"), vm.state.value.search!!.matches.map { it.messageId })
        assertFalse(vm.state.value.search!!.searching)
    }

    @Test
    fun `matches older than the transcript are counted without loading them`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"))
        chat.olderPages += listOf(Message.User("u-1", -1, "nothing"))
        chat.olderPages += listOf(Message.User("u-2", -2, "find old"))
        val vm = vm()
        advanceUntilIdle()

        vm.searchFor("find")
        advanceUntilIdle()

        assertEquals(listOf("u1", "u-2"), vm.state.value.search!!.matches.map { it.messageId })
        assertEquals(2, chat.olderPages.size)
        assertEquals(listOf("u1"), vm.state.value.items.filterIsInstance<ChatItem.User>().map { it.key })
    }

    @Test
    fun `closing the search drops what it read, and the next one reads the history again`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"))
        chat.olderPages += listOf(Message.User("u-1", -1, "find old"))
        val vm = vm()
        advanceUntilIdle()
        vm.searchFor("find")
        advanceUntilIdle()
        val reads = chat.historyCursors.size

        vm.onEvent(ChatEvent.CloseSearch)
        vm.searchFor("find")
        advanceUntilIdle()

        assertNull(chat.historyCursors[reads])
        assertEquals(listOf("u1", "u-1"), vm.state.value.search!!.matches.map { it.messageId })
    }

    @Test
    fun `a failed page of history ends the count with what was read`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"))
        chat.olderPages += listOf(Message.User("u-1", -1, "find old"))
        chat.historyResult = Result.failure(OpenCodeError.Unreachable("offline"))
        val vm = vm()
        advanceUntilIdle()

        vm.searchFor("find")
        advanceUntilIdle()

        val search = vm.state.value.search!!
        assertFalse(search.searching)
        assertEquals(listOf("u1"), search.matches.map { it.messageId })
    }

    @Test
    fun `stepping to a match in older history shows its page`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"))
        chat.olderPages += listOf(Message.User("u-1", -1, "nothing"))
        chat.olderPages += listOf(Message.User("u-2", -2, "find old"))
        val vm = vm()
        advanceUntilIdle()

        vm.searchFor("find")
        advanceUntilIdle()
        assertEquals("u1", vm.state.value.search!!.shownRow)
        assertFalse(vm.state.value.items.any { it.key == "u-2" })

        vm.onEvent(ChatEvent.SearchNext)
        advanceUntilIdle()

        assertTrue(chat.olderPages.isEmpty())
        assertTrue(vm.state.value.items.any { it.key == "u-2" })
        assertEquals("u-2", vm.state.value.search!!.shownRow)
        assertEquals(1, vm.state.value.search!!.current)
    }

    @Test
    fun `the other layout takes up a match deep in the history`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"))
        val older = listOf(listOf(Message.User("u-1", -1, "find a")), listOf(Message.User("u-2", -2, "find b")))
        chat.olderPages += older
        val phone = vm()
        advanceUntilIdle()
        phone.searchFor("find")
        advanceUntilIdle()
        phone.onEvent(ChatEvent.SearchPrevious)
        advanceUntilIdle()
        assertEquals("u-2", phone.state.value.search!!.shownRow)

        // The other layout's chat starts from its newest page again.
        chat.olderPages.addAll(0, older)
        val wide = vm()
        advanceUntilIdle()
        wide.onEvent(ChatEvent.RestoreSearch)
        advanceUntilIdle()

        val search = wide.state.value.search!!
        assertEquals(2, search.current)
        assertEquals("u-2", search.shownRow)
    }

    @Test
    fun `a query shows the newest match after a pause in typing`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"), Message.User("u2", 1, "also find me"))
        val vm = vm()
        advanceUntilIdle()

        vm.searchFor("find")
        assertTrue(vm.state.value.search!!.matches.isEmpty())
        advanceUntilIdle()

        val search = vm.state.value.search!!
        assertEquals(listOf("u2", "u1"), search.matches.map { it.messageId })
        assertEquals(0, search.current)
        assertEquals("u2", search.shownRow)
        assertEquals(1, search.jump)
    }

    @Test
    fun `a newer query cancels the search of the one before`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "ciao"), Message.User("u2", 1, "boh"))
        val vm = vm()
        advanceUntilIdle()

        vm.searchFor("ciao")
        vm.onEvent(ChatEvent.SearchQuery(""))
        vm.onEvent(ChatEvent.SearchQuery("boh"))
        advanceUntilIdle()

        assertEquals(listOf("u2"), vm.state.value.search!!.matches.map { it.messageId })
        assertEquals(1, vm.state.value.search!!.jump)
    }

    @Test
    fun `next and previous wrap around the matches, one match included`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "hit one"), Message.User("u2", 1, "hit two"))
        val vm = vm()
        advanceUntilIdle()
        vm.searchFor("hit")
        advanceUntilIdle()

        vm.onEvent(ChatEvent.SearchNext)
        assertEquals("u1", vm.state.value.search!!.shownRow)
        vm.onEvent(ChatEvent.SearchNext)
        assertEquals("u2", vm.state.value.search!!.shownRow)
        vm.onEvent(ChatEvent.SearchPrevious)
        assertEquals("u1", vm.state.value.search!!.shownRow)

        // A single match can be stepped to again: it scrolls back to it.
        vm.onEvent(ChatEvent.SearchQuery("two"))
        advanceUntilIdle()
        val jump = vm.state.value.search!!.jump
        vm.onEvent(ChatEvent.SearchNext)
        assertEquals("u2", vm.state.value.search!!.shownRow)
        assertEquals(jump + 1, vm.state.value.search!!.jump)
    }

    @Test
    fun `a streamed message updates the count without leaving the shown match`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"), Message.User("u2", 1, "find two"))
        val vm = vm()
        advanceUntilIdle()
        vm.searchFor("find")
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SearchNext)
        assertEquals("u1", vm.state.value.search!!.shownRow)
        val jump = vm.state.value.search!!.jump

        // A newer prompt arrives while the older match is on screen.
        chat.transcript = chat.transcript + Message.User("u3", 2, "find three")
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()

        val search = vm.state.value.search!!
        assertEquals(3, search.matches.size)
        assertEquals(2, search.current)
        assertEquals("u1", search.shownRow)
        assertEquals(jump, search.jump)
    }

    @Test
    fun `folds the search opened stay open while stepping, and the shown one's after closing`() = runTest(main.testDispatcher) {
        val model = ModelRef("p", "m")
        chat.transcript = listOf(
            Message.User("u1", 0, "go"),
            Message.Assistant("a1", 1, "build", model, listOf(Part.Reasoning(0, "find in a thought", startedAt = 0, completedAt = 5_000)), completedAt = 6_000),
            Message.Assistant("a2", 2, "build", model, listOf(Part.Text(0, "find in an answer")), completedAt = 7_000),
        )
        val vm = vm()
        advanceUntilIdle()
        vm.searchFor("find")
        advanceUntilIdle()
        assertEquals("a2/text-0", vm.state.value.search!!.shownRow)

        vm.onEvent(ChatEvent.SearchNext)
        assertTrue("r:a1/reasoning-0" in vm.state.value.searchOpened)
        vm.onEvent(ChatEvent.SearchNext)
        assertTrue("r:a1/reasoning-0" in vm.state.value.searchOpened)

        vm.onEvent(ChatEvent.SearchNext)
        vm.onEvent(ChatEvent.CloseSearch)
        assertNull(vm.state.value.search)
        assertEquals(setOf("r:a1/reasoning-0"), vm.state.value.searchOpened)
        // A tap folds it again.
        vm.onEvent(ChatEvent.Toggle("r:a1/reasoning-0"))
        assertTrue(vm.state.value.searchOpened.isEmpty())
        assertFalse(vm.state.value.isExpanded("r:a1/reasoning-0"))
    }

    @Test
    fun `the other layout takes up the search`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "find one"), Message.User("u2", 1, "find two"))
        val phone = vm()
        advanceUntilIdle()
        phone.searchFor("find")
        advanceUntilIdle()
        phone.onEvent(ChatEvent.SearchNext)

        val wide = vm()
        advanceUntilIdle()
        wide.onEvent(ChatEvent.RestoreSearch)
        advanceUntilIdle()
        assertEquals("find", wide.state.value.search!!.query)
        assertEquals("u1", wide.state.value.search!!.shownRow)
        assertFalse(wide.state.value.search!!.focus)

        // Closed there, it is closed here when this layout shows again.
        wide.onEvent(ChatEvent.CloseSearch)
        phone.onEvent(ChatEvent.RestoreSearch)
        assertNull(phone.state.value.search)
    }

    @Test
    fun `picking a match in the list shows it, in older history and in a folded thought`() = runTest(main.testDispatcher) {
        val model = ModelRef("p", "m")
        chat.transcript = listOf(Message.User("u1", 0, "find new"))
        chat.olderPages += listOf(Message.User("u-1", -1, "nothing"))
        chat.olderPages += listOf(
            Message.User("u-3", -3, "go"),
            Message.Assistant(
                "a-2",
                -2,
                "build",
                model,
                listOf(Part.Reasoning(0, "find in an old thought", startedAt = 0, completedAt = 5_000)),
                completedAt = -1,
            ),
        )
        val vm = vm()
        advanceUntilIdle()
        vm.searchFor("find")
        advanceUntilIdle()
        val search = vm.state.value.search!!
        assertEquals(listOf("u1", "a-2"), search.matches.map { it.messageId })
        assertFalse(vm.state.value.items.any { it.key == "a-2/reasoning-0" })

        vm.onEvent(ChatEvent.SearchList(true))
        advanceUntilIdle()
        val list = vm.state.value.search!!.list!!
        // The rows of matches the transcript does not show yet come from the index of the history.
        val row = list.row(search.matches[1])!!
        assertEquals(SearchRowKind.Thought, row.kind)
        assertEquals("find", row.snippet.substring(row.highlight))

        vm.onEvent(ChatEvent.SelectSearchMatch(search.matches[1]))
        // Its page of older history loads first.
        advanceUntilIdle()

        val shown = vm.state.value.search!!
        assertNull(shown.list)
        assertEquals(1, shown.current)
        assertEquals(search.jump + 1, shown.jump)
        assertEquals("a-2/reasoning-0", shown.shownRow)
        assertTrue("r:a-2/reasoning-0" in vm.state.value.searchOpened)
        assertTrue(vm.state.value.items.any { it.key == "a-2/reasoning-0" })
    }

    @Test
    fun `the list of matches opens only once something matched`() = runTest(main.testDispatcher) {
        chat.transcript = listOf(Message.User("u1", 0, "hello"))
        val vm = vm()
        advanceUntilIdle()
        vm.searchFor("zebra")
        advanceUntilIdle()

        vm.onEvent(ChatEvent.SearchList(true))
        assertNull(vm.state.value.search!!.list)

        vm.onEvent(ChatEvent.SearchQuery("hello"))
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SearchList(true))
        advanceUntilIdle()
        assertNotNull(vm.state.value.search!!.list)
        vm.onEvent(ChatEvent.SearchList(false))
        assertNull(vm.state.value.search!!.list)

        // Closed before the index was read: it stays closed.
        vm.onEvent(ChatEvent.SearchList(true))
        vm.onEvent(ChatEvent.SearchList(false))
        advanceUntilIdle()
        assertNull(vm.state.value.search!!.list)
    }

    @Test
    fun `closing the search clears it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.searchFor("hello")
        advanceUntilIdle()
        assertEquals(1, vm.state.value.search!!.matches.size)

        vm.onEvent(ChatEvent.CloseSearch)

        assertNull(vm.state.value.search)
    }

    private fun TestScope.effectsOf(vm: ChatViewModel): List<ChatEffect> {
        val effects = mutableListOf<ChatEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.effect.collect { effects += it } }
        return effects
    }

    @Test
    fun `without the setting the keyboard stays open after sending`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(hideKeyboardAfterSend = false)
        val vm = vm()
        advanceUntilIdle()
        val effects = effectsOf(vm)
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("go" to PromptDelivery.Steer), chat.prompts)
        assertEquals(listOf<ChatEffect>(ChatEffect.PromptSent), effects)
    }

    @Test
    fun `by default a sent prompt hides the keyboard once the server accepts it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        assertTrue(vm.state.value.hideKeyboardAfterSend)
        val effects = effectsOf(vm)
        chat.promptGate = CompletableDeferred()
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        assertEquals(listOf<ChatEffect>(ChatEffect.PromptSent), effects)

        chat.promptGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf(ChatEffect.PromptSent, ChatEffect.HideKeyboard), effects)
    }

    @Test
    fun `with the setting an answer sent while the agent runs also hides the keyboard`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(hideKeyboardAfterSend = true)
        val vm = vm()
        advanceUntilIdle()
        events.flow.emit(ServerEvent.ExecutionStarted("s1"))
        runCurrent()
        assertTrue(vm.state.value.running)
        val effects = effectsOf(vm)
        vm.onEvent(ChatEvent.DraftChanged("also check the tests"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("also check the tests" to PromptDelivery.Steer), chat.prompts)
        assertTrue(ChatEffect.HideKeyboard in effects)
    }

    @Test
    fun `with the setting a failed send keeps the text and the keyboard`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(hideKeyboardAfterSend = true)
        val vm = vm()
        advanceUntilIdle()
        val effects = effectsOf(vm)
        chat.promptResult = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals("go", vm.state.value.draft)
        assertFalse(ChatEffect.HideKeyboard in effects)
    }

    @Test
    fun `with the setting the keyboard stays when a new message was typed while sending`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(hideKeyboardAfterSend = true)
        val vm = vm()
        advanceUntilIdle()
        val effects = effectsOf(vm)
        chat.promptGate = CompletableDeferred()
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        runCurrent()
        vm.onEvent(ChatEvent.DraftChanged("and then"))
        chat.promptGate!!.complete(Unit)
        advanceUntilIdle()
        assertFalse(ChatEffect.HideKeyboard in effects)
    }

    @Test
    fun `with the setting a shell command hides the keyboard only when it runs`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(hideKeyboardAfterSend = true)
        val vm = vm()
        advanceUntilIdle()
        val effects = effectsOf(vm)
        chat.shellResult = Result.failure(OpenCodeError.Unreachable("down"))
        vm.onEvent(ChatEvent.DraftChanged("!ls"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals("!ls", vm.state.value.draft)
        assertFalse(ChatEffect.HideKeyboard in effects)

        chat.shellResult = Result.success(Unit)
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertTrue(ChatEffect.HideKeyboard in effects)
    }

    @Test
    fun `immediately, a model switch failure rolls back`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(selectionApply = SelectionApply.Immediately)
        chat.switchResult = Result.failure(OpenCodeError.Server(500, null, "no"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectModel(ModelRef("other", "openai")))
        assertEquals("other", vm.state.value.model?.id)
        advanceUntilIdle()
        assertEquals("haiku", vm.state.value.model?.id)
    }

    @Test
    fun `picked agent, model and variant stay local until the next prompt applies them in order`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val sonnet = ModelRef("sonnet", "anthropic")

        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.SelectModel(sonnet))
        vm.onEvent(ChatEvent.SelectVariant("high"))
        advanceUntilIdle()
        assertTrue(chat.calls.isEmpty())
        assertEquals("build", vm.state.value.agent)
        assertEquals(sonnet.copy(variant = "high"), vm.state.value.model)
        // Picking does not reorder the recent models; sending does.
        assertEquals(model.key, vm.state.value.recentModels.first().key)

        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("agent:build", "model:anthropic/sonnet/high", "prompt:go"), chat.calls)
        assertEquals(listOf(sonnet.copy(variant = "high")), recents.models)
        assertEquals(sonnet.key, vm.state.value.recentModels.first().key)

        // Applied: the next prompt switches nothing.
        vm.onEvent(ChatEvent.DraftChanged("again"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals("prompt:again", chat.calls.last())
        assertEquals(4, chat.calls.size)
    }

    @Test
    fun `picking the session's own agent and model again leaves nothing to apply`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.SelectAgent("plan"))
        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic")))
        vm.onEvent(ChatEvent.SelectModel(model))
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("prompt:go"), chat.calls)
    }

    @Test
    fun `server events do not overwrite a pending selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val sonnet = ModelRef("sonnet", "anthropic")
        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.SelectModel(sonnet))

        events.flow.emit(ServerEvent.StepStarted("s1", "a9", "plan", ModelRef("opus", "anthropic"), 1))
        events.flow.emit(ServerEvent.SessionChanged("s1", deleted = false))
        advanceUntilIdle()
        assertEquals("build", vm.state.value.agent)
        assertEquals(sonnet, vm.state.value.model)
    }

    @Test
    fun `a failed switch keeps the prompt and the selection for the next try`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val sonnet = ModelRef("sonnet", "anthropic")
        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.SelectModel(sonnet))
        chat.agentResult = Result.success(Unit)
        chat.switchResult = Result.failure(OpenCodeError.Server(500, null, "no"))
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        vm.effect.first { it is ChatEffect.ShowMessage }
        assertEquals("go", vm.state.value.draft)
        assertEquals("build", vm.state.value.agent)
        assertEquals(sonnet, vm.state.value.model)
        assertTrue(chat.prompts.isEmpty())
        assertTrue(recents.models.isEmpty())

        chat.switchResult = Result.success(Unit)
        chat.agentResult = Result.failure(OpenCodeError.Server(500, null, "unexpected"))
        chat.calls.clear()
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        // The agent was switched by the first try: only the model is left.
        assertEquals(listOf("model:anthropic/sonnet/null", "prompt:go"), chat.calls)
    }

    @Test
    fun `shell commands and queued prompts keep the selection pending, the next steered prompt applies it`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val sonnet = ModelRef("sonnet", "anthropic")
        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.SelectModel(sonnet))
        vm.onEvent(ChatEvent.DraftChanged("!ls"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("shell:ls"), chat.calls)

        vm.onEvent(ChatEvent.DeliveryChanged(PromptDelivery.Queue))
        vm.onEvent(ChatEvent.DraftChanged("later"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.DraftChanged("/review later"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("shell:ls", "prompt:later", "command:review"), chat.calls)
        assertEquals("build", vm.state.value.agent)
        assertEquals(sonnet, vm.state.value.model)

        vm.onEvent(ChatEvent.DeliveryChanged(PromptDelivery.Steer))
        vm.onEvent(ChatEvent.DraftChanged("/review now"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("agent:build", "model:anthropic/sonnet/null", "command:review"), chat.calls.drop(3))
    }

    @Test
    fun `queueing by default waits for a working agent only and gives way to a choice in the chat`() = runTest(main.testDispatcher) {
        settings.update { it.copy(sendWhileBusy = PromptDelivery.Queue) }
        val vm = vm()
        advanceUntilIdle()
        assertEquals(PromptDelivery.Queue, vm.state.value.delivery)
        // Idle: sent at once, with the agent just picked.
        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.DraftChanged("now"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("agent:build", "prompt:now"), chat.calls)

        vm.onEvent(ChatEvent.DeliveryChanged(PromptDelivery.Steer))
        settings.update { it.copy(showCost = false) }
        advanceUntilIdle()
        assertEquals(PromptDelivery.Steer, vm.state.value.delivery)
    }

    @Test
    fun `a queued prompt still commits a staged revert without applying the selection`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Revert("u1"))
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.DeliveryChanged(PromptDelivery.Queue))
        vm.onEvent(ChatEvent.DraftChanged("instead"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("commit", "prompt:instead"), chat.calls)
        assertEquals("build", vm.state.value.agent)
    }

    @Test
    fun `a staged revert is committed between the agent and the model switch`() = runTest(main.testDispatcher) {
        chat.serverPrompts = listOf(Message.User("u1", 0, "hello"))
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.Revert("u1"))
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectAgent("build"))
        vm.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic")))
        vm.onEvent(ChatEvent.DraftChanged("instead"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("agent:build", "commit", "model:anthropic/sonnet/null", "prompt:instead"), chat.calls)
    }

    @Test
    fun `an agent with a configured model brings it unless a model was picked`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectAgent("review"))
        assertEquals(ModelRef("sonnet", "anthropic", "high"), vm.state.value.model)
        vm.onEvent(ChatEvent.SelectAgent("plan"))
        assertEquals(model, vm.state.value.model)

        val picked = ModelRef("haiku", "anthropic", "low")
        vm.onEvent(ChatEvent.SelectVariant("low"))
        vm.onEvent(ChatEvent.SelectAgent("review"))
        assertEquals(picked, vm.state.value.model)
    }

    @Test
    fun `leaving without sending shows the session's real selection next time`() = runTest(main.testDispatcher) {
        val first = vm()
        advanceUntilIdle()
        first.onEvent(ChatEvent.SelectAgent("build"))
        first.onEvent(ChatEvent.SelectModel(ModelRef("sonnet", "anthropic")))

        val reopened = vm()
        advanceUntilIdle()
        assertEquals("plan", reopened.state.value.agent)
        assertEquals(model, reopened.state.value.model)
        assertTrue(chat.calls.isEmpty())
    }

    @Test
    fun `a pick made after switching to immediately replaces a pending one`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectAgent("build"))
        settings.settings.value = AppSettings(selectionApply = SelectionApply.Immediately)
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectAgent("plan"))
        advanceUntilIdle()
        assertEquals("plan", vm.state.value.agent)
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("agent:plan", "prompt:go"), chat.calls)
    }

    @Test
    fun `immediately, picking an agent switches the session at once`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(selectionApply = SelectionApply.Immediately)
        val vm = vm()
        advanceUntilIdle()
        vm.onEvent(ChatEvent.SelectAgent("build"))
        advanceUntilIdle()
        assertEquals(listOf("agent:build"), chat.calls)
        vm.onEvent(ChatEvent.DraftChanged("go"))
        vm.onEvent(ChatEvent.Send)
        advanceUntilIdle()
        assertEquals(listOf("agent:build", "prompt:go"), chat.calls)
    }

    @Test
    fun `rename asks for the new title and saves it trimmed`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()

        vm.onEvent(ChatEvent.RequestRename)
        assertTrue(vm.state.value.renaming)
        vm.onEvent(ChatEvent.ConfirmRename("  New title  "))
        advanceUntilIdle()

        assertFalse(vm.state.value.renaming)
        assertEquals("New title", vm.state.value.title)
        assertEquals(listOf("s1" to "New title"), sessions.renames)
    }

    @Test
    fun `a blank or unchanged rename is dropped`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()

        vm.onEvent(ChatEvent.RequestRename)
        vm.onEvent(ChatEvent.ConfirmRename("   "))
        advanceUntilIdle()
        assertFalse(vm.state.value.renaming)
        assertTrue(sessions.renames.isEmpty())

        vm.onEvent(ChatEvent.RequestRename)
        vm.onEvent(ChatEvent.ConfirmRename("Title"))
        advanceUntilIdle()
        assertFalse(vm.state.value.renaming)
        assertTrue(sessions.renames.isEmpty())
        assertEquals("Title", vm.state.value.title)
    }

    @Test
    fun `a failed rename restores the title and shows the error`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply {
            renameResult = Result.failure(OpenCodeError.Server(500, null, "no"))
        }
        val vm = vm(sessions)
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(ChatEvent.RequestRename)
        vm.onEvent(ChatEvent.ConfirmRename("New title"))
        advanceUntilIdle()

        assertEquals("Title", vm.state.value.title)
        assertEquals(listOf("s1" to "New title"), sessions.renames)
        assertTrue(effects.any { it is ChatEffect.ShowMessage })
        collector.cancel()
    }

    @Test
    fun `delete asks for confirmation leaves after success and forgets the pin and mute`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        pins.setPinned("s1", true)
        mutes.setMuted("s1", true)
        val vm = vm(sessions)
        advanceUntilIdle()
        assertTrue(vm.state.value.pinned)
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(ChatEvent.RequestDelete)
        assertTrue(vm.state.value.deleting)
        vm.onEvent(ChatEvent.ConfirmDelete)
        advanceUntilIdle()

        assertFalse(vm.state.value.deleting)
        assertEquals(listOf("s1"), sessions.deletes)
        assertEquals(1, effects.count { it is ChatEffect.NavigateBack })
        assertFalse("s1" in pins.pinned())
        assertFalse("s1" in mutes.muted.value)
        collector.cancel()
    }

    @Test
    fun `a failed delete keeps the chat open the pin and mute and shows the error`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply {
            deleteResult = Result.failure(OpenCodeError.Server(500, null, "no"))
        }
        pins.setPinned("s1", true)
        mutes.setMuted("s1", true)
        val vm = vm(sessions)
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(ChatEvent.RequestDelete)
        vm.onEvent(ChatEvent.ConfirmDelete)
        advanceUntilIdle()

        assertFalse(vm.state.value.deleting)
        assertEquals(listOf("s1"), sessions.deletes)
        assertTrue(effects.any { it is ChatEffect.ShowMessage })
        assertTrue(effects.none { it is ChatEffect.NavigateBack })
        assertTrue("s1" in pins.pinned())
        assertTrue("s1" in mutes.muted.value)
        collector.cancel()
    }

    @Test
    fun `a session deleted elsewhere leaves once with a message`() = runTest(main.testDispatcher) {
        val vm = vm()
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        events.flow.emit(ServerEvent.SessionChanged("s1", deleted = true))
        advanceUntilIdle()

        assertEquals(1, effects.count { it is ChatEffect.NavigateBack })
        assertTrue(effects.any { it is ChatEffect.ShowMessage })
        collector.cancel()
    }

    @Test
    fun `deleting here and the server event leave the chat once without the deleted message`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val gate = CompletableDeferred<Unit>()
        sessions.deleteGate = gate
        val vm = vm(sessions)
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(ChatEvent.RequestDelete)
        vm.onEvent(ChatEvent.ConfirmDelete)
        runCurrent()
        assertEquals(listOf("s1"), sessions.deletes)
        events.flow.emit(ServerEvent.SessionChanged("s1", deleted = true))
        runCurrent()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, effects.count { it is ChatEffect.NavigateBack })
        assertTrue(effects.none { it is ChatEffect.ShowMessage })
        collector.cancel()
    }

    @Test
    fun `archiving asks the repository and offers undo`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model)
        val vm = vm(sessions)
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(ChatEvent.SetArchived(true))
        advanceUntilIdle()

        assertTrue(vm.state.value.archived)
        assertEquals(listOf("s1" to true), sessions.archives)
        assertTrue(effects.any { it == ChatEffect.ShowArchiveUndo(true) })
        collector.cancel()
    }

    @Test
    fun `unarchiving asks the repository and offers undo`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply { sessionInfo = sessionInfo.copy(archivedAt = 1L) }
        val vm = vm(sessions)
        advanceUntilIdle()
        assertTrue(vm.state.value.archived)
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(ChatEvent.SetArchived(false))
        advanceUntilIdle()

        assertFalse(vm.state.value.archived)
        assertEquals(listOf("s1" to false), sessions.archives)
        assertTrue(effects.any { it == ChatEffect.ShowArchiveUndo(false) })
        collector.cancel()
    }

    @Test
    fun `a failed archive restores the state and shows the error`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply {
            archiveResult = Result.failure(OpenCodeError.Server(500, null, "no"))
        }
        val vm = vm(sessions)
        advanceUntilIdle()
        val effects = mutableListOf<ChatEffect>()
        val collector = launch { vm.effect.collect { effects += it } }

        vm.onEvent(ChatEvent.SetArchived(true))
        advanceUntilIdle()

        assertFalse(vm.state.value.archived)
        assertEquals(listOf("s1" to true), sessions.archives)
        assertTrue(effects.any { it is ChatEffect.ShowMessage })
        assertTrue(effects.none { it is ChatEffect.ShowArchiveUndo })
        collector.cancel()
    }

    @Test
    fun `archive is unavailable when the server does not support it`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply { archiveSupport = false }
        val vm = vm(sessions)
        advanceUntilIdle()
        assertFalse(vm.state.value.archiveSupported)
    }

    @Test
    fun `a queued move keeps the chat and switches directory only after confirmation`() = runTest(main.testDispatcher) {
        val sessions = FakeSessions(model).apply { activeIds = setOf("s1") }
        val vm = vm(sessions)
        advanceUntilIdle()
        val transcript = vm.state.value.items
        vm.onEvent(ChatEvent.DraftChanged("Keep this draft"))

        vm.onEvent(ChatEvent.MoveWorktree("/tree/feature"))
        vm.onEvent(ChatEvent.MoveWorktree("/tree/duplicate"))
        advanceUntilIdle()
        assertEquals(listOf("s1" to "/tree/feature"), sessions.moves)
        assertEquals("/repo", vm.state.value.directory)
        assertEquals("/tree/feature", vm.state.value.movingToWorktree)
        assertTrue(sessions.creates.isEmpty())

        sessions.sessionInfo = sessions.sessionInfo.copy(directory = "/tree/feature")
        events.flow.emit(ServerEvent.SessionChanged("s1", relocation = ServerEvent.SessionLocation("/tree/feature", "p")))
        advanceUntilIdle()
        assertEquals("s1", vm.state.value.sessionId)
        assertEquals("/tree/feature", vm.state.value.directory)
        assertEquals("/tree/feature", vcs.branchRequests.last())
        assertNull(vm.state.value.movingToWorktree)
        assertEquals(transcript, vm.state.value.items)
        assertEquals("Keep this draft", vm.state.value.draft)
    }

    /** What a build of every row from [messages] shows, as the chat does while older history is still to come. */
    private fun fullRows(vm: ChatViewModel, messages: List<Message>, running: Boolean = false): List<ChatItem> {
        val s = settings.settings.value
        val rows = ChatItemsBuilder.build(messages, running, s.showReasoning, vm.state.value.models::labelFor, s.groupActivity, s.groupThoughts)
        if (!vm.state.value.hasOlder) return rows
        return rows.dropWhile {
            it is ChatItem.Tools || it is ChatItem.Activity || it is ChatItem.Reasoning || it is ChatItem.Thoughts || it is ChatItem.Footer
        }
    }

    private fun assertRows(vm: ChatViewModel, messages: List<Message>, running: Boolean = false, step: String) {
        val expected = fullRows(vm, messages, running)
        val actual = vm.state.value.items
        assertEquals(step, expected.map { it.key }, actual.map { it.key })
        expected.indices.forEach { assertEquals("$step, row ${expected[it].key}", expected[it], actual[it]) }
    }

    @Test
    fun `rows kept while streaming equal a full build through undo, remote changes, older pages, reconnects and settings`() = runTest(main.testDispatcher) {
        val turns = TranscriptFixture.closedTurns(6)
        val loaded = turns.drop(12)
        chat.transcript = loaded
        // Older pages, the newest first; the first one ends in the middle of the second turn.
        chat.olderPages += turns.subList(8, 12)
        chat.olderPages += turns.subList(0, 8)
        val vm = vm()
        advanceUntilIdle()
        assertRows(vm, loaded, step = "opened")
        assertEquals("Claude Haiku", vm.state.value.items.filterIsInstance<ChatItem.Footer>().first().model)

        // A prompt from another client, then its answer streams in, one event at a time.
        val prompt = Message.User(TranscriptFixture.id(7, 0), 700_000, "one more")
        var live = loaded + prompt
        chat.transcript = live
        events.flow.emit(ServerEvent.TranscriptChanged("s1", "prompted"))
        advanceUntilIdle()
        events.flow.emit(ServerEvent.ExecutionStarted("s1"))
        runCurrent()
        assertRows(vm, live, running = true, step = "execution started")
        val stream = TranscriptFixture.streamingStep(turn = 7, deltas = 30).map { event ->
            // The same events addressed to this chat's session.
            when (event) {
                is ServerEvent.StepStarted -> event.copy(sessionId = "s1")
                is ServerEvent.ReasoningStarted -> event.copy(sessionId = "s1")
                is ServerEvent.ReasoningDelta -> event.copy(sessionId = "s1")
                is ServerEvent.ReasoningEnded -> event.copy(sessionId = "s1")
                is ServerEvent.ToolInputStarted -> event.copy(sessionId = "s1")
                is ServerEvent.ToolInputDelta -> event.copy(sessionId = "s1")
                is ServerEvent.ToolCalled -> event.copy(sessionId = "s1")
                is ServerEvent.ToolSucceeded -> event.copy(sessionId = "s1")
                is ServerEvent.TextStarted -> event.copy(sessionId = "s1")
                is ServerEvent.TextDelta -> event.copy(sessionId = "s1")
                is ServerEvent.TextEnded -> event.copy(sessionId = "s1")
                is ServerEvent.StepStreamed -> event.copy(sessionId = "s1")
                is ServerEvent.StepEnded -> event.copy(sessionId = "s1")
                else -> error("unexpected $event")
            }
        }
        for ((index, event) in stream.withIndex()) {
            live = TranscriptReducer.reduce(live, event)
            // The step end reloads from the server, which has the finished step by then.
            if (event is ServerEvent.StepEnded) chat.transcript = live
            events.flow.emit(event)
            runCurrent()
            assertRows(vm, live, running = true, step = "stream event $index ${event::class.simpleName}")
        }
        val idle = ServerEvent.ExecutionEnded("s1", SessionOutcome.Succeeded, TranscriptFixture.id(7, 5), 760_000)
        live = TranscriptReducer.reduce(live, idle)
        chat.transcript = live
        events.flow.emit(idle)
        advanceUntilIdle()
        assertRows(vm, live, step = "execution ended")
        assertEquals(5, vm.state.value.items.count { it is ChatItem.Footer })

        // Another client stages an undo of the last prompt, then of an older one, then redoes.
        events.flow.emit(ServerEvent.RevertChanged("s1", prompt.id))
        advanceUntilIdle()
        assertRows(vm, live.takeWhile { it.id != prompt.id }, step = "remote undo")
        assertEquals(1, vm.state.value.revertedCount)
        events.flow.emit(ServerEvent.RevertChanged("s1", TranscriptFixture.id(5, 0)))
        advanceUntilIdle()
        assertRows(vm, live.takeWhile { it.id != TranscriptFixture.id(5, 0) }, step = "remote undo of an older prompt")
        assertEquals(3, vm.state.value.revertedCount)
        events.flow.emit(ServerEvent.RevertChanged("s1", null))
        advanceUntilIdle()
        assertRows(vm, live, step = "remote redo")
        assertEquals(0, vm.state.value.revertedCount)

        // The undo is staged again and committed: the server deleted the hidden turns.
        events.flow.emit(ServerEvent.RevertChanged("s1", TranscriptFixture.id(6, 0)))
        advanceUntilIdle()
        live = live.takeWhile { it.id != TranscriptFixture.id(6, 0) }
        assertRows(vm, live, step = "remote undo before its commit")
        chat.transcript = live
        events.flow.emit(ServerEvent.RevertChanged("s1", null, committed = true))
        advanceUntilIdle()
        assertRows(vm, live, step = "remote undo committed")

        // Another client changes old messages: an answer is edited, a part and a whole message are deleted.
        val edited = live.toMutableList()
        val answer = edited[1 * 6 + 4] as Message.Assistant
        edited[1 * 6 + 4] = answer.copy(parts = answer.parts.dropLast(1) + Part.Text(0, "edited on the server"))
        edited[2] = (edited[2] as Message.Assistant).let { it.copy(parts = it.parts.drop(1)) }
        edited.removeAt(2 * 6 + 2)
        live = edited
        chat.transcript = live
        events.flow.emit(ServerEvent.TranscriptChanged("s1", "edited"))
        advanceUntilIdle()
        assertRows(vm, live, step = "remote edits and deletions")
        assertTrue(vm.state.value.items.any { it is ChatItem.Footer && it.copyText == "edited on the server" })

        // Older pages go before the rows on screen; the first ends inside a turn.
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        live = turns.subList(8, 12) + live
        assertRows(vm, live, step = "older page inside a turn")
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        live = turns.subList(0, 8) + live
        assertRows(vm, live, step = "oldest page")
        vm.onEvent(ChatEvent.LoadOlder)
        advanceUntilIdle()
        assertFalse(vm.state.value.hasOlder)
        assertRows(vm, live, step = "history complete")

        // Every display setting, back and forth.
        for (step in listOf(1, 3, 7, 6, 4, 0, 5, 2, 7)) {
            settings.settings.value = AppSettings(showReasoning = step and 1 != 0, groupActivity = step and 2 != 0, groupThoughts = step and 4 != 0)
            runCurrent()
            assertRows(vm, live, step = "settings $step")
        }

        // The stream reconnects after the server compacted and another turn ran meanwhile.
        val server = chat.transcript + Message.Notice("msg_0008_0", 800_000, NoticeKind.Compaction, "summary") + TranscriptFixture.turn(9)
        chat.transcript = server
        events.flow.emit(ServerEvent.Connected)
        advanceUntilIdle()
        live = turns.subList(0, 12) + server
        assertRows(vm, live, step = "reconnected")
    }

    @Test
    fun `another chat builds its own rows`() = runTest(main.testDispatcher) {
        chat.transcript = TranscriptFixture.closedTurns(3)
        val first = vm()
        advanceUntilIdle()
        assertRows(first, chat.transcript, step = "first chat")

        // The next chat opened has the same message ids with other content.
        chat.transcript = TranscriptFixture.closedTurns(3).map { if (it is Message.User) it.copy(text = "another session") else it }
        val second = vm()
        advanceUntilIdle()
        assertRows(second, chat.transcript, step = "second chat")
        assertTrue(second.state.value.items.filterIsInstance<ChatItem.User>().all { it.text == "another session" })
    }
}

internal class FakeSessions(
    private val model: ModelRef,
    private val others: List<Session> = emptyList(),
    private val order: List<String> = emptyList(),
    private val titles: Map<String, String> = emptyMap(),
    idleAt: Long? = null,
) : SessionRepository {
    var sessionInfo = Session("s1", null, "p", "Title", "/repo", "plan", model, 0.0, TokenUsage(), null, 0, 0, null, idleAt)
    override suspend fun list(search: String?, directory: String?, limit: Int, archived: Boolean?) = Result.success(listOf(sessionInfo) + others)
    var activeIds: Set<String> = emptySet()
    override suspend fun active(): Result<Set<String>> = Result.success(activeIds)
    var uncached = false
    var loaded: CompletableDeferred<Unit>? = null
    var failing: Set<String> = emptySet()
    val gets = mutableListOf<String>()
    var getCalls = 0
    override suspend fun get(sessionId: String): Result<Session> {
        getCalls++
        loaded?.await()
        if (sessionId != "s1") gets += sessionId
        if (sessionId in failing) return Result.failure(OpenCodeError.Unreachable("offline"))
        return Result.success(others.firstOrNull { it.id == sessionId } ?: sessionInfo)
    }
    override fun cached(sessionId: String) = if (uncached) null else titles[sessionId]?.let { sessionInfo.copy(id = sessionId, title = it) } ?: sessionInfo
    override fun browseOrder() = order
    val creates = mutableListOf<Triple<String, String?, ModelRef?>>()
    var createGate: CompletableDeferred<Unit>? = null
    var createResult: Result<Session> = Result.success(sessionInfo.copy(id = "s-new", agent = "build", model = null))
    override suspend fun create(directory: String, agent: String?, model: ModelRef?): Result<Session> {
        creates += Triple(directory, agent, model)
        createGate?.await()
        return createResult
    }
    val moves = mutableListOf<Pair<String, String>>()
    override suspend fun move(serverId: String, sessionId: String, directory: String): Result<Unit> {
        moves += sessionId to directory
        return Result.success(Unit)
    }
    val renames = mutableListOf<Pair<String, String>>()
    var renameResult: Result<Unit> = Result.success(Unit)
    override suspend fun rename(sessionId: String, title: String): Result<Unit> {
        renames += sessionId to title
        if (renameResult.isSuccess) sessionInfo = sessionInfo.copy(title = title)
        return renameResult
    }
    val deletes = mutableListOf<String>()
    var deleteResult: Result<Unit> = Result.success(Unit)
    var deleteGate: CompletableDeferred<Unit>? = null
    override suspend fun delete(sessionId: String): Result<Unit> {
        deletes += sessionId
        deleteGate?.await()
        return deleteResult
    }
    var archiveSupport = true
    override suspend fun archiveSupported() = archiveSupport
    val archives = mutableListOf<Pair<String, Boolean>>()
    var archiveResult: Result<Unit> = Result.success(Unit)
    override suspend fun setArchived(sessionId: String, archived: Boolean): Result<Unit> {
        archives += sessionId to archived
        if (archiveResult.isSuccess) {
            sessionInfo = sessionInfo.copy(archivedAt = if (archived) 42L else null)
        }
        return archiveResult
    }
    var exports = 0
    var jsonExports = 0
    var exportWork: suspend (suspend (SessionExportProgress) -> Unit) -> Unit = {}
    var jsonExportResult: Result<String> = Result.failure(OpenCodeError.NotFound("unsupported"))
    override suspend fun exportJson(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit): Result<String> {
        jsonExports++
        exportWork(onProgress)
        return jsonExportResult
    }
    var exportResult: Result<List<Message>> = Result.failure(OpenCodeError.NotFound("unsupported"))
    override suspend fun export(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit): Result<List<Message>> {
        exports++
        exportWork(onProgress)
        return exportResult
    }
    val forks = mutableListOf<Pair<String, String?>>()
    var forkResult: Result<Session> = Result.success(sessionInfo.copy(id = "s2", title = "Title (fork #1)"))
    override suspend fun fork(sessionId: String, beforeMessageId: String?): Result<Session> {
        forks += sessionId to beforeMessageId
        return forkResult
    }
    val viewed = mutableListOf<Pair<String, Long>>()
    var viewResult: Result<Unit> = Result.success(Unit)
    override suspend fun markViewed(sessionId: String, idleAt: Long): Result<Unit> {
        viewed += sessionId to idleAt
        if (viewResult.isSuccess) sessionInfo = sessionInfo.copy(viewedAt = idleAt)
        return viewResult
    }
    override suspend fun projects(): Result<List<Project>> = Result.success(emptyList())
}

private class FakeChat(var transcript: List<Message>) : ChatRepository {
    var clockOffsetMs = 0L
    override fun serverClockOffsetMs(): Long = clockOffsetMs

    val generations = mutableListOf<String>()
    var generateGate: CompletableDeferred<Unit>? = null
    var generateResult: Result<String> = Result.success("A short answer")
    override suspend fun generate(sessionId: String, prompt: String, serverId: String?): Result<String> {
        generations += prompt
        generateGate?.await()
        return generateResult
    }
    var runningCommands: List<RunningCommand> = emptyList()
    var runningFailure: Throwable? = null
    var failedDirectory: String? = null
    var runningReads = 0
    val tailReads = mutableListOf<String>()
    val stops = mutableListOf<String>()
    var stopGate: CompletableDeferred<Unit>? = null
    var stopResult: Result<Unit> = Result.success(Unit)

    /** Shells whose stop fails, whatever [stopResult] says. */
    var stopFailing: Set<String> = emptySet()

    /** When set, a list of commands waits for it after it was read. */
    var runningGate: CompletableDeferred<Unit>? = null
    override suspend fun runningShells(directory: String): Result<List<RunningCommand>> {
        runningReads++
        val listed = runningCommands.filter { it.directory == directory }
        runningGate?.let { gate ->
            gate.await()
            return Result.success(listed)
        }
        if (directory == failedDirectory) return Result.failure(OpenCodeError.NotFound("missing"))
        return runningFailure?.let { Result.failure(it) } ?: Result.success(runningCommands.filter { it.directory == directory })
    }
    override suspend fun shellTail(directory: String, shellId: String): Result<String> {
        tailReads += shellId
        return Result.success("last line")
    }
    override suspend fun stopShell(directory: String, shellId: String): Result<Unit> {
        stops += shellId
        stopGate?.await()
        if (shellId in stopFailing) return Result.failure(OpenCodeError.Unreachable("offline"))
        if (stopResult.isSuccess) runningCommands = runningCommands.filterNot { it.id == shellId }
        return stopResult
    }
    var promptResult: Result<Unit> = Result.success(Unit)

    /** When set, [prompt] (the upload) waits for it. */
    var promptGate: CompletableDeferred<Unit>? = null
    var switchResult: Result<Unit> = Result.success(Unit)
    val prompts = mutableListOf<Pair<String, PromptDelivery>>()
    val replies = mutableListOf<Pair<String, PermissionDecision>>()
    private var permissions = listOf(PermissionRequest("p1", "s1", "bash", listOf("ls"), null, true))

    var cached: List<Message> = emptyList()
    var messagesResult: Result<Unit> = Result.success(Unit)

    /** When set, the server sync waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    /** Pages returned by [olderMessages], newest page first. */
    val olderPages = ArrayDeque<List<Message>>()

    /** When set, reading the stored transcript waits for it. */
    var cachedGate: CompletableDeferred<Unit>? = null
    var diskPreview = emptyList<Message>()
    override suspend fun cachedPreview(serverId: String, sessionId: String, updatedAt: Long, limit: Int) = diskPreview.takeLast(limit)
    override suspend fun cachedMessages(sessionId: String): List<Message> {
        cachedGate?.await()
        return cached
    }

    /** When set, returned by [olderMessages] instead of the next page. */
    var olderResult: Result<List<Message>?>? = null

    /** When set, [olderMessages] waits for it. */
    var olderGate: CompletableDeferred<Unit>? = null
    override suspend fun olderMessages(sessionId: String): Result<List<Message>?> {
        olderGate?.await()
        olderResult?.let { return it }
        val page = olderPages.removeFirstOrNull()
        if (page != null) servedOlder += page
        return Result.success(page)
    }

    /** The pages [olderMessages] returned, newest first: the server still has them for [historyPage]. */
    private val servedOlder = mutableListOf<List<Message>>()

    /** Messages per [historyPage]. */
    var historyPageSize = 2

    /** The cursor of each [historyPage] read, in order. */
    val historyCursors = mutableListOf<String?>()

    var historyGate: CompletableDeferred<Unit>? = null

    /** When set, returned by [historyPage] instead of the page. */
    var historyResult: Result<HistoryPage>? = null

    /** The whole history, older pages and transcript, newest first, [historyPageSize] at a time. */
    override suspend fun historyPage(sessionId: String, cursor: String?): Result<HistoryPage> {
        historyCursors += cursor
        historyGate?.await()
        historyResult?.let { return it }
        val all = (servedOlder + olderPages).reversed().flatten() + transcript
        val end = all.size - (cursor?.toInt() ?: 0)
        val start = (end - historyPageSize).coerceAtLeast(0)
        return Result.success(HistoryPage(all.subList(start, end), (all.size - start).toString().takeIf { start > 0 }))
    }

    /** Prompts per [promptPage]. */
    var promptPageSize = 2

    /** The cursor of each [promptPage] read, in order. */
    val promptCursors = mutableListOf<String?>()

    /** When set, returned by [promptPage] instead of the page. */
    var promptPageResult: Result<PromptPage>? = null

    /** The prompts of the whole history, older pages and transcript, newest first, [promptPageSize] at a time. */
    override suspend fun promptPage(sessionId: String, cursor: String?): Result<PromptPage> {
        promptCursors += cursor
        promptPageResult?.let { return it }
        val all = ((servedOlder + olderPages).reversed().flatten() + transcript).filterIsInstance<Message.User>()
        val end = all.size - (cursor?.toInt() ?: 0)
        val start = (end - promptPageSize).coerceAtLeast(0)
        val prompts = all.subList(start, end).map { PromptSummary(it.id, it.text, it.createdAt, it.attachments) }
        return Result.success(PromptPage(prompts, (all.size - start).toString().takeIf { start > 0 }))
    }
    var images: Result<List<String?>> = Result.success(emptyList())
    val imageRequests = mutableListOf<String>()
    override suspend fun messageImages(sessionId: String, messageId: String): Result<List<String?>> {
        imageRequests += messageId
        return images
    }
    var toolFiles: Result<List<String?>> = Result.success(emptyList())
    val toolFileRequests = mutableListOf<String>()
    override suspend fun toolFileData(sessionId: String, directory: String, messageId: String, callId: String): Result<List<String?>> {
        toolFileRequests += "$messageId/$callId"
        return toolFiles
    }
    val prefetched = mutableListOf<Pair<List<String>, Int>>()
    override suspend fun prefetch(sessionIds: List<String>, lastMessages: Int) {
        prefetched += sessionIds to lastMessages
    }
    var messageReads = 0

    /** The arguments each sync was asked for, newest last. */
    val messageSyncs = mutableListOf<Triple<String, Long?, Boolean?>>()
    override suspend fun messages(sessionId: String, updatedAt: Long?, running: Boolean?): Result<List<Message>> {
        messageSyncs += Triple(sessionId, updatedAt, running)
        if (sessionId != "s1") messageReads++
        gate?.await()
        return messagesResult.map { transcript }
    }
    override suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
    ): Result<Unit> {
        prompts += text to delivery
        calls += "prompt:$text"
        sentAttachments += attachments
        promptGate?.await()
        return promptResult
    }

    val sentReferences = mutableListOf<PromptReference>()

    /** Answers like a server that does not take agent and skill references. */
    var refuseReferences = false
    override suspend fun prompt(
        sessionId: String,
        text: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
        references: List<PromptReference>,
    ): Result<Unit> {
        if (refuseReferences && references.isNotEmpty()) return Result.failure(OpenCodeError.Server(400, "InvalidRequestError", "Unexpected key"))
        sentReferences += references
        return prompt(sessionId, text, delivery, attachments)
    }

    val commands = mutableListOf<Pair<String, String>>()
    val sentAttachments = mutableListOf<PromptAttachment>()
    val reverts = mutableListOf<String>()
    var forms: List<Form> = emptyList()
    val formReplies = mutableListOf<Pair<String, Map<String, FormAnswer>>>()

    override suspend fun command(
        sessionId: String,
        name: String,
        arguments: String,
        delivery: PromptDelivery,
        attachments: List<PromptAttachment>,
    ): Result<Unit> {
        commands += name to arguments
        sentAttachments += attachments
        calls += "command:$name"
        return Result.success(Unit)
    }
    var formReads = 0
    var formCancels = 0
    override suspend fun forms(sessionId: String): Result<List<Form>> {
        formReads++
        return Result.success(forms)
    }
    override suspend fun cancelForm(sessionId: String, formId: String): Result<Unit> {
        formCancels++
        forms = forms.filterNot { it.id == formId }
        return Result.success(Unit)
    }
    override suspend fun replyForm(sessionId: String, formId: String, answers: Map<String, FormAnswer>): Result<Unit> {
        formReplies += formId to answers
        forms = forms.filterNot { it.id == formId }
        return Result.success(Unit)
    }

    /** All prompts on the server, newest first. */
    var serverPrompts: List<Message.User> = emptyList()
    override suspend fun previousPrompt(sessionId: String, beforeMessageId: String?): Result<Message.User?> =
        Result.success(serverPrompts.firstOrNull { beforeMessageId == null || it.id < beforeMessageId })
    override suspend fun revert(sessionId: String, messageId: String): Result<Unit> {
        reverts += messageId
        return Result.success(Unit)
    }
    var clearRevertResult: Result<Unit> = Result.success(Unit)
    override suspend fun clearRevert(sessionId: String): Result<Unit> = clearRevertResult

    var backgrounds = 0
    override suspend fun background(sessionId: String): Result<Unit> {
        backgrounds++
        return Result.success(Unit)
    }
    var commits = 0
    var commitResult: Result<Unit> = Result.success(Unit)
    override suspend fun commitRevert(sessionId: String): Result<Unit> {
        commits++
        calls += "commit"
        return commitResult
    }
    var inbox: List<QueuedPrompt> = emptyList()
    val cancelled = mutableListOf<String>()
    val steered = mutableListOf<String>()
    override suspend fun inbox(sessionId: String) = Result.success(inbox)
    override suspend fun cancelQueued(sessionId: String, inboxId: String): Result<Unit> {
        cancelled += inboxId
        inbox = inbox.filterNot { it.id == inboxId }
        return Result.success(Unit)
    }
    override suspend fun steerQueued(sessionId: String, inboxId: String): Result<Unit> {
        steered += inboxId
        inbox = inbox.map { if (it.id == inboxId) it.copy(delivery = PromptDelivery.Steer) else it }
        return Result.success(Unit)
    }
    val shells = mutableListOf<String>()
    var shellResult: Result<Unit> = Result.success(Unit)
    val shellPages = ArrayDeque<String>()
    val shellReads = mutableListOf<Pair<String, Long>>()
    override suspend fun shellOutput(directory: String, shellId: String, cursor: Long): Result<ShellOutput> {
        shellReads += shellId to cursor
        val text = shellPages.removeFirstOrNull().orEmpty()
        return Result.success(ShellOutput(text, cursor + text.length))
    }
    override suspend fun shell(sessionId: String, command: String): Result<Unit> {
        shells += command
        calls += "shell:$command"
        return shellResult
    }
    val changesByScope = mutableMapOf<ChangesScope, Result<List<FileDiff>>>()
    val changesRequests = mutableListOf<ChangesScope>()
    override suspend fun changes(sessionId: String, scope: ChangesScope): Result<List<FileDiff>> {
        changesRequests += scope
        return changesByScope[scope] ?: Result.success(emptyList())
    }
    val interrupts = mutableListOf<String>()
    var interruptFailing: Set<String> = emptySet()
    var onInterrupt: (String) -> Unit = {}
    override suspend fun interrupt(sessionId: String): Result<Unit> {
        interrupts += sessionId
        if (sessionId in interruptFailing) return Result.failure(OpenCodeError.Unreachable("offline"))
        onInterrupt(sessionId)
        return Result.success(Unit)
    }

    /** Server requests in order: `agent:x`, `model:p/m/variant`, `prompt:text`, `shell:cmd`, `command:x`, `commit`. */
    val calls = mutableListOf<String>()
    var agentResult: Result<Unit>? = null
    override suspend fun switchAgent(sessionId: String, agent: String): Result<Unit> {
        calls += "agent:$agent"
        return agentResult ?: switchResult
    }
    val switched = mutableListOf<ModelRef>()
    override suspend fun switchModel(sessionId: String, model: ModelRef): Result<Unit> {
        switched += model
        calls += "model:${model.key}/${model.variant}"
        return switchResult
    }
    var permissionReads = 0
    var permissionsGate: CompletableDeferred<Unit>? = null
    override suspend fun permissions(sessionId: String): Result<List<PermissionRequest>> {
        permissionReads++
        val asked = permissions
        permissionsGate?.await()
        return Result.success(asked)
    }
    override suspend fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision, message: String?): Result<Unit> {
        replies += requestId to decision
        permissions = permissions.filterNot { it.id == requestId }
        return Result.success(Unit)
    }
}

internal class FakeCatalog(private val model: ModelRef) : CatalogRepository {
    override suspend fun agents(directory: String?) = Result.success(
        listOf(
            Agent("build", "build", null, AgentMode.Primary, false, null),
            Agent("plan", "plan", null, AgentMode.All, false, null),
            Agent("explore", "explore", null, AgentMode.Subagent, false, null),
            Agent("review", "review", null, AgentMode.Primary, false, null, model = ModelRef("sonnet", "anthropic", "high")),
        ),
    )
    val offered = listOf(
        ModelInfo(model, "Claude Haiku", "anthropic", null, 200_000, true, emptyList(), 0, true, "active", "Anthropic"),
        ModelInfo(ModelRef("sonnet", "anthropic"), "Claude Sonnet", "anthropic", null, 200_000, true, listOf("high"), 0, true, "active", "Anthropic"),
    )
    var modelsResult: Result<List<ModelInfo>> = Result.success(offered)
    var modelsGate: CompletableDeferred<Unit>? = null
    override suspend fun models(directory: String?): Result<List<ModelInfo>> {
        modelsGate?.await()
        return modelsResult
    }
    val saved = mutableMapOf<String?, List<ModelInfo>>()
    override suspend fun savedModels(directory: String?): List<ModelInfo> = saved[directory].orEmpty()
    var configured: Result<ModelRef?> = Result.success(null)
    override suspend fun configuredModel(directory: String?): Result<ModelRef?> = configured
    override suspend fun commands(directory: String?) = Result.success(listOf(Command("review", "Review changes")))
    override suspend fun skills(directory: String?) = Result.success(listOf(Skill("pdf", "pdf", "Read PDF files")))
    var lastFileSearch: Triple<String, String, Int>? = null
    override suspend fun findFiles(directory: String, query: String, limit: Int): Result<FileMatches> {
        lastFileSearch = Triple(directory, query, limit)
        return Result.success(FileMatches(listOf("src/Composer.kt", "src/Chat.kt").filter { query.lowercase() in it.lowercase() }))
    }
}

private class FakeEvents : EventRepository {
    override val connection = MutableStateFlow(ConnectionState.Connected)
    val flow = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 64)
    override val events = flow
}

private class FakeMcps : McpRepository {
    var servers = listOf(McpServer("test", McpStatus.Connected))
    val directories = mutableListOf<String>()
    val changes = mutableListOf<Triple<String, String, Boolean>>()
    var listFailure: OpenCodeError? = null
    var changeFailure: OpenCodeError? = null
    var gate: CompletableDeferred<Unit>? = null
    override suspend fun list(directory: String): Result<List<McpServer>> {
        directories += directory
        return listFailure?.let { Result.failure(it) } ?: Result.success(servers)
    }
    override suspend fun setConnected(directory: String, name: String, connected: Boolean): Result<Unit> {
        changes += Triple(directory, name, connected)
        gate?.await()
        changeFailure?.let { return Result.failure(it) }
        servers = servers.map { if (it.name == name) it.copy(status = if (connected) McpStatus.Connected else McpStatus.Disabled) else it }
        return Result.success(Unit)
    }
}

internal class FakeRecents : RecentModelRepository {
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

private class FakeVcs : VcsRepository {
    var branch: VcsBranch? = VcsBranch("main", "main")
    var files = listOf("a.kt", "b.kt")
    val branchRequests = mutableListOf<String>()
    var statusRequests = 0
    override suspend fun branch(directory: String): Result<VcsBranch?> {
        branchRequests += directory
        return Result.success(branch)
    }
    override suspend fun changedFiles(directory: String): Result<List<String>> {
        statusRequests++
        return Result.success(files)
    }
    var diffs: List<FileDiff> = emptyList()
    val diffRequests = mutableListOf<String>()
    override suspend fun workingChanges(directory: String): Result<List<FileDiff>> {
        diffRequests += directory
        return Result.success(diffs)
    }
    override suspend fun fileChanges(directory: String): Result<List<FileChange>> = Result.success(emptyList())
}

private class FakeShares : ShareRepository {
    override val pending = MutableStateFlow<PendingShare?>(null)
    override suspend fun offer(content: SharedContent) {
        pending.value = PendingShare(1, content)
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

private class FakeDrafts : DraftRepository {
    private val drafts = mutableMapOf<String, String>()
    override fun load(sessionId: String) = drafts[sessionId].orEmpty()
    override fun save(sessionId: String, text: String) {
        if (text.isBlank()) drafts -= sessionId else drafts[sessionId] = text
    }
}

internal class FakeSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings())
    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        settings.value = transform(settings.value)
    }
}

/** The shared session state as a test sets it: one flow per server, nothing read. */
internal class FakeLiveSessions : SessionStateRepository {
    private val states = mutableMapOf<String, MutableStateFlow<ServerSessionState>>()
    val owners = mutableMapOf<String, String>()

    fun state(serverId: String) = states.getOrPut(serverId) { MutableStateFlow(ServerSessionState(serverId)) }
    override fun observe(serverId: String): StateFlow<ServerSessionState> = state(serverId)
    override fun noteShellOwners(serverId: String, owners: Map<String, String>) {
        this.owners += owners
    }
}
