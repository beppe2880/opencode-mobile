package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.HarnessAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.launch

class OpsViewModel(
    private val admin: HarnessAdminRepository,
    private val sessions: SessionRepository,
) : BaseViewModel<OpsState, OpsEvent, OpsEffect>(OpsState()) {

    init {
        load()
    }

    override fun onEvent(event: OpsEvent) {
        when (event) {
            OpsEvent.Back -> sendEffect(OpsEffect.NavigateBack)
            OpsEvent.Refresh -> load()
            is OpsEvent.SelectTab -> updateState { it.copy(tab = event.tab) }
            is OpsEvent.ToggleAutomation -> run("auto:${event.id}") {
                admin.setAutomationPaused(event.id, event.paused)
            }
            is OpsEvent.DeleteAutomation -> run("auto:${event.id}") { admin.deleteAutomation(event.id) }
            is OpsEvent.AutomationNameChanged -> updateState { it.copy(newAutomationName = event.value) }
            is OpsEvent.AutomationTriggerChanged -> updateState { it.copy(newAutomationTrigger = event.value) }
            is OpsEvent.AutomationActionChanged -> updateState { it.copy(newAutomationAction = event.value) }
            OpsEvent.CreateAutomation -> createAutomation()
            is OpsEvent.CancelJob -> run("job:${event.id}") { admin.cancelJob(event.id) }
            is OpsEvent.ArtifactTitleChanged -> updateState { it.copy(newArtifactTitle = event.value) }
            is OpsEvent.ArtifactFileChanged -> updateState { it.copy(newArtifactFile = event.value) }
            is OpsEvent.ArtifactContentChanged -> updateState { it.copy(newArtifactContent = event.value) }
            OpsEvent.CreateArtifact -> createArtifact()
            is OpsEvent.DeleteArtifact -> run("artifact:${event.id}") { admin.deleteArtifact(event.id) }
        }
    }

    private fun createAutomation() {
        val name = currentState.newAutomationName.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            updateState { it.copy(busy = it.busy + "auto:new", error = null) }
            val result = admin.createAutomation(
                name = name,
                triggerJson = currentState.newAutomationTrigger,
                actionJson = currentState.newAutomationAction,
                directory = currentState.directory.ifBlank { null },
            )
            updateState {
                it.copy(
                    busy = it.busy - "auto:new",
                    newAutomationName = "",
                    error = result.exceptionOrNull()?.toUiText(),
                )
            }
            load()
        }
    }

    private fun createArtifact() {
        val title = currentState.newArtifactTitle.trim()
        if (title.isEmpty()) return
        viewModelScope.launch {
            updateState { it.copy(busy = it.busy + "artifact:new", error = null) }
            val result = admin.createArtifact(
                title = title,
                files = mapOf(currentState.newArtifactFile.ifBlank { "index.html" } to currentState.newArtifactContent),
            )
            updateState {
                it.copy(
                    busy = it.busy - "artifact:new",
                    newArtifactTitle = "",
                    newArtifactContent = "",
                    error = result.exceptionOrNull()?.toUiText(),
                )
            }
            load()
        }
    }

    private fun run(key: String, action: suspend () -> Result<*>) {
        if (key in currentState.busy) return
        viewModelScope.launch {
            updateState { it.copy(busy = it.busy + key, error = null) }
            val result = action()
            updateState { it.copy(busy = it.busy - key, error = result.exceptionOrNull()?.toUiText()) }
            load()
        }
    }

    private fun load() {
        viewModelScope.launch {
            updateState { it.copy(refreshing = !it.loading, error = null) }
            val directory = sessions.list(limit = 1).getOrNull()?.firstOrNull()?.directory
                ?: sessions.projects().getOrNull()?.firstOrNull()?.directory
                ?: ""
            val automations = admin.automations(directory.ifBlank { null })
            val jobs = admin.jobs()
            val artifacts = admin.artifacts()
            updateState {
                it.copy(
                    loading = false,
                    directory = directory,
                    refreshing = false,
                    automations = automations.getOrElse { emptyList() },
                    jobs = jobs.getOrElse { emptyList() },
                    artifacts = artifacts.getOrElse { emptyList() },
                    error = (automations.exceptionOrNull() ?: jobs.exceptionOrNull() ?: artifacts.exceptionOrNull())?.toUiText(),
                )
            }
        }
    }
}
