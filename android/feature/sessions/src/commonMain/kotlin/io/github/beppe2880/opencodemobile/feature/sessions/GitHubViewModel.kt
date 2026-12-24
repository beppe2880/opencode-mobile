package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubNames
import io.github.beppe2880.opencodemobile.core.domain.GitHubProject
import io.github.beppe2880.opencodemobile.core.domain.GitHubRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubSignIn
import io.github.beppe2880.opencodemobile.core.domain.GitHubStatus
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_folder_exists
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Immutable
data class GitHubState(
    /** Null while asking the server. */
    val status: GitHubStatus? = null,
    /** Waiting for the user to confirm this code on GitHub. */
    val code: GitHubSignIn.Code? = null,
    val signingIn: Boolean = false,
    /** Null while loading. */
    val projects: List<GitHubProject>? = null,
    val query: String = "",
    /** The folder the clone goes in. */
    val parent: String? = null,
    /** The repository being cloned. */
    val cloning: String? = null,
    val error: UiText? = null,
    /** The server is the one on this device, where only the Debian engine has `gh`. */
    val onThisDevice: Boolean = false,
) {
    val shown: List<GitHubProject> get() = projects.orEmpty().filter { it.fullName.contains(query.trim(), ignoreCase = true) }

    /** A repository typed or pasted in full that is not in the list, so any public one can be cloned. */
    val typed: String? get() = GitHubNames.parse(query)?.takeIf { name -> projects.orEmpty().none { it.fullName.equals(name, ignoreCase = true) } }
}

sealed interface GitHubEvent {
    /** The sheet opened; [directory] is the one picked for the new session. */
    data class Open(val directory: String) : GitHubEvent
    data object Close : GitHubEvent
    data object Retry : GitHubEvent
    data object SignIn : GitHubEvent
    data object CancelSignIn : GitHubEvent
    data object SignOut : GitHubEvent
    data class Query(val text: String) : GitHubEvent
    data class Clone(val fullName: String) : GitHubEvent
}

sealed interface GitHubEffect {
    data class Cloned(val path: String) : GitHubEffect
}

/** Connects GitHub on the active server and clones a repository there, see [GitHubRepository]. */
class GitHubViewModel(
    private val gitHub: GitHubRepository,
    private val catalog: CatalogRepository,
    private val servers: ServerRepository,
) : BaseViewModel<GitHubState, GitHubEvent, GitHubEffect>(GitHubState()) {

    private var job: Job? = null
    private var directory = ""

    override fun onEvent(event: GitHubEvent) {
        when (event) {
            is GitHubEvent.Open -> {
                directory = event.directory
                load()
            }
            GitHubEvent.Close -> job?.cancel()
            GitHubEvent.Retry -> load()
            GitHubEvent.SignIn -> signIn()
            GitHubEvent.CancelSignIn -> load()
            GitHubEvent.SignOut -> signOut()
            is GitHubEvent.Query -> updateState { it.copy(query = event.text, error = null) }
            is GitHubEvent.Clone -> clone(event.fullName)
        }
    }

    private fun load() {
        job?.cancel()
        updateState { GitHubState(parent = it.parent, onThisDevice = servers.activeServer.value?.isThisDevice == true) }
        job = viewModelScope.launch {
            val parent = cloneFolder()
            updateState { it.copy(parent = parent) }
            gitHub.status().fold(
                onSuccess = { status ->
                    updateState { it.copy(status = status) }
                    if (status is GitHubStatus.SignedIn) loadProjects()
                },
                onFailure = { error -> updateState { it.copy(error = error.gitHubText()) } },
            )
        }
    }

    private suspend fun loadProjects() = gitHub.projects().fold(
        onSuccess = { projects -> updateState { it.copy(projects = projects) } },
        // Any repository can still be typed.
        onFailure = { error -> updateState { it.copy(projects = emptyList(), error = error.gitHubText()) } },
    )

    /** Next to the picked project; on this device, and with nothing picked, in the folder the server runs in. */
    private suspend fun cloneFolder(): String? {
        val near = directory.trim().takeIf { ServerPaths.isAbsolute(it) && servers.activeServer.value?.isThisDevice != true }
        return near?.let(ServerPaths::parent) ?: catalog.serverDirectory().getOrNull()
    }

    private fun signIn() {
        job?.cancel()
        updateState { it.copy(signingIn = true, code = null, error = null) }
        job = viewModelScope.launch {
            gitHub.signIn()
                .catch { error -> updateState { it.copy(signingIn = false, code = null, error = error.gitHubText()) } }
                .collect { step ->
                    when (step) {
                        is GitHubSignIn.Code -> updateState { it.copy(code = step) }
                        GitHubSignIn.Done -> load()
                    }
                }
        }
    }

    private fun signOut() {
        val status = currentState.status as? GitHubStatus.SignedIn ?: return
        job?.cancel()
        job = viewModelScope.launch {
            gitHub.signOut(status.login).fold(
                onSuccess = { load() },
                onFailure = { error -> updateState { it.copy(error = error.gitHubText()) } },
            )
        }
    }

    private fun clone(fullName: String) {
        val parent = currentState.parent ?: return
        if (currentState.cloning != null) return
        job?.cancel()
        updateState { it.copy(cloning = fullName, error = null) }
        job = viewModelScope.launch {
            gitHub.clone(fullName, parent).fold(
                onSuccess = { clone ->
                    val error = UiText.Resource(Res.string.github_folder_exists, listOf(clone.path)).takeIf { clone.alreadyThere }
                    updateState { it.copy(cloning = null, error = error) }
                    if (error == null) sendEffect(GitHubEffect.Cloned(clone.path))
                },
                onFailure = { error -> updateState { it.copy(cloning = null, error = error.gitHubText()) } },
            )
        }
    }
}

/** What `gh` answered has no HTTP status and is shown as it is. */
private fun Throwable.gitHubText(): UiText = message?.takeIf { this is OpenCodeError.Server && status == 0 }?.let(UiText::Raw) ?: toUiText()
