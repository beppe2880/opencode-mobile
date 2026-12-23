package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.newChatAgent
import io.github.beppe2880.opencodemobile.core.domain.newChatModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.io.encoding.Base64

/** Real chats of the active server where an agent proposes changes to the settings. */
interface AgentChats {
    /** The name of the active server; null without one. */
    val server: Flow<String?>

    /** Starts a chat with [words] and the settings in [context], and returns its session. */
    suspend fun start(words: String, context: String): Result<String>
}

class ServerAgentChats(
    servers: ServerRepository,
    private val sessions: SessionRepository,
    private val chat: ChatRepository,
    private val catalog: CatalogRepository,
    private val recents: RecentModelRepository,
    private val settings: SettingsRepository,
) : AgentChats {
    override val server: Flow<String?> = servers.activeServer.map { it?.name }

    /**
     * Starts a chat in the folder the server runs in, with the agent and model of any new chat,
     * and sends [words] with [context] as a text file: the chat shows the words and a file, and
     * nothing of the server's configuration changes.
     */
    override suspend fun start(words: String, context: String): Result<String> {
        val directory = catalog.serverDirectory().getOrElse { return Result.failure(it) }
            ?: return Result.failure(OpenCodeError.NotFound("The server's folder is unknown"))
        val agent = catalog.agents(directory).getOrDefault(emptyList()).filter { !it.hidden && it.mode != AgentMode.Subagent }.newChatAgent()
        val session = sessions.create(directory, agent?.id, model(directory, agent)).getOrElse { return Result.failure(it) }
        val file = PromptAttachment("data:text/plain;base64," + Base64.encode(context.encodeToByteArray()), CONTEXT_FILE, "text/plain")
        return chat.prompt(session.id, words, PromptDelivery.Steer, listOf(file))
            // An empty chat nobody asked for is not left behind.
            .onFailure { sessions.delete(session.id) }
            .map { session.id }
    }

    private suspend fun model(directory: String, agent: Agent?): ModelRef? {
        if (settings.settings.value.newChatModel == NewChatModel.ServerDefault) return null
        val available = catalog.models(directory).getOrDefault(emptyList())
        return newChatModel(agent, catalog.configuredModel(directory).getOrNull(), available, recents.recent())
    }

    private companion object {
        const val CONTEXT_FILE = "opencode-mobile-settings.txt"
    }
}
