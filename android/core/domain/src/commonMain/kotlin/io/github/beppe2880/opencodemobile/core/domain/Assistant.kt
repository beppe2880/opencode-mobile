package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.StateFlow

/** Who runs the model that answers "Ask AI" in Settings, with the user's own API key. */
enum class AiProvider(
    val label: String,
    /** The dictation provider with the same account and keys, whose saved key can be used here too. */
    val dictation: SttProvider?,
) {
    OpenRouter("OpenRouter", SttProvider.OpenRouter),
    OpenAI("OpenAI", SttProvider.OpenAI),
    Anthropic("Anthropic", null),
}

/** A model of the provider's own list, which can answer in a given JSON format. */
data class AiModel(val id: String, val name: String)

enum class AiRole { User, Assistant }

data class AiMessage(val role: AiRole, val text: String)

/** Everything sent to the provider besides the key and the model. */
data class AiRequest(
    val instructions: String,
    val messages: List<AiMessage>,
    /** JSON Schema the answer follows. */
    val schema: String,
)

/** Who answers "Ask AI". */
enum class AssistantSource {
    /** A new chat with an agent of the active OpenCode server; no API key needed. */
    Agent,

    /** The app asks a provider by itself, with the user's API key and without a server. */
    ApiKey,
}

/** What the user set up for the assistant; keys are only known to be there. */
data class AssistantSetup(
    val source: AssistantSource = AssistantSource.Agent,
    /** The user agreed to send the settings to their agents, after seeing what is sent. */
    val agentAgreed: Boolean = false,
    /** The button above the session list was dismissed; Settings keeps its entry. */
    val shortcutHidden: Boolean = false,
    val provider: AiProvider = AiProvider.OpenRouter,
    /** The model picked for each provider: there is no default, providers change them often. */
    val models: Map<AiProvider, AiModel> = emptyMap(),
    /** Providers with a key saved for the assistant. */
    val keys: Set<AiProvider> = emptySet(),
    /** Providers without one whose dictation key could be used, if the user agrees. */
    val dictationKeys: Set<AiProvider> = emptySet(),
    /** Providers the user agreed to send the settings to, after seeing what is sent. */
    val agreed: Set<AiProvider> = emptySet(),
) {
    val model: AiModel? get() = models[provider]
    val hasKey: Boolean get() = provider in keys
    val ready: Boolean get() = hasKey && model != null
}

/** Why the provider gave no usable answer; the message is never shown, the UI maps the type. */
sealed class AssistantError(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    class NoKey : AssistantError()
    class NoModel : AssistantError()

    /** The provider does not accept the key. */
    class Unauthorized : AssistantError()

    /** The key is fine but may not do this; [detail] is the provider's short message. */
    class Forbidden(val detail: String?) : AssistantError()

    /** No credit left, or a spending limit reached. */
    class NoCredit : AssistantError()

    /** Too many requests; [retryAfterSeconds] when the provider says how long to wait. */
    class RateLimited(val retryAfterSeconds: Int?) : AssistantError()

    /** The provider or its model is down or overloaded. */
    class Busy : AssistantError()

    /** The model does not exist any more, or not for this account. */
    class ModelUnavailable : AssistantError()

    /** The provider could not be reached. */
    class Network(cause: Throwable? = null) : AssistantError(cause = cause)
    class Timeout(cause: Throwable? = null) : AssistantError(cause = cause)

    /** The model declined to answer. */
    class Refused : AssistantError()

    /** The answer was cut off, empty or not in the format asked for. */
    class Unusable : AssistantError()

    /** Any other failure; [detail] is the provider's short message, when it gave one. */
    class Provider(val status: Int, val detail: String?) : AssistantError("HTTP $status")
}

/** The user's AI provider for changing the settings in words. It needs no OpenCode server. */
interface AssistantRepository {
    val setup: StateFlow<AssistantSetup>

    suspend fun selectSource(source: AssistantSource)
    suspend fun agreeAgent()
    suspend fun hideShortcut()
    suspend fun selectProvider(provider: AiProvider)
    suspend fun selectModel(provider: AiProvider, model: AiModel)

    /** Stores the key in the device's secure storage; a blank one removes it. */
    suspend fun saveKey(provider: AiProvider, key: String)
    suspend fun removeKey(provider: AiProvider)

    /** Copies the dictation key of the same provider. Only after the user agreed. */
    suspend fun useDictationKey(provider: AiProvider)

    /** Remembers that the user saw what is sent to [provider] and agreed. */
    suspend fun agree(provider: AiProvider)

    /** The models that can answer in a given format, in the provider's order; failures are [AssistantError]. */
    suspend fun models(provider: AiProvider): Result<List<AiModel>>

    /** The text of the answer of [provider], from the model picked for it; failures are [AssistantError]. */
    suspend fun ask(provider: AiProvider, request: AiRequest): Result<String>
}
