package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NewChatModel
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.newChatAgent
import io.github.beppe2880.opencodemobile.core.domain.newChatModel
import io.github.beppe2880.opencodemobile.core.domain.recentModels
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64

/** Real chats of the active server where an agent proposes changes to the settings. */
interface AgentChats {
    /** The name of the active server; null without one. */
    val server: Flow<String?>

    /** The agents and models of the active server, with those a new chat starts with. */
    suspend fun choices(): Result<AgentChoices>

    /** Opens the session with the confirmed request and the settings in [context]. */
    suspend fun start(choices: AgentChoices, request: AssistantRequest, context: String): Result<String>
}

data class AssistantRequest(
    val words: String,
    val attachments: List<PromptAttachment> = emptyList(),
    val references: List<PromptReference> = emptyList(),
)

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
    val commands: List<Command> = emptyList(),
) {
    val modelInfo: ModelInfo? get() = model?.let { ref -> models.firstOrNull { it.ref.key == ref.key } }
}

class ServerAgentChats(
    servers: ServerRepository,
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val recents: RecentModelRepository,
    private val settings: SettingsRepository,
    private val enqueue: (String, AssistantRequest, PromptAttachment, List<Command>) -> Unit,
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
        val recent = (recents.recent() + used).distinctBy { it.key }.take(settings.settings.value.recentModels)
        val model = if (settings.settings.value.newChatModel == NewChatModel.ServerDefault) {
            null
        } else {
            newChatModel(agent, catalog.configuredModel(directory).getOrNull(), models, recent)
        }
        val commands = catalog.commands(directory).getOrDefault(emptyList())
        return Result.success(AgentChoices(directory, agents, models, recent, recents.favorites(), agent?.id, model, commands))
    }

    /**
     * The new chat sends its first message through its normal command and attachment handling.
     * The settings travel as a text file, never in the navigation arguments.
     */
    override suspend fun start(choices: AgentChoices, request: AssistantRequest, context: String): Result<String> {
        val caller = currentCoroutineContext()
        val file = PromptAttachment("data:text/plain;base64," + Base64.encode(context.encodeToByteArray()), CONTEXT_FILE, "text/plain")
        // The server creates the chat even when nobody waits for the answer any more: a stopped one
        // is waited for and deleted, or it would stay in the list empty.
        return withContext(NonCancellable) {
            sessions.create(choices.directory, choices.agent, choices.model).map { session ->
                if (caller.isActive) enqueue(session.id, request, file, choices.commands) else sessions.delete(session.id)
                session.id
            }
        }
    }

    private companion object {
        const val RECENT_SESSIONS = 30
        const val CONTEXT_FILE = "opencode-mobile-settings.txt"
    }
}
