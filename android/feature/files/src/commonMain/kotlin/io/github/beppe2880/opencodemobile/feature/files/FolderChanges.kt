package io.github.beppe2880.opencodemobile.feature.files

import io.github.beppe2880.opencodemobile.core.domain.FileChange
import io.github.beppe2880.opencodemobile.core.domain.FileChangeKind
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry

/**
 * What Git reports for one folder of the browser: the changes of the files right in it ([files],
 * by path) and its subfolders with changes somewhere inside ([folders]). [all] are the changes of the
 * whole directory by path, for the files a search finds in other folders.
 */
data class FolderChanges(val files: Map<String, FileChange>, val folders: Set<String>, val all: Map<String, FileChange> = files) {
    /** Everything with a change in it, folders included: always listed, even when hidden. */
    val touched: Set<String> by lazy {
        buildSet {
            for (path in all.keys) {
                var current = path
                while (current.isNotEmpty() && add(current)) current = current.substringBeforeLast('/', "")
            }
        }
    }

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
            return FolderChanges(files, folders, changes.associateBy { it.path })
        }
    }
}

/**
 * Whether [event] adds a file to or removes one from the listing of [target]: a change of a file's
 * contents leaves the listing as it is, and so does a change in another folder or worktree.
 */
internal fun changesListing(event: ServerEvent.FileChanged, target: FileBrowserTarget): Boolean =
    changedListing(event, target.directory) == target.folder

/** The folder of [directory] whose listing [event] changes, "" for the root; null when it changes none. */
internal fun changedListing(event: ServerEvent.FileChanged, directory: String): String? {
    if (event.kind == ServerEvent.FileChanged.Kind.Changed) return null
    val root = ServerPaths.normalize(directory).replace('\\', '/').trimEnd('/')
    val relative = if (ServerPaths.isAbsolute(event.file)) {
        val file = ServerPaths.normalize(event.file).replace('\\', '/')
        if (!file.startsWith("$root/")) return null
        file.removePrefix("$root/")
    } else {
        // A relative path is relative to the event's location.
        val location = event.directory?.let { ServerPaths.normalize(it).replace('\\', '/').trimEnd('/') }
        if (location != root) return null
        event.file.replace('\\', '/').removePrefix("./")
    }
    return relative.substringBeforeLast('/', "")
}
