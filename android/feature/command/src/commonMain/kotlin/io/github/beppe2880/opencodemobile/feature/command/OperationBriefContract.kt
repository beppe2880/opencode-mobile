package io.github.beppe2880.opencodemobile.feature.command

import io.github.beppe2880.opencodemobile.core.domain.QueuedPrompt
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionInstruction
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

enum class OperationBriefTab { Overview, Context, Log, Instructions }

data class OperationBriefState(
    val sessionId: String,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val session: Session? = null,
    val context: String = "",
    val log: String = "",
    val instructions: List<SessionInstruction> = emptyList(),
    val inbox: List<QueuedPrompt> = emptyList(),
    val tab: OperationBriefTab = OperationBriefTab.Overview,
    val busy: Boolean = false,
    val newKey: String = "",
    val newValue: String = "",
)

sealed interface OperationBriefEvent {
    data object Back : OperationBriefEvent
    data object Refresh : OperationBriefEvent
    data class SelectTab(val tab: OperationBriefTab) : OperationBriefEvent
    data object OpenChat : OperationBriefEvent
    data object Fork : OperationBriefEvent
    data object Compact : OperationBriefEvent
    data object Interrupt : OperationBriefEvent
    data object Background : OperationBriefEvent
    data class NewKeyChanged(val value: String) : OperationBriefEvent
    data class NewValueChanged(val value: String) : OperationBriefEvent
    data object AddInstruction : OperationBriefEvent
    data class RemoveInstruction(val key: String) : OperationBriefEvent
}

sealed interface OperationBriefEffect {
    data object NavigateBack : OperationBriefEffect
    data class NavigateChat(val sessionId: String) : OperationBriefEffect
}
