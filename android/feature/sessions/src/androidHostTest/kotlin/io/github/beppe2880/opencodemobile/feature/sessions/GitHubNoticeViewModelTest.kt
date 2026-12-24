package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.GitHubClone
import io.github.beppe2880.opencodemobile.core.domain.GitHubNoticePreferences
import io.github.beppe2880.opencodemobile.core.domain.GitHubProject
import io.github.beppe2880.opencodemobile.core.domain.GitHubRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubSignIn
import io.github.beppe2880.opencodemobile.core.domain.GitHubStatus
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GitHubNoticeViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class FakeGitHub(var answer: GitHubStatus, private val servers: FakeServers) : GitHubRepository {
        var asked = 0
        override val known = MutableStateFlow(emptyMap<String, GitHubStatus>())
        override suspend fun status(): Result<GitHubStatus> {
            asked++
            known.value += servers.activeServer.value!!.id to answer
            return Result.success(answer)
        }
        override fun signIn() = emptyFlow<GitHubSignIn>()
        override suspend fun signOut(login: String) = Result.success(Unit)
        override suspend fun projects() = Result.success(emptyList<GitHubProject>())
        override suspend fun clone(fullName: String, parent: String) = Result.success(GitHubClone(parent))
    }

    private class Preferences(override var dismissed: Boolean = false) : GitHubNoticePreferences

    private val servers = FakeServers()

    private fun thisDevice(secret: String = "x"): ServerProfile = servers.servers.value.first().copy(id = ThisDevice.SERVER_ID, secret = secret)

    @Test
    fun `it shows on this device until github is connected`() = runTest(main.testDispatcher) {
        servers.activeServer.value = thisDevice()
        val gitHub = FakeGitHub(GitHubStatus.SignedOut, servers)
        val viewModel = GitHubNoticeViewModel(gitHub, servers, Preferences())
        advanceUntilIdle()
        assertEquals(0, gitHub.asked)
        viewModel.onEvent(GitHubNoticeEvent.Shown(true))
        advanceUntilIdle()
        assertTrue(viewModel.state.value.visible)

        gitHub.answer = GitHubStatus.SignedIn("octocat")
        gitHub.status()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.visible)
        val asked = gitHub.asked
        viewModel.onEvent(GitHubNoticeEvent.Shown(false))
        advanceUntilIdle()
        viewModel.onEvent(GitHubNoticeEvent.Shown(true))
        advanceUntilIdle()
        assertEquals(asked, gitHub.asked)
    }

    @Test
    fun `it never asks other servers, or a stopped one`() = runTest(main.testDispatcher) {
        val gitHub = FakeGitHub(GitHubStatus.SignedOut, servers)
        val viewModel = GitHubNoticeViewModel(gitHub, servers, Preferences())
        viewModel.onEvent(GitHubNoticeEvent.Shown(true))
        advanceUntilIdle()
        servers.activeServer.value = thisDevice(secret = "")
        advanceUntilIdle()
        assertEquals(0, gitHub.asked)
        gitHub.answer = GitHubStatus.Missing
        servers.activeServer.value = thisDevice()
        advanceUntilIdle()
        assertEquals(1, gitHub.asked)
        // The native engine: the sheet tells to switch to Debian.
        assertTrue(viewModel.state.value.visible)
    }

    @Test
    fun `once closed it stays closed`() = runTest(main.testDispatcher) {
        servers.activeServer.value = thisDevice()
        val preferences = Preferences()
        val viewModel = GitHubNoticeViewModel(FakeGitHub(GitHubStatus.SignedOut, servers), servers, preferences)
        viewModel.onEvent(GitHubNoticeEvent.Shown(true))
        advanceUntilIdle()
        viewModel.onEvent(GitHubNoticeEvent.Dismiss)
        advanceUntilIdle()
        assertFalse(viewModel.state.value.visible)
        assertTrue(preferences.dismissed)
    }
}
