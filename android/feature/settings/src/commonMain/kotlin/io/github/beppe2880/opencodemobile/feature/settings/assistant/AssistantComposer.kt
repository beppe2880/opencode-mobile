package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.runtime.Composable

/** What the message box of "Ask AI" shows and does. */
class AssistantComposerState(
    val text: String,
    /** Names the field for screen readers. */
    val label: String,
    /** Requests to take after, shown in turn while the box is empty. */
    val placeholders: List<String>,
    val onSend: (AssistantRequest) -> Unit,
    val busy: Boolean,
    val onStop: () -> Unit,
    val choices: AgentChoices?,
    val onPickModel: () -> Unit,
    val onSelectAgent: (String) -> Unit,
)

/** Draws the message box: the chat's own one, handed over by the app like the previews of the settings. */
typealias AssistantComposerContent = @Composable (AssistantComposerState) -> Unit
