package io.github.beppe2880.opencodemobile.feature.files

import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry

/**
 * What Git reports for one folder of the browser: the changes of the files right in it ([files],
 * by path) and its subfolders with changes somewhere inside ([folders]).
 */
data class FolderChanges(val files: Map<String, FileChange>, val folders: Set<String>) {
    /** Deleted files of the folder: the listing no longer has them, so they are shown on their own. */
    fun deleted(entries: List<WorkspaceEntry>): List<FileChange> {
        // Most folders have no deleted file: then the listing is not indexed at all.
        if (files.values.none { it.kind == FileChangeKind.Deleted }) return emptyList()
        val listed = entries.mapTo(HashSet()) { it.path }
        return files.values.filter { it.kind == FileChangeKind.Deleted && it.path !in listed }.sortedBy { it.path.lowercase() }
    }

    companion object {
        val None = FolderChanges(emptyMap(), emptySet())

        /** The changes of [folder] ("" at the root) among [changes] of the whole directory. */
        fun of(folder: String, changes: List<FileChange>): FolderChanges {
            val prefix = if (folder.isEmpty()) "" else "$folder/"
            val files = HashMap<String, FileChange>()
            val folders = HashSet<String>()
            for (change in changes) {
                if (!change.path.startsWith(prefix)) continue
                val rest = change.path.substring(prefix.length)
                val slash = rest.indexOf('/')
                if (slash < 0) files[change.path] = change else folders += prefix + rest.substring(0, slash)
            }
            return FolderChanges(files, folders)
        }
    }
}
