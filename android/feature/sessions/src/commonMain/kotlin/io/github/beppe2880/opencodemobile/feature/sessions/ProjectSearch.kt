package io.github.beppe2880.opencodemobile.feature.sessions

import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths

/** Projects listed before "Show all" in the New session sheet; above it the search field appears. */
internal const val COLLAPSED_PROJECTS = 5

/**
 * Projects shown in the New session sheet.
 *
 * A non-blank [query] searches all projects: every word must appear, ignoring case, in the
 * display name or the directory. Otherwise the list is collapsed to [COLLAPSED_PROJECTS] unless
 * [showAll], keeping the project of [selectedDirectory] visible.
 */
internal fun visibleProjects(
    projects: List<Project>,
    query: String,
    showAll: Boolean,
    selectedDirectory: String,
): List<Project> {
    val words = searchWords(query)
    return when {
        words.isNotEmpty() -> projects.filter { matches(it.displayName, it.directory, words) }
        showAll || projects.size <= COLLAPSED_PROJECTS -> projects
        else -> (projects.take(COLLAPSED_PROJECTS) + projects.filter { it.directory == selectedDirectory }).distinctBy { it.id }
    }
}

/**
 * True when a search hides the selected project: [visible] are the rows shown for [query] among
 * the [shown] projects. Creating would then start work in a directory the user no longer sees, so
 * the sheet waits for a visible project or a cleared search. A custom directory is never hidden.
 */
internal fun selectionHiddenBySearch(
    shown: List<Project>,
    visible: List<Project>,
    query: String,
    selectedDirectory: String,
    customDirectory: Boolean,
): Boolean {
    if (customDirectory || searchWords(query).isEmpty()) return false
    return shown.any { it.directory == selectedDirectory } && visible.none { it.directory == selectedDirectory }
}

/**
 * The rows of the Projects picker: the filtered project (or folder without a project) first, then
 * the other [projects] in the order of the project cards, most recent activity first. A non-blank
 * [query] keeps the rows whose name or directory contains every word, ignoring case.
 */
internal fun projectPickerRows(
    projects: List<Project>,
    activity: Map<String, Long>,
    directoryFilter: String?,
    filteredProject: Project?,
    query: String,
): List<ProjectPickerRow> {
    val selected = directoryFilter?.let(::directoryKey)
    val first = directoryFilter?.let { dir ->
        filteredProject?.let { ProjectPickerRow(it.displayName, it.directory, it) } ?: ProjectPickerRow(folderName(dir), dir, null)
    }
    val rest = projectCards(projects, activity, limit = Int.MAX_VALUE)
        .filter { directoryKey(it.directory) != selected }
        .map { ProjectPickerRow(it.displayName, it.directory, it) }
    val words = searchWords(query)
    return listOfNotNull(first).plus(rest).filter { words.isEmpty() || matches(it.name, it.directory, words) }
}

/** The last segment of [directory], the name of a folder that has no project. */
internal fun folderName(directory: String): String = ServerPaths.name(directory) ?: directory

private fun searchWords(query: String): List<String> = query.lowercase().split(' ', '\t', '\n').filter { it.isNotEmpty() }

private fun matches(name: String, directory: String, words: List<String>): Boolean {
    val text = "$name $directory".lowercase()
    return words.all { it in text }
}
