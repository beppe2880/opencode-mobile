package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget

/** Where the conversation is. */
sealed interface AssistantStage {
    /** Nothing asked yet, or everything put away. */
    data object Idle : AssistantStage
    data object Asking : AssistantStage

    /** Waiting for the user; [focus] is the change the preview shows. */
    data class Review(val proposal: SettingsProposal, val focus: SettingOption?) : AssistantStage

    /** Applied, and undone when [undone]. */
    data class Applied(val changes: AppliedChanges, val undone: Boolean = false) : AssistantStage
}

/** How "Ask AI" opens. */
data class AssistantStart(
    /** What to write in the field, like a search of Settings that found nothing. */
    val request: String? = null,
    /** The answer of an agent to review, as its fenced block has it. */
    val proposal: String? = null,
    /** The offline demo has no agents to ask. */
    val demo: Boolean = false,
    /** What this device offers when it opens: a [proposal] is reviewed from the first frame. */
    val device: SettingsDevice? = null,
)

@Immutable
data class AssistantState(
    val settings: AppSettings = AppSettings(),
    val updateTarget: UpdateTarget = UpdateTarget.Android,
    /** Prefill from Settings search or a cancelled request. The composer owns typing. */
    val input: String = "",
    /** The request while the chat starts. */
    val asked: String? = null,
    val stage: AssistantStage = AssistantStage.Idle,
    /** The active server, whose agents can answer; null without one or in the demo. */
    val server: String? = null,
    /** Its agents and models, with the ones picked; null until they are read. */
    val choices: AgentChoices? = null,
    /** Why the chat with the agent could not start. */
    val agentError: UiText? = null,
    /** The proposal came from a chat: it is adjusted there. */
    val fromChat: Boolean = false,
    val pickingModel: Boolean = false,
    /** Exact message and settings shown before the first send. */
    val consent: String? = null,
)

sealed interface AssistantEvent {
    data object Back : AssistantEvent

    /** What this device offers, read by the screen. */
    data class DeviceChanged(val device: SettingsDevice) : AssistantEvent

    /** Sends [text], or what is written without one. */
    data class Send(
        val text: String? = null,
        val attachments: List<PromptAttachment> = emptyList(),
        val references: List<PromptReference> = emptyList(),
    ) : AssistantEvent
    data object Stop : AssistantEvent

    /** Tries the last request again after an error. */
    data object Retry : AssistantEvent
    data object Agree : AssistantEvent
    data object DismissConsent : AssistantEvent
    data class AgentSelected(val agent: String) : AssistantEvent

    /** The model of the agent, with its reasoning level. */
    data class AgentModelSelected(val model: ModelRef) : AssistantEvent
    data class PickModel(val open: Boolean) : AssistantEvent
    data class Focus(val option: SettingOption) : AssistantEvent
    data class Accept(val option: SettingOption, val accepted: Boolean) : AssistantEvent
    data class AcceptAll(val accepted: Boolean) : AssistantEvent
    data object Apply : AssistantEvent

    /** Puts the proposal away: nothing changes. */
    data object Discard : AssistantEvent
    data object Undo : AssistantEvent
}

sealed interface AssistantEffect {
    data object NavigateBack : AssistantEffect

    /** The chat where the agent answers. */
    data class OpenChat(val sessionId: String) : AssistantEffect
}
