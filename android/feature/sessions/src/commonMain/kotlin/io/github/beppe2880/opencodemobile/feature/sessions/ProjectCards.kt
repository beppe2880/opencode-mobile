package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.Session

/** Project cards next to the project filter; the Projects picker lists every project. */
internal const val MAX_PROJECT_CARDS = 10

/**
 * The project cards, most recent activity first: the latest update of a listed session of the
 * project ([activity]), else the project's own update time. Ties keep the order of [projects].
 */
internal fun projectCards(projects: List<Project>, activity: Map<String, Long>, limit: Int = MAX_PROJECT_CARDS): List<Project> =
    projects
        .sortedByDescending { activity[directoryKey(it.directory)] ?: it.updatedAt }
        .take(limit)

/** Latest update of the listed sessions in each directory, keyed by [directoryKey]. */
internal fun projectActivity(sessions: List<Session>): Map<String, Long> {
    val latest = HashMap<String, Long>()
    sessions.forEach { session ->
        val key = directoryKey(session.directory)
        if (session.updatedAt > (latest[key] ?: Long.MIN_VALUE)) latest[key] = session.updatedAt
    }
    return latest
}

/**
 * What the running sessions of each directory (keyed by [directoryKey]) are doing; the state that
 * most needs the user wins, as in [ProjectBusy]'s order. [directories] maps session ids to directories.
 */
internal fun projectBusy(
    running: Set<String>,
    waiting: Map<String, SessionWaiting>,
    directories: Map<String, String>,
): Map<String, ProjectBusy> {
    val busy = HashMap<String, ProjectBusy>()
    running.forEach { id ->
        val key = directories[id] ?: return@forEach
        val state = when (waiting[id]) {
            SessionWaiting.Permission -> ProjectBusy.Permission
            SessionWaiting.Answer -> ProjectBusy.Answer
            null -> ProjectBusy.Working
        }
        busy[key] = maxOf(state, busy[key] ?: state)
    }
    return busy
}

/** From least to most urgent: a session works, asks a question, needs a permission. */
enum class ProjectBusy { Working, Answer, Permission }

/**
 * Sessions and projects name the same folder with or without a trailing separator (`/`, or `\` on
 * Windows servers), see [ServerPaths.normalize].
 */
internal fun directoryKey(directory: String): String = ServerPaths.normalize(directory).ifEmpty { "/" }
