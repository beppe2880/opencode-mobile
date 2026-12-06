package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ProjectWorktrees
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.WorktreeRepository
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
    private val sessions = FakeSessions(ModelRef("model", "provider"))

    @Test
    fun `search matches visible worktree names ignoring case and whitespace`() {
        val choices = listOf("/feature-parent/docs", "/trees/Feature-UI/", "C:\\trees\\release")
        assertEquals(listOf(IndexedValue(1, choices[1])), choices.matchingWorktrees(" feature "))
        assertEquals(listOf(IndexedValue(2, choices[2])), choices.matchingWorktrees("RELEASE"))
        assertEquals(choices.withIndex().toList(), choices.matchingWorktrees(" "))
        assertTrue(choices.matchingWorktrees("missing").isEmpty())
    }
    private val vcs = object : VcsRepository {
        override suspend fun branch(directory: String): Result<VcsBranch?> = when (directory) {
            "/repo" -> Result.success(VcsBranch("main", "main"))
            "/repo/feature" -> Result.success(VcsBranch("feature-login", "main"))
            else -> Result.failure(OpenCodeError.Unreachable("offline"))
        }
        override suspend fun changedFiles(directory: String): Result<List<String>> = Result.success(emptyList())
        override suspend fun workingChanges(directory: String): Result<List<FileDiff>> = Result.success(emptyList())
    }

    @Test
    fun `rows learn their branch and search matches it`() = runTest(main.testDispatcher) {
        val model = WorktreePickerViewModel(worktrees, sessions, vcs, "server")
        model.onEvent(WorktreePickerEvent.Open("project", "/repo"))
        advanceUntilIdle()
        // A failed lookup leaves the row with its folder name only.
        assertEquals(mapOf("/repo" to "main", "/repo/feature" to "feature-login"), model.state.value.branches)
        val choices = model.state.value.choices
        assertEquals(listOf(IndexedValue(1, "/repo/feature")), choices.matchingWorktrees("login", model.state.value.branches))
    }

    private val worktrees = object : WorktreeRepository {
        var inventory = ProjectWorktrees("/repo", listOf("/repo", "/repo/feature", "/trees/release"))
        var gate: CompletableDeferred<Unit>? = null
        val removed = mutableListOf<String>()
        val removalAttempts = mutableListOf<Triple<String, String, Boolean>>()
        var refusal: OpenCodeError? = null
        val requests = mutableListOf<String>()

        override suspend fun list(projectId: String): Result<ProjectWorktrees> {
            requests += "list:$projectId"
            return Result.success(inventory)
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
        val model = WorktreePickerViewModel(worktrees, sessions, vcs, "server")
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
        assertNull(model.state.value.projectId)
    }

    @Test
    fun `new checkout stays selectable after a failed session create`() = runTest(main.testDispatcher) {
        val model = WorktreePickerViewModel(worktrees, sessions, vcs, "server")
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
        val model = WorktreePickerViewModel(worktrees, sessions, vcs, "server")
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
        val model = WorktreePickerViewModel(worktrees, sessions, vcs, "server")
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
        val model = WorktreePickerViewModel(worktrees, sessions, vcs, "server")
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
        val model = WorktreePickerViewModel(worktrees, sessions, vcs, "server")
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
