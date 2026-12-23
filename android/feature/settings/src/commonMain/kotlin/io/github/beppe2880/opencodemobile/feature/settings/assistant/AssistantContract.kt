package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import io.github.beppe2880.opencodemobile.core.domain.AssistantSetup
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

/** The models of a provider, read from it when the picker opens. */
@Immutable
data class ModelList(
    val models: List<AiModel> = emptyList(),
    val loading: Boolean = false,
    val error: AssistantError? = null,
)

/** What is about to be sent to [provider], waiting for the user to agree; [text] is exactly what it gets. */
@Immutable
data class Consent(val provider: AiProvider, val text: String)

@Immutable
data class AssistantState(
    val setup: AssistantSetup = AssistantSetup(),
    val settings: AppSettings = AppSettings(),
    val updateTarget: UpdateTarget = UpdateTarget.Android,
    /** The text being written. */
    val input: String = "",
    /** The requests of this conversation, the first one and its adjustments. */
    val asked: List<String> = emptyList(),
    val stage: AssistantStage = AssistantStage.Idle,
    val error: AssistantError? = null,
    /** The provider, key and model are open. */
    val configuring: Boolean = false,
    val pickingModel: Boolean = false,
    val models: Map<AiProvider, ModelList> = emptyMap(),
    val consent: Consent? = null,
) {
    val canSend: Boolean get() = input.isNotBlank() && stage != AssistantStage.Asking
}

sealed interface AssistantEvent {
    data object Back : AssistantEvent

    /** What this device offers, read by the screen. */
    data class DeviceChanged(val device: SettingsDevice) : AssistantEvent
    data class InputChanged(val text: String) : AssistantEvent

    /** Sends [text], or what is written without one. */
    data class Send(val text: String? = null) : AssistantEvent
    data object Stop : AssistantEvent

    /** Tries the last request again after an error. */
    data object Retry : AssistantEvent
    data object Agree : AssistantEvent
    data object DismissConsent : AssistantEvent
    data class Configure(val open: Boolean) : AssistantEvent
    data class ProviderSelected(val provider: AiProvider) : AssistantEvent

    /** Stores [key] for the selected provider in secure storage; the field is cleared by the UI. */
    data class SaveKey(val key: String) : AssistantEvent
    data object RemoveKey : AssistantEvent

    /** The user agreed to use the key saved for dictation here too. */
    data object UseDictationKey : AssistantEvent
    data class PickModel(val open: Boolean) : AssistantEvent
    data object ReloadModels : AssistantEvent
    data class ModelSelected(val model: AiModel) : AssistantEvent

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
}
