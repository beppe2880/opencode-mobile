package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ProjectWorktrees
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.WorktreeRepository
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class WorktreePickerViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val haiku = ModelRef("haiku", "anthropic")
    private val sonnet = ModelRef("sonnet", "anthropic")
    private val sessions = FakeSessions(haiku)
    private val catalog = FakeCatalog(haiku)
    private val settings = FakeSettings()
    private val recents = FakeRecents()

    @Test
    fun `search matches visible worktree names ignoring case and whitespace`() {
        val choices = listOf("/feature-parent/docs", "/trees/Feature-UI/", "C:\\trees\\release")
        assertEquals(listOf(IndexedValue(1, choices[1])), choices.matchingWorktrees(" feature "))
        assertEquals(listOf(IndexedValue(2, choices[2])), choices.matchingWorktrees("RELEASE"))
        assertEquals(choices.withIndex().toList(), choices.matchingWorktrees(" "))
        assertTrue(choices.matchingWorktrees("missing").isEmpty())
    }
    private val events = object : EventRepository {
        override val connection = MutableStateFlow(ConnectionState.Connected)
        val flow = MutableSharedFlow<ServerEvent>(extraBufferCapacity = 16)
        override val events = flow
    }

    private fun model() = WorktreePickerViewModel(worktrees, sessions, events, catalog, settings, recents, "server")

    @Test
    fun `read ahead lets the picker open with its list and no spinner`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Prefetch("project", "/repo"))
        advanceUntilIdle()
        assertFalse(model.state.value.open)
        assertEquals(listOf("list:project"), worktrees.requests)
        worktrees.listGate = CompletableDeferred()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo"))
        runCurrent()
        // Shown at once from what was read ahead, while it is read again quietly.
        assertTrue(model.state.value.open)
        assertNull(model.state.value.operation)
        assertEquals(listOf("/repo", "/repo/feature", "/trees/release"), model.state.value.choices)
        assertEquals("feature-login", model.state.value.branches["/repo/feature"])
        worktrees.inventory = worktrees.inventory.copy(directories = worktrees.inventory.directories + "/trees/new")
        worktrees.listGate?.complete(Unit)
        advanceUntilIdle()
        assertTrue("/trees/new" in model.state.value.choices)
    }

    @Test
    fun `a closed picker keeps its list and a new view model starts from the cache`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo"))
        advanceUntilIdle()
        model.onEvent(WorktreePickerEvent.Dismiss)
        assertFalse(model.state.value.open)
        assertNotNull(model.state.value.inventory)
        worktrees.listGate = CompletableDeferred()
        val other = model()
        other.onEvent(WorktreePickerEvent.Open("project", "/repo"))
        runCurrent()
        assertNull(other.state.value.operation)
        assertEquals(3, other.state.value.choices.size)
        worktrees.listGate?.complete(Unit)
    }

    @Test
    fun `server events reread the worktrees and update a branch`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Prefetch("project", "/repo"))
        advanceUntilIdle()
        worktrees.inventory = worktrees.inventory.copy(directories = worktrees.inventory.directories + "/trees/terminal")
        events.flow.emit(ServerEvent.WorktreesChanged("other"))
        advanceUntilIdle()
        assertEquals(1, worktrees.requests.count { it == "list:project" })
        events.flow.emit(ServerEvent.WorktreesChanged("project"))
        advanceUntilIdle()
        assertTrue("/trees/terminal" in model.state.value.choices)
        events.flow.emit(ServerEvent.BranchChanged("/repo/feature", "feature-signup"))
        advanceUntilIdle()
        assertEquals("feature-signup", model.state.value.branches["/repo/feature"])
        assertEquals("/repo/feature" to "feature-signup", worktrees.branchUpdates.last())
        assertEquals(listOf(IndexedValue(1, "/repo/feature")), model.state.value.choices.matchingWorktrees("signup", model.state.value.branches))
    }

    private val worktrees = object : WorktreeRepository {
        var inventory = ProjectWorktrees(
            "/repo",
            listOf("/repo", "/repo/feature", "/trees/release"),
            mapOf("/repo" to "main", "/repo/feature" to "feature-login"),
        )
        var cache: ProjectWorktrees? = null
        val branchUpdates = mutableListOf<Pair<String, String?>>()
        var gate: CompletableDeferred<Unit>? = null
        var listGate: CompletableDeferred<Unit>? = null
        val removed = mutableListOf<String>()
        val removalAttempts = mutableListOf<Triple<String, String, Boolean>>()
        var refusal: OpenCodeError? = null
        val requests = mutableListOf<String>()

        override fun cached(projectId: String) = cache

        override suspend fun list(projectId: String): Result<ProjectWorktrees> {
            requests += "list:$projectId"
            listGate?.await()
            return Result.success(inventory).also { cache = inventory }
        }

        override fun branchChanged(directory: String, branch: String?) {
            branchUpdates += directory to branch
        }

        override suspend fun refresh(projectId: String): Result<Unit> {
            requests += "refresh:$projectId"
            return Result.success(Unit)
        }

        override suspend fun create(projectId: String, name: String): Result<String> {
            requests += "create:$projectId:$name"
            gate?.await()
            return Result.success("/trees/$name")
        }

        override suspend fun remove(serverId: String, projectId: String, directory: String, force: Boolean): Result<Unit> {
            removalAttempts += Triple(serverId, directory, force)
            if (!force) refusal?.let { return Result.failure(it) }
            removed += directory
            return Result.success(Unit)
        }
    }

    @Test
    fun `existing worktree opens a new chat at its directory`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo/feature/nested"))
        advanceUntilIdle()
        assertEquals("/repo/feature", model.state.value.currentWorktree)
        assertEquals(listOf("/repo", "/repo/feature", "/trees/release"), model.state.value.choices)
        model.onEvent(WorktreePickerEvent.Choose("/other/project"))
        model.onEvent(WorktreePickerEvent.StartSession)
        assertTrue(sessions.creates.isEmpty())
        model.onEvent(WorktreePickerEvent.Choose("/trees/release"))
        assertTrue(sessions.creates.isEmpty())
        model.onEvent(WorktreePickerEvent.StartSession)
        advanceUntilIdle()
        assertEquals("/trees/release", sessions.creates.single().first)
        assertEquals(WorktreePickerEffect.OpenSession("s-new"), model.effect.first())
        assertFalse(model.state.value.open)
    }

    /** Picks "New chat here" on the release worktree; returns the model the chat is created with. */
    private fun TestScope.newChatHere(): ModelRef? {
        val model = model()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo"))
        advanceUntilIdle()
        model.onEvent(WorktreePickerEvent.Choose("/trees/release"))
        model.onEvent(WorktreePickerEvent.StartSession)
        advanceUntilIdle()
        // The agent stays the server's choice.
        assertEquals("/trees/release" to null, sessions.creates.last().let { it.first to it.second })
        return sessions.creates.last().third
    }

    @Test
    fun `a new chat in a worktree starts with the last used model and its reasoning level`() = runTest(main.testDispatcher) {
        recents.models += listOf(ModelRef("removed", "anthropic"), sonnet.copy(variant = "high"), haiku)
        assertEquals(sonnet.copy(variant = "high"), newChatHere())
    }

    @Test
    fun `a new chat in a worktree picks the model like the new session sheet`() = runTest(main.testDispatcher) {
        // Nothing used on this device yet: the model of the latest session.
        assertEquals(haiku, newChatHere())
        // The model configured on the server comes before the last used one, when it is available.
        recents.models += haiku
        catalog.configured = Result.success(sonnet)
        assertEquals(sonnet, newChatHere())
        catalog.configured = Result.success(ModelRef("gone", "openai"))
        assertEquals(haiku, newChatHere())
        // A config that cannot be read only skips its step.
        catalog.configured = Result.failure(OpenCodeError.Unreachable("down"))
        assertEquals(haiku, newChatHere())
    }

    @Test
    fun `a new chat in a worktree leaves the model to the server with the server default setting`() = runTest(main.testDispatcher) {
        settings.settings.value = AppSettings(newChatModel = NewChatModel.ServerDefault)
        recents.models += sonnet
        catalog.configured = Result.success(sonnet)
        assertNull(newChatHere())
    }

    @Test
    fun `new checkout stays selectable after a failed session create`() = runTest(main.testDispatcher) {
        val model = model()
        worktrees.gate = CompletableDeferred()
        sessions.createResult = Result.failure(OpenCodeError.Unreachable("offline"))
        model.onEvent(WorktreePickerEvent.Open("project", "/repo"))
        advanceUntilIdle()
        model.onEvent(WorktreePickerEvent.RequestCreate)
        model.onEvent(WorktreePickerEvent.Create(" docs "))
        runCurrent()
        assertEquals(WorktreeOperation.Creating, model.state.value.operation)
        model.onEvent(WorktreePickerEvent.Create("docs"))
        assertTrue(sessions.creates.isEmpty())
        worktrees.gate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("list:project", "create:project:docs"), worktrees.requests)
        assertEquals("/trees/docs", model.state.value.destination)
        assertTrue(sessions.creates.isEmpty())
        model.onEvent(WorktreePickerEvent.StartSession)
        advanceUntilIdle()
        assertEquals("/trees/docs", sessions.creates.single().first)
        assertTrue("/trees/docs" in model.state.value.choices)
        assertNotNull(model.state.value.error)
        assertNull(model.state.value.operation)
    }

    @Test
    fun `moving requires an explicit destination outside the current worktree`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo/feature/subdir"))
        advanceUntilIdle()
        model.onEvent(WorktreePickerEvent.Choose("/repo/feature"))
        model.onEvent(WorktreePickerEvent.MoveSession)
        assertEquals("/repo/feature", model.state.value.destination)
        model.onEvent(WorktreePickerEvent.DismissDialog)
        model.onEvent(WorktreePickerEvent.Choose("/trees/release"))
        model.onEvent(WorktreePickerEvent.MoveSession)
        assertEquals(WorktreePickerEffect.MoveSession("/trees/release"), model.effect.first())
        assertTrue(sessions.creates.isEmpty())
    }

    @Test
    fun `refresh discovers worktrees and removal requires confirmation`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo/feature/subdir"))
        advanceUntilIdle()
        assertFalse(model.state.value.canRemove("/repo"))
        assertFalse(model.state.value.canRemove("/repo/feature"))
        worktrees.inventory = worktrees.inventory.copy(directories = worktrees.inventory.directories + "/trees/discovered")
        model.onEvent(WorktreePickerEvent.Refresh)
        advanceUntilIdle()
        assertEquals(listOf("list:project", "refresh:project", "list:project"), worktrees.requests)
        model.onEvent(WorktreePickerEvent.RequestRemove("/trees/discovered"))
        assertTrue(worktrees.removed.isEmpty())
        model.onEvent(WorktreePickerEvent.Remove)
        advanceUntilIdle()
        assertEquals(listOf("/trees/discovered"), worktrees.removed)
        assertFalse("/trees/discovered" in model.state.value.choices)
    }

    @Test
    fun `force requires an explicit refusal followed by an exact name confirmation`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo/feature/subdir"))
        advanceUntilIdle()
        model.onEvent(WorktreePickerEvent.RequestForceRemove)
        model.onEvent(WorktreePickerEvent.ForceRemove("release"))
        assertTrue(worktrees.removalAttempts.isEmpty())

        worktrees.refusal = OpenCodeError.WorktreeRemovalBlocked()
        model.onEvent(WorktreePickerEvent.RequestRemove("/trees/release"))
        model.onEvent(WorktreePickerEvent.Remove)
        advanceUntilIdle()
        assertEquals("/trees/release", model.state.value.forceCandidate)
        model.onEvent(WorktreePickerEvent.ForceRemove("release"))
        model.onEvent(WorktreePickerEvent.RequestForceRemove)
        model.onEvent(WorktreePickerEvent.ForceRemove("Release"))
        model.onEvent(WorktreePickerEvent.ForceRemove("release "))
        model.onEvent(WorktreePickerEvent.DismissDialog)
        model.onEvent(WorktreePickerEvent.ForceRemove("release"))
        assertEquals(listOf(Triple("server", "/trees/release", false)), worktrees.removalAttempts)

        model.onEvent(WorktreePickerEvent.RequestForceRemove)
        model.onEvent(WorktreePickerEvent.ForceRemove("release"))
        advanceUntilIdle()
        assertEquals(Triple("server", "/trees/release", true), worktrees.removalAttempts.last())
        assertEquals(listOf("/trees/release"), worktrees.removed)
        assertNull(model.state.value.forceCandidate)
    }

    @Test
    fun `generic failure and stale refusal cannot unlock force`() = runTest(main.testDispatcher) {
        val model = model()
        model.onEvent(WorktreePickerEvent.Open("project", "/repo"))
        advanceUntilIdle()
        worktrees.refusal = OpenCodeError.Server(400, null, "unrelated bad request")
        model.onEvent(WorktreePickerEvent.RequestRemove("/trees/release"))
        model.onEvent(WorktreePickerEvent.Remove)
        advanceUntilIdle()
        assertNull(model.state.value.forceCandidate)

        worktrees.refusal = OpenCodeError.WorktreeRemovalBlocked()
        model.onEvent(WorktreePickerEvent.RequestRemove("/trees/release"))
        model.onEvent(WorktreePickerEvent.Remove)
        advanceUntilIdle()
        assertNotNull(model.state.value.forceCandidate)
        model.onEvent(WorktreePickerEvent.Refresh)
        advanceUntilIdle()
        model.onEvent(WorktreePickerEvent.RequestForceRemove)
        model.onEvent(WorktreePickerEvent.ForceRemove("release"))
        assertNull(model.state.value.forceCandidate)
        assertFalse(worktrees.removalAttempts.any { it.third })
    }
}
