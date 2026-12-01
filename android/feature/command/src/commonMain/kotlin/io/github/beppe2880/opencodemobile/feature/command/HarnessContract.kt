package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.HarnessAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.HarnessArtifact
import io.github.beppe2880.opencodemobile.core.domain.HarnessAutomation
import io.github.beppe2880.opencodemobile.core.domain.HarnessJob
import io.github.beppe2880.opencodemobile.core.domain.HarnessPlugin
import io.github.beppe2880.opencodemobile.core.domain.HarnessServerInfo
import io.github.beppe2880.opencodemobile.core.domain.HarnessUsageLimits
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.McpServer
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class HarnessTab { Agents, Models, Commands, Mcp, System }

data class HarnessState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: UiText? = null,
    val serverName: String = "",
    val directory: String = "",
    val tab: HarnessTab = HarnessTab.Agents,
    val agents: List<Agent> = emptyList(),
    val models: List<ModelInfo> = emptyList(),
    val commands: List<Command> = emptyList(),
    val mcps: List<McpServer> = emptyList(),
    val serverInfo: HarnessServerInfo? = null,
    val plugins: List<HarnessPlugin> = emptyList(),
    val limits: HarnessUsageLimits? = null,
    val automations: List<HarnessAutomation> = emptyList(),
    val jobs: List<HarnessJob> = emptyList(),
    val artifacts: List<HarnessArtifact> = emptyList(),
)

sealed interface HarnessEvent {
    data object Refresh : HarnessEvent
    data object Back : HarnessEvent
    data class SelectTab(val tab: HarnessTab) : HarnessEvent
    data class ToggleMcp(val name: String, val connected: Boolean) : HarnessEvent
    data class ToggleAutomation(val id: String, val paused: Boolean) : HarnessEvent
}

sealed interface HarnessEffect {
    data object NavigateBack : HarnessEffect
}

class HarnessViewModel(
    private val sessions: SessionRepository,
    private val catalog: CatalogRepository,
    private val mcps: McpRepository,
    private val servers: ServerRepository,
    private val admin: HarnessAdminRepository,
) : BaseViewModel<HarnessState, HarnessEvent, HarnessEffect>(HarnessState()) {

    private var loadJob: Job? = null

    init {
        updateState { it.copy(serverName = servers.activeServer.value?.name ?: "OPENCODE") }
        load()
    }

    override fun onEvent(event: HarnessEvent) {
        when (event) {
            HarnessEvent.Refresh -> load()
            HarnessEvent.Back -> sendEffect(HarnessEffect.NavigateBack)
            is HarnessEvent.SelectTab -> updateState { it.copy(tab = event.tab) }
            is HarnessEvent.ToggleMcp -> viewModelScope.launch {
                mcps.setConnected(currentState.directory, event.name, event.connected)
                load()
            }
            is HarnessEvent.ToggleAutomation -> viewModelScope.launch {
                admin.setAutomationPaused(event.id, event.paused)
                load()
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        updateState { it.copy(refreshing = !it.loading, error = null) }
        loadJob = viewModelScope.launch {
            val directory = sessions.list(limit = 1).getOrNull()?.firstOrNull()?.directory
                ?: sessions.projects().getOrNull()?.firstOrNull()?.directory
                ?: ""
            val agents = catalog.agents(directory.ifBlank { null })
            val models = catalog.models(directory.ifBlank { null })
            val commands = catalog.commands(directory.ifBlank { null })
            val mcpsResult = if (directory.isBlank()) Result.success(emptyList()) else mcps.list(directory)
            val info = admin.serverInfo()
            val plugins = admin.plugins(directory.ifBlank { null })
            val limits = admin.usageLimits(directory.ifBlank { null })
            val automations = admin.automations(directory.ifBlank { null })
            val jobs = admin.jobs()
            val artifacts = admin.artifacts()
            val error = agents.exceptionOrNull() ?: models.exceptionOrNull()
            updateState {
                it.copy(
                    loading = false,
                    refreshing = false,
                    directory = directory,
                    agents = agents.getOrElse { emptyList() },
                    models = models.getOrElse { emptyList() },
                    commands = commands.getOrElse { emptyList() },
                    mcps = mcpsResult.getOrElse { emptyList() },
                    serverInfo = info.getOrNull(),
                    plugins = plugins.getOrElse { emptyList() },
                    limits = limits.getOrNull(),
                    automations = automations.getOrElse { emptyList() },
                    jobs = jobs.getOrElse { emptyList() },
                    artifacts = artifacts.getOrElse { emptyList() },
                    error = error?.toUiText(),
                )
            }
        }
    }
}
