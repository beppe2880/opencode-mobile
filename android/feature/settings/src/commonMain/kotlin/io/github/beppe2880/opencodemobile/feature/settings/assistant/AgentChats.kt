package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.RECENT_MODELS
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.newChatAgent
import io.github.beppe2880.opencodemobile.core.domain.newChatModel
import io.github.beppe2880.opencodemobile.core.domain.recentModels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.io.encoding.Base64

/** Real chats of the active server where an agent proposes changes to the settings. */
interface AgentChats {
    /** The name of the active server; null without one. */
    val server: Flow<String?>

    /** The agents and models of the active server, with those a new chat starts with. */
    suspend fun choices(): Result<AgentChoices>

    /** Starts a chat with [words] and the settings in [context], and returns its session. */
    suspend fun start(choices: AgentChoices, words: String, context: String): Result<String>
}

/** Who can answer in a chat, and who will: [agent] and [model] start as those of any new chat. */
@Immutable
data class AgentChoices(
    val directory: String,
    val agents: List<Agent> = emptyList(),
    val models: List<ModelInfo> = emptyList(),
    val recent: List<ModelRef> = emptyList(),
    val favorites: List<ModelRef> = emptyList(),
    val agent: String? = null,
    /** Null leaves it to the server. */
    val model: ModelRef? = null,
) {
    val modelInfo: ModelInfo? get() = model?.let { ref -> models.firstOrNull { it.ref.key == ref.key } }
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

    /** The chat runs in the folder the server itself runs in: the request is about the phone, not a project. */
    override suspend fun choices(): Result<AgentChoices> {
        val directory = catalog.serverDirectory().getOrElse { return Result.failure(it) }
            ?: return Result.failure(OpenCodeError.NotFound("The server's folder is unknown"))
        val agents = catalog.agents(directory).getOrElse { return Result.failure(it) }.filter { !it.hidden && it.mode != AgentMode.Subagent }
        val models = catalog.models(directory).getOrElse { return Result.failure(it) }
        val agent = agents.newChatAgent()
        // As in the New session sheet: the chats of the server know what was used on other devices.
        val used = sessions.list(limit = RECENT_SESSIONS).getOrDefault(emptyList()).recentModels()
        val recent = (recents.recent() + used).distinctBy { it.key }.take(RECENT_MODELS)
        val model = if (settings.settings.value.newChatModel == NewChatModel.ServerDefault) {
            null
        } else {
            newChatModel(agent, catalog.configuredModel(directory).getOrNull(), models, recent)
        }
        return Result.success(AgentChoices(directory, agents, models, recent, recents.favorites(), agent?.id, model))
    }

    /**
     * Sends [words] with [context] as a text file: the chat shows the words and a file, and
     * nothing of the server's configuration changes.
     */
    override suspend fun start(choices: AgentChoices, words: String, context: String): Result<String> {
        val session = sessions.create(choices.directory, choices.agent, choices.model).getOrElse { return Result.failure(it) }
        val file = PromptAttachment("data:text/plain;base64," + Base64.encode(context.encodeToByteArray()), CONTEXT_FILE, "text/plain")
        return chat.prompt(session.id, words, PromptDelivery.Steer, listOf(file))
            // An empty chat nobody asked for is not left behind.
            .onFailure { sessions.delete(session.id) }
            .map { session.id }
    }

    private companion object {
        const val RECENT_SESSIONS = 30
        const val CONTEXT_FILE = "opencode-mobile-settings.txt"
    }
}
