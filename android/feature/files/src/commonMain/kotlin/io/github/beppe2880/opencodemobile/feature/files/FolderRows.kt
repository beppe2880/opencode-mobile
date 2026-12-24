package io.github.beppe2880.opencodemobile.feature.files

import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry

/**
 * A row of the browser. It shows [entry], a direct child of the folder, and opens [target]: the same
 * entry, or the last folder of a chain of folders holding only one folder each, joined in one row.
 */
data class FolderRow(val entry: WorkspaceEntry, val target: WorkspaceEntry = entry, val hidden: Boolean = false) {
    /** "kotlin", or "src/main/kotlin" for a chain. */
    val label: String get() = entry.name + target.path.removePrefix(entry.path)
}

/** Whether the browser leaves [entry] out by default: a dotfile or ignored by Git, unless it changed. */
internal fun FileBrowserState.isHidden(entry: WorkspaceEntry): Boolean =
    (entry.name.startsWith('.') || entry.path in ignored) && entry.path !in changes.touched

internal fun FileBrowserState.isListed(entry: WorkspaceEntry): Boolean = showHidden || !isHidden(entry)

/** This state with its rows brought up to date with the listing, Git's answers, the chains and the settings. */
internal fun FileBrowserState.arranged(): FileBrowserState {
    val all = entries.orEmpty()
    val rows = all.mapNotNull { entry ->
        val hidden = isHidden(entry)
        if (hidden && !showHidden) return@mapNotNull null
        val end = if (joinFolders) chains[entry.path] else null
        FolderRow(entry, if (end == null) entry else WorkspaceEntry(end, isDirectory = true), hidden)
    }
    return copy(
        rows = rows,
        hiddenCount = all.size - rows.size,
        deleted = entries?.let(changes::deleted).orEmpty(),
    )
}

/**
 * The only folder in [folder] when it lists nothing else, so both can share a row. Null too when a
 * change is outside of it, such as a deleted file, which would be passed over.
 */
internal fun FileBrowserState.onlyFolder(folder: String, children: List<WorkspaceEntry>): String? {
    val only = children.filter(::isListed).singleOrNull()?.takeIf { it.isDirectory }?.path ?: return null
    return only.takeIf { changes.all.keys.none { it.startsWith("$folder/") && !it.startsWith("$only/") } }
}

/** The folders passed going from [from] ("" at the root) down to [to], which is the last one. */
fun foldersBetween(from: String, to: String): List<String> =
    to.split('/').runningReduce { path, name -> "$path/$name" }.filter { it.length > from.length }
