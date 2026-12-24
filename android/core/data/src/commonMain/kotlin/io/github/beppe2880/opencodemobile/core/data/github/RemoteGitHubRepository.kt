package io.github.beppe2880.opencodemobile.core.data.github

import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.data.shell.FinishedCommand
import io.github.beppe2880.opencodemobile.core.data.shell.ShellCommands
import io.github.beppe2880.opencodemobile.core.domain.GitHubClone
import io.github.beppe2880.opencodemobile.core.domain.GitHubNames
import io.github.beppe2880.opencodemobile.core.domain.GitHubProject
import io.github.beppe2880.opencodemobile.core.domain.GitHubRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubSignIn
import io.github.beppe2880.opencodemobile.core.domain.GitHubStatus
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Runs `gh` and `git` with the server's shell API. The commands hold no shell syntax beyond double
 * quotes, so they work in any shell, and nothing the user typed but names [GitHubNames] accepts.
 */
internal class RemoteGitHubRepository(
    private val clients: OpenCodeClients,
    pollMillis: Long = 700,
) : GitHubRepository {

    private val commands = ShellCommands(clients, pollMillis)

    private class User(val login: String, val id: String, val name: String?)

    private val _known = MutableStateFlow<Map<String, GitHubStatus>>(emptyMap())
    override val known: StateFlow<Map<String, GitHubStatus>> = _known.asStateFlow()

    override suspend fun status(): Result<GitHubStatus> = resultOf {
        val server = clients.activeIdOrNull()
        readStatus().also { status -> if (server != null) _known.update { it + (server to status) } }
    }

    private suspend fun readStatus(): GitHubStatus {
        val done = commands.run("gh api user", QUICK_MILLIS)
        val user = user(done)
        return when {
            user != null -> GitHubStatus.SignedIn(user.login)
            done.exit == EXIT_SIGNED_OUT || "HTTP 401" in done.output -> GitHubStatus.SignedOut
            done.exit == EXIT_NOT_FOUND || MISSING.any { it in done.output } -> GitHubStatus.Missing
            else -> throw failure(done)
        }
    }

    /** The answer of `gh api user`; null when it failed. */
    private fun user(done: FinishedCommand): User? {
        if (done.exit != 0) return null
        val json = Json.parseToJsonElement(done.output) as JsonObject
        return User(
            login = json.getValue("login").jsonPrimitive.content,
            id = json.getValue("id").jsonPrimitive.content,
            name = json["name"]?.jsonPrimitive?.contentOrNull,
        )
    }

    override fun signIn(): Flow<GitHubSignIn> = flow {
        var shown = false
        // Adds `workflow` to gh's own scopes: without it GitHub refuses pushes that touch Actions files.
        val done = commands.run("gh auth login --hostname github.com --git-protocol https --web --scopes workflow", SIGN_IN_MILLIS) { output ->
            val code = CODE.find(output)?.value
            val url = DEVICE_URL.find(output)?.value
            if (!shown && code != null && url != null) {
                shown = true
                emit(GitHubSignIn.Code(code, url))
            }
        }
        if (done.exit != 0) throw failure(done)
        prepareGit()
        emit(GitHubSignIn.Done)
    }

    override suspend fun signOut(login: String): Result<Unit> = resultOf {
        require(LOGIN.matches(login))
        val done = commands.run("gh auth logout --hostname github.com --user $login", QUICK_MILLIS)
        if (done.exit != 0) throw failure(done)
    }

    override suspend fun projects(): Result<List<GitHubProject>> = resultOf {
        val done = commands.run("gh api \"user/repos?per_page=100&sort=pushed\" --jq \".[] | [.full_name, .private, .description] | @json\"", QUICK_MILLIS)
        if (done.exit != 0) throw failure(done)
        done.output.lineSequence().filter { it.startsWith("[") }.map { line ->
            val row = Json.parseToJsonElement(line) as JsonArray
            GitHubProject(row[0].jsonPrimitive.content, row[2].jsonPrimitive.contentOrNull?.ifBlank { null }, row[1].jsonPrimitive.booleanOrNull == true)
        }.toList()
    }

    override suspend fun clone(fullName: String, parent: String): Result<GitHubClone> = resultOf {
        require(GitHubNames.isValid(fullName))
        // Also after a sign-in the app did not see end.
        prepareGit()
        val path = ServerPaths.child(parent, fullName.substringAfter('/'))
        val done = commands.run("gh repo clone $fullName", CLONE_MILLIS, directory = parent)
        if ("already exists and is not an empty directory" in done.output) return@resultOf GitHubClone(path, alreadyThere = true)
        if (done.exit != 0) throw failure(done)
        GitHubClone(path)
    }

    /** Pushes and pulls use the sign-in, and commits carry the user's name unless Git already has one. */
    private suspend fun prepareGit() {
        commands.run("gh auth setup-git --hostname github.com", QUICK_MILLIS)
        if (commands.run("git config --global user.email", QUICK_MILLIS).exit == 0) return
        val user = user(commands.run("gh api user", QUICK_MILLIS)) ?: return
        if (!LOGIN.matches(user.login) || user.id.any { !it.isDigit() }) return
        val name = user.name?.takeIf { name -> name.isNotBlank() && name.all { it.isLetterOrDigit() || it in " .-" } } ?: user.login
        commands.run("git config --global user.name \"$name\"", QUICK_MILLIS)
        // GitHub's private address: it links commits to the account without publishing the real one.
        commands.run("git config --global user.email \"${user.id}+${user.login}@users.noreply.github.com\"", QUICK_MILLIS)
    }

    /** What `gh` said last, which is where it puts the reason. No HTTP status: the server itself answered. */
    private fun failure(done: FinishedCommand): OpenCodeError =
        OpenCodeError.Server(0, null, done.output.lines().lastOrNull { it.isNotBlank() }?.trim()?.take(200) ?: "gh: exit ${done.exit}")

    private companion object {
        /** `gh` exits with 4 when it needs a sign-in, a POSIX shell with 127 without the command. */
        const val EXIT_SIGNED_OUT = 4
        const val EXIT_NOT_FOUND = 127
        val MISSING = listOf("command not found", "is not recognized")
        val CODE = Regex("\\b[0-9A-Z]{4}-[0-9A-Z]{4}\\b")
        val DEVICE_URL = Regex("https://github\\.com/login/device\\b")
        val LOGIN = Regex("[A-Za-z0-9][A-Za-z0-9-]*")
        const val QUICK_MILLIS = 60_000L

        /** GitHub's codes last 15 minutes. */
        const val SIGN_IN_MILLIS = 16 * 60_000L
        const val CLONE_MILLIS = 20 * 60_000L
    }
}
