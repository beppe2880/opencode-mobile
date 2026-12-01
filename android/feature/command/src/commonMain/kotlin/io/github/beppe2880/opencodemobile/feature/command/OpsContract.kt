package io.github.beppe2880.opencodemobile.feature.command

import io.github.beppe2880.opencodemobile.core.domain.HarnessArtifact
import io.github.beppe2880.opencodemobile.core.domain.HarnessAutomation
import io.github.beppe2880.opencodemobile.core.domain.HarnessJob
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

enum class OpsTab { Automations, Jobs, Artifacts }

data class OpsState(
    val loading: Boolean = true,
    val directory: String = "",
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val tab: OpsTab = OpsTab.Automations,
    val automations: List<HarnessAutomation> = emptyList(),
    val jobs: List<HarnessJob> = emptyList(),
    val artifacts: List<HarnessArtifact> = emptyList(),
    val busy: Set<String> = emptySet(),
    val newAutomationName: String = "",
    val newAutomationTrigger: String = """{"type":"cron","cron":"0 9 * * 1-5"}""",
    val newAutomationAction: String = """{"type":"prompt","prompt":"Summarize yesterday"}""",
    val newArtifactTitle: String = "",
    val newArtifactFile: String = "index.html",
    val newArtifactContent: String = "",
)

sealed interface OpsEvent {
    data object Back : OpsEvent
    data object Refresh : OpsEvent
    data class SelectTab(val tab: OpsTab) : OpsEvent
    data class ToggleAutomation(val id: String, val paused: Boolean) : OpsEvent
    data class DeleteAutomation(val id: String) : OpsEvent
    data class AutomationNameChanged(val value: String) : OpsEvent
    data class AutomationTriggerChanged(val value: String) : OpsEvent
    data class AutomationActionChanged(val value: String) : OpsEvent
    data object CreateAutomation : OpsEvent
    data class CancelJob(val id: String) : OpsEvent
    data class ArtifactTitleChanged(val value: String) : OpsEvent
    data class ArtifactFileChanged(val value: String) : OpsEvent
    data class ArtifactContentChanged(val value: String) : OpsEvent
    data object CreateArtifact : OpsEvent
    data class DeleteArtifact(val id: String) : OpsEvent
}

sealed interface OpsEffect {
    data object NavigateBack : OpsEffect
    data class OpenArtifact(val url: String) : OpsEffect
}
