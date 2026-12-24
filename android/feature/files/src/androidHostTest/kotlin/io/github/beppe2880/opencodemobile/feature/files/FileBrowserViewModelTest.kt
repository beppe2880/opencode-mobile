package io.github.beppe2880.opencodemobile.feature.files

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.FileMatches
import io.github.beppe2880.opencodemobile.core.domain.FileProgress
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.IgnoredPaths
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.SavedListing
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.VcsBranch
import io.github.beppe2880.opencodemobile.core.domain.VcsRepository
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FileBrowserViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val original = listOf(WorkspaceEntry("docs/file_1.txt", false))
    private val updated = original + WorkspaceEntry("docs/file_2.txt", false)
    private val files = BrowserFiles(original)
    private val events = BrowserEvents()

    private val vcs = BrowserVcs()
    private val settings = BrowserSettings()
    private val queries = mutableListOf<Triple<String, String, Int>>()
    private var find: suspend (String) -> Result<List<String>> = { Result.success(listOf("src/$it.kt")) }
    private val catalog = object : CatalogRepository {
        override suspend fun agents(directory: String?) = error("Unused")
        override suspend fun models(directory: String?) = error("Unused")
        override suspend fun findFiles(directory: String, query: String, limit: Int): Result<FileMatches> {
            queries += Triple(directory, query, limit)
            return find(query).map { paths -> FileMatches(paths, limit.takeIf { paths.size >= it }) }
        }
    }

    private fun browser(folder: String = "docs") =
        FileBrowserViewModel(FileBrowserTarget("/project/worktree", folder), files, events, catalog, vcs, settings, main.testDispatcher, clock = { 1_000L })

    @Test
    fun `the saved listing shows while the server is asked, then the server's replaces it`() = runTest(main.testDispatcher) {
        files.saved = SavedListing(original, savedAt = 500)
        val pending = CompletableDeferred<Result<List<WorkspaceEntry>>>()
        files.listing = { pending.await() }
        val browser = browser()
        runCurrent()
        assertEquals(original, browser.state.value.entries)
        assertEquals(500L, browser.state.value.savedAt)
        assertTrue(browser.state.value.loading)
        assertFalse(browser.state.value.offline)

        pending.complete(Result.success(updated))
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertNull(browser.state.value.savedAt)
        assertFalse(browser.state.value.loading)
    }

    @Test
    fun `an unreachable server shows the saved listing as offline and refreshes on reconnect`() = runTest(main.testDispatcher) {
        files.saved = SavedListing(original, savedAt = 500)
        files.listing = { Result.failure(OpenCodeError.Unreachable("offline")) }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        assertEquals(original, browser.state.value.entries)
        assertTrue(browser.state.value.offline)
        assertEquals(500L, browser.state.value.savedAt)
        assertNull(browser.state.value.error)

        files.listing = { Result.success(updated) }
        events.events.emit(ServerEvent.Connected)
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertFalse(browser.state.value.offline)
    }

    @Test
    fun `while the stream is down the saved listing is labelled offline at once`() = runTest(main.testDispatcher) {
        files.saved = SavedListing(original, savedAt = 500)
        events.connection.value = ConnectionState.Reconnecting
        files.listing = { CompletableDeferred<Result<List<WorkspaceEntry>>>().await() }
        val browser = browser()
        runCurrent()
        assertEquals(original, browser.state.value.entries)
        assertTrue(browser.state.value.offline)
    }

    @Test
    fun `an unreachable server without a saved listing shows the offline state, not an error`() = runTest(main.testDispatcher) {
        files.listing = { Result.failure(OpenCodeError.Unreachable("offline")) }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        assertNull(browser.state.value.entries)
        assertNull(browser.state.value.error)
        assertTrue(browser.state.value.offline)
        assertFalse(browser.state.value.loading)

        files.listing = { Result.success(updated) }
        events.events.emit(ServerEvent.Connected)
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertFalse(browser.state.value.offline)
    }

    @Test
    fun `a folder the server no longer has drops its saved listing for the error`() = runTest(main.testDispatcher) {
        files.saved = SavedListing(original, savedAt = 500)
        files.listing = { Result.failure(OpenCodeError.NotFound("Deleted")) }
        val browser = browser()
        runCurrent()
        assertNull(browser.state.value.entries)
        assertNotNull(browser.state.value.error)
        assertFalse(browser.state.value.offline)
    }

    @Test
    fun `a watched file added to or removed from the folder reloads it`() = runTest(main.testDispatcher) {
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        fun change(file: String, kind: ServerEvent.FileChanged.Kind) = ServerEvent.FileChanged("/project/worktree", file, kind)

        events.events.emit(change("/project/worktree/docs/notes.md", ServerEvent.FileChanged.Kind.Changed))
        events.events.emit(change("/project/worktree/src/new.kt", ServerEvent.FileChanged.Kind.Added))
        runCurrent()
        assertEquals(1, files.requests.size)

        files.listing = { Result.success(updated) }
        events.events.emit(change("/project/worktree/docs/file_2.txt", ServerEvent.FileChanged.Kind.Added))
        runCurrent()
        assertEquals(2, files.requests.size)
        assertEquals(updated, browser.state.value.entries)

        // Hidden, the change waits for the browser to show again.
        browser.onEvent(FileBrowserEvent.VisibilityChanged(false))
        events.events.emit(change("/project/worktree/docs/file_2.txt", ServerEvent.FileChanged.Kind.Removed))
        runCurrent()
        assertEquals(2, files.requests.size)
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        assertEquals(3, files.requests.size)
    }

    @Test
    fun `only additions and removals right in the folder change its listing`() {
        val target = FileBrowserTarget("/repo/", "src")
        fun changes(file: String, kind: ServerEvent.FileChanged.Kind = ServerEvent.FileChanged.Kind.Added, location: String? = "/repo") =
            changesListing(ServerEvent.FileChanged(location, file, kind), target)
        assertTrue(changes("/repo/src/a.kt"))
        assertTrue(changes("/repo/src/a.kt", ServerEvent.FileChanged.Kind.Removed))
        assertTrue(changes("src/a.kt"))
        assertTrue(changes("/repo/src/a.kt", location = "/elsewhere"))
        assertFalse(changes("/repo/src/a.kt", ServerEvent.FileChanged.Kind.Changed))
        assertFalse(changes("/repo/src/deep/a.kt"))
        assertFalse(changes("/repo/a.kt"))
        assertFalse(changes("/repo2/src/a.kt"))
        assertFalse(changes("src/a.kt", location = "/elsewhere"))
        assertTrue(changesListing(ServerEvent.FileChanged("/repo", "/repo/a.kt", ServerEvent.FileChanged.Kind.Added), FileBrowserTarget("/repo", "")))
    }

    @Test
    fun `fuzzy hits filling the main search hide the limit hint`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(WorkspaceEntry("docs/mainline.txt", false))) }
        val other = listOf("src/main/kotlin/Main.kt", "app/src/main/AppMain.kt")
        find = { Result.success(listOf("docs/mainline.txt") + other + List(47) { "many/widget_$it.txt" }) }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("main"))
        advanceTimeBy(301)
        val result = requireNotNull(browser.state.value.search)
        assertEquals(other, result.matches.map { it.path })
        assertNull(result.reachedLimit)
    }

    @Test
    fun `the cap survives local deduplication but clears on a new query`() = runTest(main.testDispatcher) {
        find = { Result.success(listOf("docs/file_1.txt") + List(49) { "src/File$it.kt" }) }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("file"))
        advanceTimeBy(301)
        val result = requireNotNull(browser.state.value.search)
        assertEquals(50, result.reachedLimit)
        assertEquals(49, result.matches.size)
        assertFalse(result.noMatches)

        find = { Result.success(emptyList()) }
        browser.onEvent(FileBrowserEvent.QueryChanged("missing"))
        runCurrent()
        assertNull(browser.state.value.search?.reachedLimit)
        assertFalse(requireNotNull(browser.state.value.search).noMatches)
        advanceTimeBy(301)
        assertTrue(requireNotNull(browser.state.value.search).noMatches)
    }

    @Test
    fun `a failed worktree search is not an empty result`() = runTest(main.testDispatcher) {
        find = { Result.failure(OpenCodeError.Unreachable("offline")) }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("missing"))
        advanceTimeBy(301)
        val result = requireNotNull(browser.state.value.search)
        assertNotNull(result.error)
        assertFalse(result.noMatches)
    }

    @Test
    fun `typing filters immediately but only searches the worktree for the last term`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(original + WorkspaceEntry("docs/other.txt", false)) }
        find = { Result.success(listOf("docs/file_1.txt", "src/File.kt", "settings.gradle.kts")) }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("fi"))
        advanceTimeBy(200)
        browser.onEvent(FileBrowserEvent.QueryChanged(" File "))
        runCurrent()
        val search = requireNotNull(browser.state.value.search)
        assertEquals(" File ", search.query)
        assertEquals(original, search.local)
        assertTrue(queries.isEmpty())
        advanceTimeBy(301)
        assertEquals(listOf(Triple("/project/worktree", "File", 50)), queries)
        val result = WorkspaceEntry("src/File.kt", false)
        assertEquals(listOf(result), browser.state.value.search?.matches)
        browser.onEvent(FileBrowserEvent.Open(result))
        browser.onEvent(FileBrowserEvent.VisibilityChanged(false))
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        assertEquals(listOf(result), browser.state.value.search?.matches)
        files.listing = { Result.success(updated) }
        browser.onEvent(FileBrowserEvent.Reload)
        advanceTimeBy(301)
        assertEquals(updated, browser.state.value.search?.local)
        assertEquals(listOf(result), browser.state.value.search?.matches)
        browser.onEvent(FileBrowserEvent.Back)
        assertNull(browser.state.value.search)
        assertEquals(updated, browser.state.value.entries)
    }

    @Test
    fun `a changed query drops stale rows and publishes local matches before the server replies`() = runTest(main.testDispatcher) {
        val browser = browser()
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("old"))
        advanceTimeBy(301)
        assertEquals("src/old.kt", browser.state.value.search?.matches?.single()?.path)

        val pending = CompletableDeferred<Result<List<String>>>()
        find = { pending.await() }
        browser.onEvent(FileBrowserEvent.QueryChanged("file"))
        assertTrue(requireNotNull(browser.state.value.search).matches.isEmpty())
        advanceTimeBy(301)
        val localOnly = requireNotNull(browser.state.value.search)
        assertEquals(original, localOnly.local)
        assertTrue(localOnly.loading)

        pending.complete(Result.success(listOf("docs/file_1.txt", "src/file.kt")))
        runCurrent()
        val complete = requireNotNull(browser.state.value.search)
        assertEquals(original, complete.local)
        assertEquals("src/file.kt", complete.matches.single().path)
        assertFalse(complete.loading)
    }

    @Test
    fun `only the name matches locally but a relative path can match across the worktree`() = runTest(main.testDispatcher) {
        val browser = browser()
        find = { Result.success(listOf("docs/file_1.txt", "docs2/file_2.txt")) }
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("DOCS/"))
        advanceTimeBy(301)
        val search = requireNotNull(browser.state.value.search)
        assertEquals(emptyList<WorkspaceEntry>(), search.local)
        assertEquals(original, search.matches)
    }

    @Test
    fun `superseded folder scans stop before walking the rest of the listing`() = runTest(main.testDispatcher) {
        lateinit var browser: FileBrowserViewModel
        var reads = 0
        val entries = object : AbstractList<WorkspaceEntry>() {
            override val size = 10_000
            override fun get(index: Int): WorkspaceEntry {
                reads++
                if (index == 10) browser.onEvent(FileBrowserEvent.QueryChanged(""))
                return WorkspaceEntry("docs/file_$index.txt", false)
            }
        }
        files.listing = { Result.success(entries) }
        browser = browser()
        runCurrent()
        // Showing the folder reads it all; only the scan is counted.
        reads = 0
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("file"))
        advanceTimeBy(301)
        assertTrue(reads in 11..12)
        assertEquals(FileSearch(), browser.state.value.search)
        assertTrue(queries.isEmpty())
    }

    @Test
    fun `clearing cancels a pending search and retry recovers without dropping the folder`() = runTest(main.testDispatcher) {
        val browser = browser()
        val pending = CompletableDeferred<Result<List<String>>>()
        find = { pending.await() }
        browser.onEvent(FileBrowserEvent.StartSearch)
        browser.onEvent(FileBrowserEvent.QueryChanged("old"))
        advanceTimeBy(301)
        browser.onEvent(FileBrowserEvent.QueryChanged(" "))
        pending.complete(Result.success(listOf("old.kt")))
        runCurrent()
        assertEquals(FileSearch(" "), browser.state.value.search)
        find = { Result.failure(OpenCodeError.Unreachable("offline")) }
        browser.onEvent(FileBrowserEvent.QueryChanged("file"))
        advanceTimeBy(301)
        assertNotNull(browser.state.value.search?.error)
        assertEquals(original, browser.state.value.entries)
        find = { Result.success(listOf("src/file.kt")) }
        browser.onEvent(FileBrowserEvent.RetrySearch)
        runCurrent()
        assertNull(browser.state.value.search?.error)
        assertEquals("src/file.kt", browser.state.value.search?.matches?.single()?.path)
    }

    @Test
    fun `failed network refresh keeps the listing and reconnect refreshes the same folder`() = runTest(main.testDispatcher) {
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()

        events.connection.value = ConnectionState.Reconnecting
        files.listing = { Result.failure(OpenCodeError.Unreachable("offline")) }
        browser.onEvent(FileBrowserEvent.Reload)
        runCurrent()
        assertEquals(original, browser.state.value.entries)
        assertTrue(browser.state.value.offline)
        assertFalse(browser.state.value.refreshFailed)
        assertEquals(1_000L, browser.state.value.savedAt)
        assertNull(browser.state.value.error)

        files.listing = { Result.success(updated) }
        events.connection.value = ConnectionState.Connected
        events.events.emit(ServerEvent.Connected)
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertFalse(browser.state.value.offline)
        assertNull(browser.state.value.savedAt)
        assertEquals(List(3) { "/project/worktree" to "docs" }, files.requests)
    }

    @Test
    fun `a reconnect during an in-flight refresh is honored when the browser becomes visible`() = runTest(main.testDispatcher) {
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()

        val pending = CompletableDeferred<Result<List<WorkspaceEntry>>>()
        files.listing = { pending.await() }
        browser.onEvent(FileBrowserEvent.Reload)
        runCurrent()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(false))
        events.events.emit(ServerEvent.Connected)
        runCurrent()
        pending.complete(Result.failure(OpenCodeError.Unreachable("offline")))
        runCurrent()
        assertEquals(original, browser.state.value.entries)
        assertEquals(2, files.requests.size)

        files.listing = { Result.success(updated) }
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertEquals(3, files.requests.size)
    }

    @Test
    fun `a deleted folder shows an error without keeping its old entries or retrying on reconnect`() = runTest(main.testDispatcher) {
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        files.listing = { Result.failure(OpenCodeError.NotFound("Deleted")) }

        browser.onEvent(FileBrowserEvent.Reload)
        runCurrent()
        events.events.emit(ServerEvent.Connected)
        runCurrent()

        assertNull(browser.state.value.entries)
        assertNotNull(browser.state.value.error)
        assertFalse(browser.state.value.refreshFailed)
        assertEquals(2, files.requests.size)
    }

    @Test
    fun `a gateway failure keeps the listing and can recover without a new stream connection`() = runTest(main.testDispatcher) {
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()

        for (status in 502..504) {
            val beforeRefresh = browser.state.value.entries
            files.listing = { Result.failure(OpenCodeError.Server(status, null, "Gateway error")) }
            browser.onEvent(FileBrowserEvent.Reload)
            runCurrent()
            assertEquals(beforeRefresh, browser.state.value.entries)
            assertTrue(browser.state.value.refreshFailed)
            assertNull(browser.state.value.error)

            files.listing = { Result.success(updated) }
            advanceTimeBy(REFRESH_RETRY_DELAY_MS)
            runCurrent()
            assertEquals(updated, browser.state.value.entries)
            assertFalse(browser.state.value.refreshFailed)
        }
        assertEquals(7, files.requests.size)
    }

    @Test
    fun `a failed file request with a healthy stream only retries once`() = runTest(main.testDispatcher) {
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        files.listing = { Result.failure(OpenCodeError.Unreachable("request timed out")) }

        browser.onEvent(FileBrowserEvent.Reload)
        runCurrent()
        advanceTimeBy(REFRESH_RETRY_DELAY_MS)
        runCurrent()
        advanceTimeBy(REFRESH_RETRY_DELAY_MS * 10)
        runCurrent()

        assertEquals(3, files.requests.size)
        assertEquals(original, browser.state.value.entries)
        assertTrue(browser.state.value.offline)
    }

    @Test
    fun `the folder shows Git's changes of its files and of its subfolders`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(WorkspaceEntry("src/ui", true), WorkspaceEntry("src/Main.kt", false))) }
        val changed = FileChange("src/Main.kt", FileChangeKind.Modified, 2, 1)
        val deep = FileChange("src/ui/Button.kt", FileChangeKind.Added, 9, 0)
        val gone = FileChange("src/Old.kt", FileChangeKind.Deleted, 0, 4)
        vcs.changes = Result.success(listOf(changed, deep, gone, FileChange("README.md", FileChangeKind.Modified, 1, 1)))
        val browser = browser("src")
        runCurrent()

        val changes = browser.state.value.changes
        assertEquals(mapOf("src/Main.kt" to changed, "src/Old.kt" to gone), changes.files)
        assertEquals(setOf("src/ui"), changes.folders)
        assertEquals(listOf(gone), browser.state.value.deleted)
    }

    @Test
    fun `opening a file says how it changed, also from the search of other folders`() = runTest(main.testDispatcher) {
        files.listing = {
            Result.success(listOf(WorkspaceEntry("src/Main.kt", false), WorkspaceEntry("src/Back.kt", false), WorkspaceEntry("src/Same.kt", false)))
        }
        vcs.changes = Result.success(
            listOf(
                FileChange("src/Main.kt", FileChangeKind.Modified, 2, 1),
                // Deleted in Git, but written again: it can be read.
                FileChange("src/Back.kt", FileChangeKind.Deleted, 0, 4),
                FileChange("src/Old.kt", FileChangeKind.Deleted, 0, 4),
                FileChange("docs/New.md", FileChangeKind.Added, 9, 0),
            ),
        )
        val browser = browser("src")
        runCurrent()

        val expected = mapOf(
            "src/Main.kt" to FileChangeKind.Modified,
            "src/Back.kt" to FileChangeKind.Modified,
            "src/Old.kt" to FileChangeKind.Deleted,
            "docs/New.md" to FileChangeKind.Added,
            "src/Same.kt" to null,
        )
        for ((path, change) in expected) {
            val entry = WorkspaceEntry(path, false)
            browser.onEvent(FileBrowserEvent.Open(entry))
            assertEquals(FileBrowserEffect.Open(entry, change), browser.effect.first())
        }
    }

    @Test
    fun `without Git's status files open as unchanged ones`() = runTest(main.testDispatcher) {
        vcs.changes = Result.failure(OpenCodeError.Server(500, null, "git failed"))
        val browser = browser()
        runCurrent()
        browser.onEvent(FileBrowserEvent.Open(original.single()))
        assertEquals(FileBrowserEffect.Open(original.single(), null), browser.effect.first())
    }

    @Test
    fun `marks that fail to refresh are cleared, not kept stale`() = runTest(main.testDispatcher) {
        val gone = FileChange("docs/file_2.txt", FileChangeKind.Deleted, 0, 3)
        vcs.changes = Result.success(listOf(FileChange("docs/file_1.txt", FileChangeKind.Modified, 1, 0), gone))
        val browser = browser()
        runCurrent()
        assertEquals(listOf(gone), browser.state.value.deleted)

        // The file is restored, but Git's status fails this time: neither mark may stay.
        files.listing = { Result.success(updated) }
        vcs.changes = Result.failure(OpenCodeError.Unreachable("offline"))
        browser.onEvent(FileBrowserEvent.Reload)
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertEquals(FolderChanges.None, browser.state.value.changes)
        assertEquals(emptyList<FileChange>(), browser.state.value.deleted)
    }

    @Test
    fun `without Git's changes the folder still lists, and reload asks again`() = runTest(main.testDispatcher) {
        vcs.changes = Result.failure(OpenCodeError.Unreachable("offline"))
        val browser = browser()
        runCurrent()
        assertEquals(original, browser.state.value.entries)
        assertEquals(FolderChanges.None, browser.state.value.changes)

        vcs.changes = Result.success(listOf(FileChange("docs/file_1.txt", FileChangeKind.Modified, 1, 0)))
        browser.onEvent(FileBrowserEvent.Reload)
        runCurrent()
        assertEquals(2, vcs.asked)
        assertNotNull(browser.state.value.changes.files["docs/file_1.txt"])
        // A refresh keeps the marks until the new ones arrive.
        browser.onEvent(FileBrowserEvent.Reload)
        assertNotNull(browser.state.value.changes.files["docs/file_1.txt"])
    }

    @Test
    fun `a deleted file the listing still has is marked, not shown twice`() {
        val gone = FileChange("a.kt", FileChangeKind.Deleted, 0, 3)
        val changes = FolderChanges.of("", listOf(gone))
        assertTrue(changes.deleted(listOf(WorkspaceEntry("a.kt", false))).isEmpty())
        assertEquals(listOf(gone), changes.deleted(emptyList()))
    }

    private fun folder(path: String) = WorkspaceEntry(path, true)
    private fun file(path: String) = WorkspaceEntry(path, false)
    private fun FileBrowserViewModel.labels() = state.value.rows.map { it.label }

    @Test
    fun `hidden and ignored entries are left out unless they changed, and the toggle is remembered`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(folder("node_modules"), folder(".github"), folder("src"), file(".env"), file(".editorconfig"))) }
        files.ignored = { Result.success(IgnoredPaths(setOf("node_modules", ".env"))) }
        vcs.changes = Result.success(
            listOf(FileChange(".editorconfig", FileChangeKind.Modified, 1, 0), FileChange(".github/workflows/ci.yml", FileChangeKind.Added, 3, 0)),
        )
        val browser = browser("")
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        assertEquals(listOf(".github", "src", ".editorconfig"), browser.labels())
        assertEquals(2, browser.state.value.hiddenCount)

        browser.onEvent(FileBrowserEvent.ToggleHidden)
        runCurrent()
        assertTrue(settings.settings.value.showHiddenFiles)
        assertEquals(5, browser.state.value.rows.size)
        assertEquals(0, browser.state.value.hiddenCount)
        assertEquals(listOf("node_modules", ".env"), browser.state.value.rows.filter { it.hidden }.map { it.label })
    }

    @Test
    fun `the folder shows before Git answers what it ignores, and without an answer hides only dotfiles`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(folder("build"), file(".env"), file("a.kt"))) }
        val answer = CompletableDeferred<Result<IgnoredPaths>>()
        files.ignored = { answer.await() }
        val browser = browser("")
        runCurrent()
        assertFalse(browser.state.value.loading)
        assertEquals(listOf("build", "a.kt"), browser.labels())
        answer.complete(Result.failure(OpenCodeError.Unreachable("offline")))
        runCurrent()
        assertEquals(listOf("build", "a.kt"), browser.labels())
        assertNull(browser.state.value.error)
    }

    @Test
    fun `chains of single folders share a row that opens the last one`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(folder("src"), folder("docs"), folder("old"))) }
        files.folders += mapOf(
            "src" to listOf(folder("src/main"), folder("src/.cache")),
            "src/main" to listOf(folder("src/main/kotlin")),
            "src/main/kotlin" to listOf(folder("src/main/kotlin/a"), folder("src/main/kotlin/b")),
            "docs" to listOf(folder("docs/guides"), file("docs/index.md")),
            "old" to listOf(folder("old/a")),
        )
        // A deleted file is part of the folder: joining would pass over it.
        vcs.changes = Result.success(listOf(FileChange("old/gone.kt", FileChangeKind.Deleted, 0, 1)))
        val browser = browser("")
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        assertEquals(listOf("src/main/kotlin", "docs", "old"), browser.labels())
        assertEquals(folder("src/main/kotlin"), browser.state.value.rows.first().target)

        // The hidden folder counts once it is shown.
        browser.onEvent(FileBrowserEvent.ToggleHidden)
        runCurrent()
        assertEquals("src", browser.labels().first())

        settings.update { AppSettings(joinSingleFolders = false) }
        runCurrent()
        assertEquals(listOf("src", "docs", "old"), browser.labels())
    }

    @Test
    fun `looking for chains never delays the folder and is limited`() = runTest(main.testDispatcher) {
        val many = List(200) { folder("f$it") }
        files.listing = { Result.success(many) }
        many.forEach { files.folders[it.path] = listOf(folder("${it.path}/x"), file("${it.path}/y")) }
        val answer = CompletableDeferred<Result<IgnoredPaths>>()
        files.ignored = { answer.await() }
        val browser = browser("")
        runCurrent()
        assertEquals(200, browser.state.value.rows.size)
        assertEquals(0, files.peeks.size)
        answer.complete(Result.success(IgnoredPaths()))
        runCurrent()
        assertEquals(MAX_PEEKS, files.peeks.size)
        assertEquals("f0", files.peeks.first())
    }

    @Test
    fun `a file added inside a chain splits it`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(folder("src"))) }
        files.folders += mapOf("src" to listOf(folder("src/main")), "src/main" to listOf(file("src/main/a.kt")))
        val browser = browser("")
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        assertEquals(listOf("src/main"), browser.labels())
        val peeks = files.peeks.size

        files.folders["src"] = listOf(folder("src/main"), file("src/new.kt"))
        events.events.emit(ServerEvent.FileChanged("/project/worktree", "/project/worktree/src/new.kt", ServerEvent.FileChanged.Kind.Added))
        runCurrent()
        assertEquals(listOf("src"), browser.labels())
        assertEquals(peeks + 1, files.peeks.size)
    }

    @Test
    fun `many files created at once ask Git one at a time and once more at the end`() = runTest(main.testDispatcher) {
        var asked = 0
        val first = CompletableDeferred<Unit>()
        files.ignored = {
            asked++
            first.await()
            Result.success(IgnoredPaths(setOf("docs/file_$asked.txt")))
        }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        repeat(30) {
            events.events.emit(ServerEvent.FileChanged("/project/worktree", "/project/worktree/docs/n$it", ServerEvent.FileChanged.Kind.Added))
            runCurrent()
        }
        assertEquals(1, asked)
        first.complete(Unit)
        runCurrent()
        assertEquals(2, asked)
        assertEquals(IgnoredPaths(setOf("docs/file_2.txt")), browser.state.value.ignored)
    }

    @Test
    fun `a file created while the listing is on its way lists the folder once more`() = runTest(main.testDispatcher) {
        val pending = CompletableDeferred<Result<List<WorkspaceEntry>>>()
        files.listing = { if (files.requests.size == 1) pending.await() else Result.success(updated) }
        val browser = browser()
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        repeat(3) {
            events.events.emit(ServerEvent.FileChanged("/project/worktree", "/project/worktree/docs/file_2.txt", ServerEvent.FileChanged.Kind.Added))
        }
        pending.complete(Result.success(original))
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertEquals(2, files.requests.size)
    }

    @Test
    fun `opening a folder, showing it again and toggling ask nothing twice`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(folder("src"), folder(".github"), folder("docs"))) }
        files.folders += mapOf("src" to listOf(folder("src/main")), ".github" to listOf(folder(".github/workflows")))
        var asked = 0
        files.ignored = { Result.success(IgnoredPaths()).also { asked++ } }
        val browser = browser("")
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        events.events.emit(ServerEvent.Connected)
        runCurrent()
        assertEquals(listOf("docs", "src", "src/main"), files.peeks.sorted())

        browser.onEvent(FileBrowserEvent.VisibilityChanged(false))
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        repeat(4) {
            browser.onEvent(FileBrowserEvent.ToggleHidden)
            runCurrent()
        }
        // Only what the toggle brought in is looked into, once.
        assertEquals(listOf(".github", ".github/workflows", "docs", "src", "src/main"), files.peeks.sorted())
        assertEquals(1, asked)
        assertEquals(1, files.requests.size)
        assertEquals(1, vcs.asked)
    }

    @Test
    fun `toggling fast waits for the requests on their way, and a change meanwhile asks again`() = runTest(main.testDispatcher) {
        files.listing = { Result.success(listOf(folder("src"), folder(".github"))) }
        files.folders += mapOf("src" to listOf(folder("src/main")), ".github" to listOf(folder(".github/workflows")))
        val slow = CompletableDeferred<Unit>()
        files.peeking = { slow.await() }
        val browser = browser("")
        browser.onEvent(FileBrowserEvent.VisibilityChanged(true))
        runCurrent()
        repeat(5) {
            browser.onEvent(FileBrowserEvent.ToggleHidden)
            runCurrent()
        }
        assertEquals(listOf("src", ".github"), files.peeks)

        events.events.emit(ServerEvent.FileChanged("/project/worktree", "/project/worktree/src/a.kt", ServerEvent.FileChanged.Kind.Added))
        runCurrent()
        assertEquals(listOf("src", ".github", "src"), files.peeks)
        slow.complete(Unit)
        runCurrent()
        assertEquals(listOf("src/main", ".github/workflows"), browser.labels())
        assertEquals(files.peeks.distinct().size + 1, files.peeks.size)
    }

    @Test
    fun `a joined row passes every folder on the way`() {
        assertEquals(listOf("src", "src/main", "src/main/kotlin"), foldersBetween("", "src/main/kotlin"))
        assertEquals(listOf("src/main", "src/main/kotlin"), foldersBetween("src", "src/main/kotlin"))
        assertEquals(listOf("docs"), foldersBetween("", "docs"))
    }
}

private class BrowserFiles(entries: List<WorkspaceEntry>) : FileRepository {
    var listing: suspend () -> Result<List<WorkspaceEntry>> = { Result.success(entries) }
    var saved: SavedListing? = null
    val requests = mutableListOf<Pair<String, String>>()

    override suspend fun savedList(directory: String, folder: String): SavedListing? = saved

    override suspend fun list(directory: String, folder: String): Result<List<WorkspaceEntry>> {
        requests += directory to folder
        return listing()
    }

    val folders = mutableMapOf<String, List<WorkspaceEntry>>()
    val peeks = mutableListOf<String>()
    var peeking: suspend () -> Unit = {}
    var ignored: suspend () -> Result<IgnoredPaths> = { Result.success(IgnoredPaths()) }

    override suspend fun peek(directory: String, folder: String): Result<List<WorkspaceEntry>> {
        peeks += folder
        peeking()
        return Result.success(folders[folder].orEmpty())
    }

    override suspend fun ignored(directory: String, folder: String): Result<IgnoredPaths> = ignored()

    override suspend fun read(directory: String, path: String): Result<FileContent> = error("Not used by the browser")

    override suspend fun localCopy(
        directory: String,
        path: String,
        content: String?,
        maxBytes: Long,
        onProgress: (FileProgress) -> Unit,
    ): Result<String> = error("Not used by the browser")
}

private class BrowserSettings : SettingsRepository {
    override val settings = MutableStateFlow(AppSettings())
    override suspend fun update(transform: (AppSettings) -> AppSettings) = settings.update(transform)
}

private class BrowserEvents : EventRepository {
    override val connection = MutableStateFlow(ConnectionState.Connected)
    override val events = MutableSharedFlow<ServerEvent>()
}

private class BrowserVcs : VcsRepository {
    var changes: Result<List<FileChange>> = Result.success(emptyList())
    var asked = 0
    override suspend fun branch(directory: String): Result<VcsBranch?> = Result.success(null)
    override suspend fun changedFiles(directory: String): Result<List<String>> = Result.success(emptyList())
    override suspend fun workingChanges(directory: String): Result<List<FileDiff>> = Result.success(emptyList())
    override suspend fun fileChanges(directory: String): Result<List<FileChange>> {
        asked++
        return changes
    }
}
