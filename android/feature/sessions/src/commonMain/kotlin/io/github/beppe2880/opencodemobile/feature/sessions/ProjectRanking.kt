package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ProjectFolderKind
import io.github.beppe2880.opencodemobile.core.domain.ProjectFolders
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.Session

/** "Most used this week": the root sessions of the last seven days count. */
internal const val PROJECT_USE_WINDOW_MS = 7 * 24 * 3_600_000L

/** How much a project directory was used: root sessions updated in the window, and the latest update of any of its sessions. */
@Immutable
data class ProjectUse(val recentSessions: Int, val latest: Long)

/** [ProjectUse] of each directory ([directoryKey]) among the root [sessions]; the window starts at [since] (epoch millis). */
internal fun projectUse(sessions: List<Session>, since: Long): Map<String, ProjectUse> {
    val use = HashMap<String, ProjectUse>()
    sessions.forEach { session ->
        if (session.parentId != null) return@forEach
        val key = directoryKey(session.directory)
        val current = use[key] ?: ProjectUse(0, Long.MIN_VALUE)
        use[key] = ProjectUse(
            recentSessions = current.recentSessions + if (session.updatedAt >= since) 1 else 0,
            latest = maxOf(current.latest, session.updatedAt),
        )
    }
    return use
}

/**
 * [projects] in the order of [sort]: [ProjectSort.MostUsed] puts the projects with more root sessions
 * in the window first, then the latest activity, then the project's own update time (projects without
 * recent sessions); [ProjectSort.Recent] orders by the latest session or project update;
 * [ProjectSort.Name] by display name, ignoring case. Ties keep the order of [projects].
 */
internal fun sortProjects(projects: List<Project>, sort: ProjectSort, use: Map<String, ProjectUse>): List<Project> {
    fun use(project: Project) = use[directoryKey(project.directory)]
    return when (sort) {
        ProjectSort.MostUsed -> projects.sortedWith(
            compareByDescending<Project> { use(it)?.recentSessions ?: 0 }
                .thenByDescending { project -> use(project)?.takeIf { it.recentSessions > 0 }?.latest ?: Long.MIN_VALUE }
                .thenByDescending { it.updatedAt },
        )
        ProjectSort.Recent -> projects.sortedByDescending { maxOf(use(it)?.latest ?: Long.MIN_VALUE, it.updatedAt) }
        ProjectSort.Name -> projects.sortedWith(compareBy<Project> { it.displayName.lowercase() }.thenBy { it.directory })
    }
}

/**
 * The projects of the New session sheet, each in one group, in the order of the options:
 * [shown] are listed, [byRule] are temporary folders and worktrees the options leave out (found by
 * the search and under their own footer), [byHand] are hidden on this device.
 */
@Immutable
internal data class SheetProjects(
    val shown: List<Project>,
    val byRule: List<Project>,
    val byHand: List<Project>,
    /** The kinds of [byRule], which name its footer. */
    val ruleKinds: Set<ProjectFolderKind>,
)

/**
 * Splits [projects] for the New session sheet. [hidden] are the directories hidden on this device;
 * [serverTemp] is the server's temp folder ([ProjectFolders.isTemporary]). The [selectedDirectory] is
 * never left out by a rule, so the project a session starts in is always in view.
 */
internal fun sheetProjects(
    projects: List<Project>,
    hidden: Set<String>,
    options: ProjectListOptions,
    serverTemp: String?,
    use: Map<String, ProjectUse>,
    selectedDirectory: String?,
): SheetProjects {
    val selected = selectedDirectory?.takeIf { it.isNotBlank() }?.let(::directoryKey)
    val shown = mutableListOf<Project>()
    val byRule = mutableListOf<Project>()
    val byHand = mutableListOf<Project>()
    val kinds = mutableSetOf<ProjectFolderKind>()
    sortProjects(projects, options.sort, use).forEach { project ->
        if (project.directory in hidden) {
            byHand += project
            return@forEach
        }
        val kind = ProjectFolders.kind(project.directory, serverTemp)
        if (options.shows(kind) || directoryKey(project.directory) == selected) {
            shown += project
        } else {
            byRule += project
            kinds += checkNotNull(kind)
        }
    }
    return SheetProjects(shown, byRule, byHand, kinds)
}
