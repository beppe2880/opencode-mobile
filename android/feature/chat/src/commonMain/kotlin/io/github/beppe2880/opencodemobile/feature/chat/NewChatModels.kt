package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.newChatAgent
import io.github.beppe2880.opencodemobile.core.domain.newChatModel
import io.github.beppe2880.opencodemobile.core.domain.recentModels
import io.github.beppe2880.opencodemobile.core.ui.components.selectablePrimary
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Sessions scanned for recently used models. */
private const val RECENT_SESSIONS = 30

/**
 * The model the New session sheet would start a chat in [directory] with ([newChatModel], for
 * the agent a new chat starts with); null leaves it to the server. The catalog is read again
 * because a chat can be started before its catalog has loaded, or in another folder; the models
 * saved on this device are not used, as one of them may be gone from the server.
 */
internal suspend fun modelForNewChat(
    directory: String,
    settings: SettingsRepository,
    catalog: CatalogRepository,
    recents: RecentModelRepository,
    sessions: SessionRepository,
): ModelRef? {
    if (settings.settings.value.newChatModel == NewChatModel.ServerDefault) return null
    return coroutineScope {
        // A config that cannot be read only skips its step.
        val configured = async { catalog.configuredModel(directory).getOrNull() }
        val agents = async { catalog.agents(directory).getOrDefault(emptyList()).selectablePrimary() }
        val fromSessions = async { sessions.recentModels() }
        val models = catalog.models(directory).getOrDefault(emptyList())
        newChatModel(agents.await().newChatAgent(), configured.await(), models, recents.recent() + fromSessions.await())
    }
}

/** Models of the latest sessions. The session list already has them; the server is asked only without it. */
internal suspend fun SessionRepository.recentModels(): List<ModelRef> =
    browseOrder().mapNotNull(::cached).ifEmpty { list(limit = RECENT_SESSIONS).getOrDefault(emptyList()) }.recentModels()
