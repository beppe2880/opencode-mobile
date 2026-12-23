package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Composable
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.ModelRef

/** What the message box of "Ask AI" shows and does. */
class AssistantComposerState(
    val text: String,
    val onTextChange: (String) -> Unit,
    /** Names the field for screen readers. */
    val label: String,
    /** Requests to take after, shown in turn while the box is empty. */
    val placeholders: List<String>,
    val canSend: Boolean,
    val onSend: () -> Unit,
    val busy: Boolean,
    val onStop: () -> Unit,
    /** The model that answers, with its name and its provider's; null while none is known. */
    val model: ModelRef?,
    val modelName: String?,
    val providerName: String?,
    val onPickModel: () -> Unit,
    /** The agents to pick from; empty when a provider is asked directly. */
    val agents: List<Agent>,
    val agent: String?,
    val onSelectAgent: (String) -> Unit,
    val agentOutline: Boolean,
)

/** Draws the message box: the chat's own one, handed over by the app like the previews of the settings. */
typealias AssistantComposerContent = @Composable (AssistantComposerState) -> Unit
