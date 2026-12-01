package io.github.beppe2880.opencodemobile.feature.command

import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.UsageStats
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

/** One line in the command deck's live event feed. */
data class CommandFeedEntry(
    val id: Long,
    val text: String,
    val tone: CommandFeedTone = CommandFeedTone.System,
)

enum class CommandFeedTone { System, Data, Warning, Classified }

data class CommandDeckState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val serverName: String = "",
    val serverVersion: String = "",
    val connection: String = "",
    val sessions: List<Session> = emptyList(),
    val runningIds: Set<String> = emptySet(),
    val usage: UsageStats? = null,
    val feed: List<CommandFeedEntry> = emptyList(),
    val loadedAt: Long = 0L,
) {
    val activeCount: Int get() = runningIds.size
    val totalSessions: Int get() = sessions.size
}

sealed interface CommandDeckEvent {
    data object Refresh : CommandDeckEvent
    data object Back : CommandDeckEvent
    data object OpenHarness : CommandDeckEvent
    data object OpenUsage : CommandDeckEvent
    data object OpenApprovals : CommandDeckEvent
    data object OpenWorkspace : CommandDeckEvent
    data object OpenOps : CommandDeckEvent
    data object OpenStudio : CommandDeckEvent
    data object OpenDiagnostics : CommandDeckEvent
    data object OpenSessions : CommandDeckEvent
    data class OpenSession(val sessionId: String) : CommandDeckEvent
    data class DismissFeed(val id: Long) : CommandDeckEvent
}

sealed interface CommandDeckEffect {
    data object NavigateBack : CommandDeckEffect
    data object NavigateHarness : CommandDeckEffect
    data object NavigateUsage : CommandDeckEffect
    data object NavigateApprovals : CommandDeckEffect
    data object NavigateWorkspace : CommandDeckEffect
    data object NavigateOps : CommandDeckEffect
    data object NavigateStudio : CommandDeckEffect
    data object NavigateDiagnostics : CommandDeckEffect
    data object NavigateSessions : CommandDeckEffect
    data class NavigateSession(val sessionId: String) : CommandDeckEffect
}
