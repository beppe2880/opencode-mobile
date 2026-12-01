package io.github.beppe2880.opencodemobile.feature.command

import io.github.beppe2880.opencodemobile.core.domain.SavedPermission
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

/** A pending permission request or question across the operations board. */
data class ApprovalItem(
    val sessionId: String,
    val sessionTitle: String,
    val kind: ApprovalKind,
    val requestId: String,
    val title: String,
    val detail: String,
    val canSave: Boolean = false,
)

enum class ApprovalKind { Permission, Form }

data class ApprovalsState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val items: List<ApprovalItem> = emptyList(),
    /** Stored "always allow" rules the server applies automatically. */
    val saved: List<SavedPermission> = emptyList(),
    val busy: Set<String> = emptySet(),
)

sealed interface ApprovalsEvent {
    data object Refresh : ApprovalsEvent
    data object Back : ApprovalsEvent
    data class OpenSession(val sessionId: String) : ApprovalsEvent
    data class Allow(val item: ApprovalItem) : ApprovalsEvent
    data class Always(val item: ApprovalItem) : ApprovalsEvent
    data class Reject(val item: ApprovalItem) : ApprovalsEvent
    data class RevokeSaved(val id: String) : ApprovalsEvent
}

sealed interface ApprovalsEffect {
    data object NavigateBack : ApprovalsEffect
    data class NavigateSession(val sessionId: String) : ApprovalsEffect
}
