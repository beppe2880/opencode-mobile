package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The proposals of chats applied in this run of the app, by the text of their block: their cards
 * show what changed and can undo it. Only in memory, as it holds whole settings.
 */
class AppliedProposals(private val settings: SettingsRepository) {
    private val _applied = MutableStateFlow<Map<String, AppliedChanges>>(emptyMap())
    val applied: StateFlow<Map<String, AppliedChanges>> = _applied.asStateFlow()

    /** Applies what is accepted of [proposal]; [source] is its block, null when it is not from a chat. */
    suspend fun apply(proposal: SettingsProposal, source: String?): AppliedChanges {
        var before = settings.settings.value
        settings.update {
            before = it
            proposal.applyTo(it)
        }
        val changes = AppliedChanges(proposal.accepted.map { it.option }, before)
        if (source != null) _applied.update { it + (source to changes) }
        return changes
    }

    suspend fun undo(changes: AppliedChanges) {
        settings.update { it.undoing(changes) }
        _applied.update { all -> all.filterValues { it != changes } }
    }
}
