package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** A repository on GitHub, named `owner/name`. */
data class GitHubProject(val fullName: String, val description: String?, val private: Boolean)

sealed interface GitHubStatus {
    /** GitHub's command line tool, `gh`, is not installed on the server. */
    data object Missing : GitHubStatus
    data object SignedOut : GitHubStatus
    data class SignedIn(val login: String) : GitHubStatus
}

sealed interface GitHubSignIn {
    /** To type at [url], which then asks the user to confirm. */
    data class Code(val code: String, val url: String) : GitHubSignIn

    /** Signed in, and Git on the server uses it. */
    data object Done : GitHubSignIn
}

/** Whether the user closed the invitation to connect GitHub above the sessions; kept on the device. */
interface GitHubNoticePreferences {
    var dismissed: Boolean
}

/** The end of a clone: its folder, which an earlier one may already have taken. */
data class GitHubClone(val path: String, val alreadyThere: Boolean = false)

/**
 * GitHub on the active server through `gh`, GitHub's official command line tool, which signs in and
 * keeps the token there: this app never sees it.
 */
interface GitHubRepository {
    /** What [status] last answered on each server, by server id; nothing before it is asked. */
    val known: StateFlow<Map<String, GitHubStatus>>

    suspend fun status(): Result<GitHubStatus>

    /** Emits the code to confirm, then [GitHubSignIn.Done]; fails when it expires or is refused. Cancelling ends the attempt. */
    fun signIn(): Flow<GitHubSignIn>

    suspend fun signOut(login: String): Result<Unit>

    /** The user's repositories, those of their organizations included, latest push first; only the first hundred. */
    suspend fun projects(): Result<List<GitHubProject>>

    /** Clones [fullName] into a new folder of [parent]. */
    suspend fun clone(fullName: String, parent: String): Result<GitHubClone>
}

object GitHubNames {
    private val FULL_NAME = Regex("[A-Za-z0-9][A-Za-z0-9-]*/[A-Za-z0-9._-]+")

    /** The `owner/name` in what the user typed or pasted, a GitHub address included; null without one. */
    fun parse(text: String): String? {
        val path = text.trim()
            .removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .removePrefix("git@github.com:").removePrefix("github.com/")
        val parts = path.split('/').filter { it.isNotEmpty() }
        if (parts.size < 2 || (parts.size > 2 && "github.com" !in text)) return null
        return "${parts[0]}/${parts[1].substringBefore('?').substringBefore('#').removeSuffix(".git")}".takeIf(::isValid)
    }

    /** Names reach a command line on the server: nothing else than GitHub's own characters. */
    fun isValid(fullName: String): Boolean = FULL_NAME.matches(fullName) && fullName.substringAfter('/').any { it != '.' }
}
