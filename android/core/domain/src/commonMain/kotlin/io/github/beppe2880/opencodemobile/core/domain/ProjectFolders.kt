package io.github.beppe2880.opencodemobile.core.domain

/** Why a project folder is hidden by default in the New session sheet. */
enum class ProjectFolderKind { Temporary, Worktree }

/** How the New session sheet orders projects. */
enum class ProjectSort { MostUsed, Recent, Name }

/** The New session sheet's project list: its order and the folder kinds it lists, see [ProjectFolders]. */
data class ProjectListOptions(
    val sort: ProjectSort = ProjectSort.MostUsed,
    val showTemporary: Boolean = false,
    val showWorktrees: Boolean = false,
) {
    /** Whether projects of [kind] are listed; folders of no kind always are. */
    fun shows(kind: ProjectFolderKind?): Boolean = when (kind) {
        null -> true
        ProjectFolderKind.Temporary -> showTemporary
        ProjectFolderKind.Worktree -> showWorktrees
    }
}

/**
 * Recognizes project folders that OpenCode creates as a side effect: temporary folders and git
 * worktrees in OpenCode's default worktree folder. Paths are those of the server's machine, read
 * with [ServerPaths], and match by whole folders: `/tmpfiles` and `C:\Temp2` are not temporary.
 *
 * - Windows paths compare ignoring case.
 * - On macOS the server returns real paths (`/tmp/x` arrives as `/private/tmp/x`), while
 *   `paths.tmp` of `/api/info` is not resolved (`/var/folders/../T/opencode`): `/private/var` and
 *   `/var`, `/private/tmp` and `/tmp` name the same folder, and these macOS locations compare
 *   ignoring case (APFS default). Other POSIX paths compare exactly.
 */
object ProjectFolders {

    /** The kind of [directory], see [isTemporary] and [isWorktree]; null for a usual project folder. */
    fun kind(directory: String, serverTemp: String? = null): ProjectFolderKind? = when {
        isTemporary(directory, serverTemp) -> ProjectFolderKind.Temporary
        isWorktree(directory) -> ProjectFolderKind.Worktree
        else -> null
    }

    /**
     * Whether [directory] is in (or is) a temporary folder: `/tmp`, `/var/tmp`, macOS's
     * `/var/folders/<a>/<b>/T` (also under `/private`), Windows's `...\AppData\Local\Temp` and
     * `<drive>:\Windows\Temp`, or the folder holding [serverTemp], the server's `paths.tmp`
     * (`os.tmpdir()` + `/opencode`). That folder counts only when its name says temporary (`tmp`,
     * `temp`, macOS's `T`), so an unusual `TMPDIR` such as the home folder never hides every project.
     */
    fun isTemporary(directory: String, serverTemp: String? = null): Boolean {
        val folder = Folder.of(directory) ?: return false
        if (folder.windows) {
            if (folder.contains(WINDOWS_USER_TEMP) || (folder.root.isDrive() && folder.startsWith(WINDOWS_SYSTEM_TEMP))) return true
        } else if (POSIX_TEMP.any(folder::startsWith)) {
            return true
        }
        val temp = serverTemp?.let(ServerPaths::parent)?.let(Folder::of) ?: return false
        val name = temp.segments.lastOrNull() ?: return false
        if (!looksTemporary(name)) return false
        return folder.windows == temp.windows && folder.root.equals(temp.root, ignoreCase = folder.windows) &&
            folder.startsWith(temp.segments, ignoreCase = folder.ignoreCase || temp.ignoreCase)
    }

    /**
     * Whether [directory] is in OpenCode's default worktree folder, `<data>/worktree/<project id
     * prefix>/<name>`, where `<data>` is `$XDG_DATA_HOME/opencode`, else `~/.local/share/opencode`,
     * on every OS. The main checkout of the project lies elsewhere and stays a usual folder.
     */
    fun isWorktree(directory: String): Boolean {
        val folder = Folder.of(directory) ?: return false
        val segments = folder.segments
        // At least the project id prefix and the worktree name follow.
        return (0..segments.size - WORKTREE.size - 2).any { start ->
            WORKTREE.indices.all { i -> segments[start + i].equals(WORKTREE[i], ignoreCase = folder.windows) }
        }
    }

    private fun looksTemporary(name: String): Boolean {
        val lower = name.lowercase()
        return name == "T" || "tmp" in lower || "temp" in lower
    }

    private fun String.isDrive(): Boolean = length >= 2 && this[1] == ':'

    /**
     * An absolute path split into its root and folders. A POSIX path under `/private/var` or
     * `/private/tmp` loses `private`; [ignoreCase] is set for Windows and for those macOS locations.
     */
    private class Folder(val root: String, val segments: List<String>, val windows: Boolean, val macOs: Boolean) {
        val ignoreCase: Boolean get() = windows || macOs

        fun startsWith(prefix: List<String>, ignoreCase: Boolean = this.ignoreCase): Boolean =
            segments.size >= prefix.size && prefix.indices.all { i -> matches(prefix[i], segments[i], ignoreCase) }

        fun contains(part: List<String>): Boolean =
            (0..segments.size - part.size).any { start -> part.indices.all { i -> matches(part[i], segments[start + i], ignoreCase) } }

        private fun matches(pattern: String, segment: String, ignoreCase: Boolean): Boolean =
            pattern == ANY || pattern.equals(segment, ignoreCase = ignoreCase)

        companion object {
            fun of(path: String): Folder? {
                val root = ServerPaths.root(path) ?: return null
                val windows = ServerPaths.isWindows(path)
                val segments = ServerPaths.segments(path).map { it.first }
                if (windows) return Folder(root, segments, windows = true, macOs = false)
                val underPrivate = segments.size >= 2 && segments[0].equals("private", ignoreCase = true) &&
                    (segments[1].equals("var", ignoreCase = true) || segments[1].equals("tmp", ignoreCase = true))
                val real = if (underPrivate) segments.drop(1) else segments
                val folders = real.size >= 2 && real[0].equals("var", ignoreCase = true) && real[1].equals("folders", ignoreCase = true)
                return Folder(root, real, windows = false, macOs = underPrivate || folders)
            }
        }
    }

    private const val ANY = "*"
    private val POSIX_TEMP = listOf(
        listOf("tmp"),
        listOf("var", "tmp"),
        listOf("var", "folders", ANY, ANY, "T"),
    )
    private val WINDOWS_USER_TEMP = listOf("AppData", "Local", "Temp")
    private val WINDOWS_SYSTEM_TEMP = listOf("Windows", "Temp")
    private val WORKTREE = listOf("opencode", "worktree")
}
