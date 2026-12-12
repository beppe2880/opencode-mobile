package io.github.beppe2880.opencodemobile.feature.files

import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.FileContent
import io.github.beppe2880.opencodemobile.core.domain.FileRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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

class FileBrowserViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val original = listOf(WorkspaceEntry("docs/file_1.txt", false))
    private val updated = original + WorkspaceEntry("docs/file_2.txt", false)
    private val files = BrowserFiles(original)
    private val events = BrowserEvents()

    private fun browser() = FileBrowserViewModel(FileBrowserTarget("/project/worktree", "docs"), files, events)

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
        assertTrue(browser.state.value.refreshFailed)
        assertNull(browser.state.value.error)

        files.listing = { Result.success(updated) }
        events.connection.value = ConnectionState.Connected
        events.events.emit(ServerEvent.Connected)
        runCurrent()
        assertEquals(updated, browser.state.value.entries)
        assertFalse(browser.state.value.refreshFailed)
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
        assertTrue(browser.state.value.refreshFailed)
    }
}

private class BrowserFiles(entries: List<WorkspaceEntry>) : FileRepository {
    var listing: suspend () -> Result<List<WorkspaceEntry>> = { Result.success(entries) }
    val requests = mutableListOf<Pair<String, String>>()

    override suspend fun list(directory: String, folder: String): Result<List<WorkspaceEntry>> {
        requests += directory to folder
        return listing()
    }

    override suspend fun read(directory: String, path: String): Result<FileContent> = error("Not used by the browser")
}

private class BrowserEvents : EventRepository {
    override val connection = MutableStateFlow(ConnectionState.Connected)
    override val events = MutableSharedFlow<ServerEvent>()
}
