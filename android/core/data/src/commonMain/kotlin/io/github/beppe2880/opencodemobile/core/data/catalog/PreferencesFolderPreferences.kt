package io.github.beppe2880.opencodemobile.core.data.catalog

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.FolderPreferences
import io.github.beppe2880.opencodemobile.core.domain.ProjectListOptions
import io.github.beppe2880.opencodemobile.core.domain.ProjectSort
import io.github.beppe2880.opencodemobile.core.domain.RECENT_FOLDERS
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Hidden project directories, picked folders and project list options in app-private preferences, per saved server. */
internal class PreferencesFolderPreferences(private val prefs: Settings) : FolderPreferences {
    override fun hiddenDirectories(serverId: String): Set<String> = read("$HIDDEN_PREFIX$serverId").toSet()

    override fun setDirectoryHidden(serverId: String, directory: String, hidden: Boolean) {
        val current = hiddenDirectories(serverId)
        val next = if (hidden) current + directory else current - directory
        prefs.putString("$HIDDEN_PREFIX$serverId", Json.encodeToString(Entries, next.toList()))
    }

    override fun recentFolders(serverId: String): List<String> = read("$RECENT_PREFIX$serverId").distinct().take(RECENT_FOLDERS)

    override fun folderPicked(serverId: String, path: String) {
        val next = (listOf(path) + recentFolders(serverId)).distinct().take(RECENT_FOLDERS)
        prefs.putString("$RECENT_PREFIX$serverId", Json.encodeToString(Entries, next))
    }

    override fun projectListOptions(serverId: String): ProjectListOptions = ProjectListOptions(
        sort = prefs.getStringOrNull("$SORT_PREFIX$serverId")?.let { name -> ProjectSort.entries.firstOrNull { it.name == name } }
            ?: ProjectSort.MostUsed,
        showTemporary = prefs.getBoolean("$SHOW_TEMPORARY_PREFIX$serverId", false),
        showWorktrees = prefs.getBoolean("$SHOW_WORKTREES_PREFIX$serverId", false),
    )

    override fun setProjectListOptions(serverId: String, options: ProjectListOptions) {
        prefs.putString("$SORT_PREFIX$serverId", options.sort.name)
        prefs.putBoolean("$SHOW_TEMPORARY_PREFIX$serverId", options.showTemporary)
        prefs.putBoolean("$SHOW_WORKTREES_PREFIX$serverId", options.showWorktrees)
    }

    private fun read(key: String): List<String> {
        val stored = prefs.getStringOrNull(key) ?: return emptyList()
        return try {
            Json.decodeFromString(Entries, stored)
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    companion object {
        private const val HIDDEN_PREFIX = "hidden_projects/"
        private const val RECENT_PREFIX = "recent_folders/"
        private const val SORT_PREFIX = "project_sort/"
        private const val SHOW_TEMPORARY_PREFIX = "project_show_temporary/"
        private const val SHOW_WORKTREES_PREFIX = "project_show_worktrees/"
        private val Entries = ListSerializer(String.serializer())

        fun clearServer(prefs: Settings, serverId: String) {
            listOf(HIDDEN_PREFIX, RECENT_PREFIX, SORT_PREFIX, SHOW_TEMPORARY_PREFIX, SHOW_WORKTREES_PREFIX).forEach { prefs.remove("$it$serverId") }
        }
    }
}
