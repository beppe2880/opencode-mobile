package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.GitHubClone
import io.github.beppe2880.opencodemobile.core.domain.GitHubProject
import io.github.beppe2880.opencodemobile.core.domain.GitHubRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubSignIn
import io.github.beppe2880.opencodemobile.core.domain.GitHubStatus
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GitHubViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class FakeGitHub(var signedIn: Boolean) : GitHubRepository {
        val confirmed = CompletableDeferred<Unit>()
        val clones = mutableListOf<Pair<String, String>>()
        var clone: Result<GitHubClone> = Result.success(GitHubClone("/work/notes"))

        override val known = MutableStateFlow(emptyMap<String, GitHubStatus>())
        override suspend fun status() = Result.success(if (signedIn) GitHubStatus.SignedIn("octocat") else GitHubStatus.SignedOut)
        override fun signIn(): Flow<GitHubSignIn> = flow {
            emit(GitHubSignIn.Code("AB12-CD34", "https://github.com/login/device"))
            confirmed.await()
            signedIn = true
            emit(GitHubSignIn.Done)
        }
        override suspend fun signOut(login: String) = Result.success(Unit)
        override suspend fun projects() = Result.success(listOf(GitHubProject("octocat/notes", null, true), GitHubProject("octocat/site", null, false)))
        override suspend fun clone(fullName: String, parent: String): Result<GitHubClone> {
            clones += fullName to parent
            return clone
        }
    }

    private fun viewModel(gitHub: FakeGitHub) = GitHubViewModel(gitHub, FakeCatalog(ownDirectory = "/srv"), FakeServers())

    @Test
    fun `the repositories show by themselves once the code is confirmed`() = runTest(main.testDispatcher) {
        val gitHub = FakeGitHub(signedIn = false)
        val viewModel = viewModel(gitHub)
        viewModel.onEvent(GitHubEvent.Open("/work/other"))
        advanceUntilIdle()
        assertEquals(GitHubStatus.SignedOut, viewModel.state.value.status)

        viewModel.onEvent(GitHubEvent.SignIn)
        advanceUntilIdle()
        assertEquals("AB12-CD34", viewModel.state.value.code?.code)

        gitHub.confirmed.complete(Unit)
        advanceUntilIdle()
        assertEquals(GitHubStatus.SignedIn("octocat"), viewModel.state.value.status)
        assertNull(viewModel.state.value.code)
        assertEquals(2, viewModel.state.value.projects?.size)
    }

    @Test
    fun `a clone lands next to the picked project`() = runTest(main.testDispatcher) {
        val gitHub = FakeGitHub(signedIn = true)
        val viewModel = viewModel(gitHub)
        viewModel.onEvent(GitHubEvent.Open("/work/other"))
        advanceUntilIdle()
        viewModel.onEvent(GitHubEvent.Clone("octocat/notes"))
        assertEquals(GitHubEffect.Cloned("/work/notes"), viewModel.effect.first())
        assertEquals(listOf("octocat/notes" to "/work"), gitHub.clones)
    }

    @Test
    fun `without a project the clone goes in the server's folder and a failure stays in the sheet`() = runTest(main.testDispatcher) {
        val gitHub = FakeGitHub(signedIn = true).apply { clone = Result.failure(OpenCodeError.Server(0, null, "Could not resolve to a Repository")) }
        val viewModel = viewModel(gitHub)
        viewModel.onEvent(GitHubEvent.Open(""))
        advanceUntilIdle()
        viewModel.onEvent(GitHubEvent.Query("https://github.com/acme/tool"))
        assertEquals("acme/tool", viewModel.state.value.typed)
        viewModel.onEvent(GitHubEvent.Clone("acme/tool"))
        advanceUntilIdle()
        assertEquals("/srv", gitHub.clones.single().second)
        assertNull(viewModel.state.value.cloning)
        assertEquals(UiText.Raw("Could not resolve to a Repository"), viewModel.state.value.error)
    }
}
