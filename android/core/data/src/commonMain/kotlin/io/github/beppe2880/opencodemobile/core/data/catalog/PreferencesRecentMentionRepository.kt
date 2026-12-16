package io.github.beppe2880.opencodemobile.core.data.catalog

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.RECENT_MENTIONS
import io.github.beppe2880.opencodemobile.core.domain.RecentMentionRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * `@` choices picked in app-private preferences: one JSON map per saved server from project
 * folder to its keys, newest first. Only keys are stored (`file:<path>`, `agent:<name>`,
 * `skill:<id>`, `session:<id>`), never prompt text. The [MAX_FOLDERS] folders used last are kept.
 */
internal class PreferencesRecentMentionRepository(private val prefs: Settings) : RecentMentionRepository {

    override fun recent(serverId: String, directory: String): List<String> =
        read(serverId)[ServerPaths.normalize(directory)].orEmpty().take(RECENT_MENTIONS)

    override fun used(serverId: String, directory: String, key: String) {
        if (serverId.isEmpty() || directory.isEmpty()) return
        val folder = ServerPaths.normalize(directory)
        val stored = read(serverId)
        val keys = (listOf(key) + stored[folder].orEmpty()).distinct().take(RECENT_MENTIONS)
        // The folder used now goes last, so the oldest folders are the first dropped.
        val next = (stored - folder).entries.toList().takeLast(MAX_FOLDERS - 1).associate { it.toPair() } + (folder to keys)
        prefs.putString(key(serverId), Json.encodeToString(Folders, next))
    }

    private fun read(serverId: String): Map<String, List<String>> {
        val stored = prefs.getStringOrNull(key(serverId)) ?: return emptyMap()
        return try {
            Json.decodeFromString(Folders, stored)
        } catch (_: SerializationException) {
            emptyMap()
        } catch (_: IllegalArgumentException) {
            emptyMap()
        }
    }

    companion object {
        private const val PREFIX = "recent_mentions/"
        private const val MAX_FOLDERS = 20
        private val Folders = MapSerializer(String.serializer(), ListSerializer(String.serializer()))

        private fun key(serverId: String) = "$PREFIX$serverId"

        /** Forgets the choices made on [serverId], e.g. when the server is removed. */
        fun clearServer(prefs: Settings, serverId: String) = prefs.remove(key(serverId))
    }
}
