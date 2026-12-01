package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.CredentialRepository
import io.github.beppe2880.opencodemobile.core.domain.CredentialSummary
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
import io.github.beppe2880.opencodemobile.core.domain.ServerConfigRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SkillRepository
import io.github.beppe2880.opencodemobile.core.domain.SkillSummary
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class HarnessTab { Agents, Models, Commands, Mcp, Skills, Credentials, Plugins, System }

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
    val skills: List<SkillSummary> = emptyList(),
    val credentials: List<CredentialSummary> = emptyList(),
    val modelConfig: String = "",
    val busy: Set<String> = emptySet(),
    val newMcpName: String = "",
    val newMcpValue: String = "",
    val newCredentialIntegration: String = "",
    val newCredentialKey: String = "",
    val newCredentialLabel: String = "",
)

sealed interface HarnessEvent {
    data object Refresh : HarnessEvent
    data object Back : HarnessEvent
    data class SelectTab(val tab: HarnessTab) : HarnessEvent
    data class ToggleMcp(val name: String, val connected: Boolean) : HarnessEvent
    data class ToggleAutomation(val id: String, val paused: Boolean) : HarnessEvent
    data class NewMcpNameChanged(val value: String) : HarnessEvent
    data class NewMcpValueChanged(val value: String) : HarnessEvent
    data object AddMcpLocal : HarnessEvent
    data object AddMcpRemote : HarnessEvent
    data class RemoveMcp(val name: String) : HarnessEvent
    data class CheckPlugin(val target: String?) : HarnessEvent
    data class UpdatePlugin(val target: String) : HarnessEvent
    data class NewCredentialIntegrationChanged(val value: String) : HarnessEvent
    data class NewCredentialKeyChanged(val value: String) : HarnessEvent
    data class NewCredentialLabelChanged(val value: String) : HarnessEvent
    data object CreateCredential : HarnessEvent
    data class ActivateCredential(val id: String) : HarnessEvent
    data class RemoveCredential(val id: String) : HarnessEvent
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
    private val skills: SkillRepository,
    private val credentials: CredentialRepository,
    private val config: ServerConfigRepository,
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
            is HarnessEvent.NewMcpNameChanged -> updateState { it.copy(newMcpName = event.value) }
            is HarnessEvent.NewMcpValueChanged -> updateState { it.copy(newMcpValue = event.value) }
            HarnessEvent.AddMcpLocal -> addMcp(local = true)
            HarnessEvent.AddMcpRemote -> addMcp(local = false)
            is HarnessEvent.RemoveMcp -> runRow("mcp:${event.name}") { mcps.remove(currentState.directory, event.name) }
            is HarnessEvent.CheckPlugin -> runRow("plugins") { admin.checkPlugins(currentState.directory, event.target) }
            is HarnessEvent.UpdatePlugin -> runRow("plugin:${event.target}") { admin.updatePlugins(currentState.directory, listOf(event.target)) }
            is HarnessEvent.NewCredentialIntegrationChanged -> updateState { it.copy(newCredentialIntegration = event.value) }
            is HarnessEvent.NewCredentialKeyChanged -> updateState { it.copy(newCredentialKey = event.value) }
            is HarnessEvent.NewCredentialLabelChanged -> updateState { it.copy(newCredentialLabel = event.value) }
            HarnessEvent.CreateCredential -> createCredential()
            is HarnessEvent.ActivateCredential -> runRow("cred:${event.id}") { credentials.activate(event.id) }
            is HarnessEvent.RemoveCredential -> runRow("cred:${event.id}") { credentials.remove(event.id) }
        }
    }

    private fun addMcp(local: Boolean) {
        val name = currentState.newMcpName.trim()
        val value = currentState.newMcpValue.trim()
        if (name.isEmpty() || value.isEmpty()) return
        runRow("mcp:$name") {
            if (local) {
                mcps.addLocal(currentState.directory, name, value.split(' ').filter { it.isNotBlank() })
            } else {
                mcps.addRemote(currentState.directory, name, value)
            }
        }
        updateState { it.copy(newMcpName = "", newMcpValue = "") }
    }

    private fun createCredential() {
        val integration = currentState.newCredentialIntegration.trim()
        val key = currentState.newCredentialKey.trim()
        if (integration.isEmpty() || key.isEmpty()) return
        val label = currentState.newCredentialLabel.trim().takeIf { it.isNotEmpty() }
        viewModelScope.launch {
            updateState { it.copy(busy = it.busy + "cred:new", error = null) }
            val result = credentials.createKey(integration, key, label)
            updateState {
                it.copy(
                    busy = it.busy - "cred:new",
                    newCredentialIntegration = "",
                    newCredentialKey = "",
                    newCredentialLabel = "",
                    error = result.exceptionOrNull()?.toUiText(),
                )
            }
            load()
        }
    }

    private fun runRow(key: String, action: suspend () -> Result<*>) {
        if (key in currentState.busy) return
        viewModelScope.launch {
            updateState { it.copy(busy = it.busy + key, error = null) }
            val result = action()
            updateState { it.copy(busy = it.busy - key, error = result.exceptionOrNull()?.toUiText()) }
            load()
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
            val skillsResult = skills.list(directory.ifBlank { null })
            val credentialsResult = credentials.list()
            val configResult = config.modelConfig(directory.ifBlank { null })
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
                    skills = skillsResult.getOrElse { emptyList() },
                    credentials = credentialsResult.getOrElse { emptyList() },
                    modelConfig = configResult.getOrElse { "" },
                    error = error?.toUiText(),
                )
            }
        }
    }
}
