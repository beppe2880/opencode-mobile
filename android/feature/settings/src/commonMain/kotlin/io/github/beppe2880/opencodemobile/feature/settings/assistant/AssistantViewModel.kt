package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.asString
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Starts a chat on the active server. Changes are reviewed separately from the chat. */
class AssistantViewModel(
    private val assistant: AssistantRepository,
    private val settings: SettingsRepository,
    appInfo: AppInfo,
    private val start: AssistantStart = AssistantStart(),
    private val agents: AgentChats? = null,
    private val applied: AppliedProposals = AppliedProposals(settings),
    private val text: suspend (UiText) -> String = { it.asString() },
) : BaseViewModel<AssistantState, AssistantEvent, AssistantEffect>(
    AssistantState(
        settings = settings.settings.value,
        updateTarget = appInfo.updateTarget,
        input = start.request.orEmpty(),
        fromChat = start.proposal != null,
        stage = start.review(settings.settings.value) ?: AssistantStage.Idle,
    ),
) {
    private var device: SettingsDevice? = start.device

    private var pending: AssistantRequest? = null

    /** From the tap on Send to the opened chat: while it runs, another tap does nothing. */
    private var askJob: Job? = null

    init {
        if (agents != null && !start.demo && start.proposal == null) {
            viewModelScope.launch {
                agents.server.collectLatest { name ->
                    updateState { it.copy(server = name, choices = null, pickingModel = false) }
                    if (name == null) return@collectLatest
                    // A failure shows once it matters: sending reads them again.
                    agents.choices().onSuccess { choices -> updateState { it.copy(choices = choices) } }
                }
            }
        }
        viewModelScope.launch { settings.settings.collect { s -> updateState { it.copy(settings = s) } } }
    }

    override fun onEvent(event: AssistantEvent) {
        when (event) {
            AssistantEvent.Back -> sendEffect(AssistantEffect.NavigateBack)
            is AssistantEvent.DeviceChanged -> device = event.device
            is AssistantEvent.Send -> send(event)
            AssistantEvent.Stop -> stop()
            AssistantEvent.Retry -> pending?.let(::submit)
            AssistantEvent.Agree -> {
                val request = pending ?: return
                if (currentState.consent == null || currentState.server == null) return
                updateState { it.copy(consent = null) }
                askJob = viewModelScope.launch {
                    assistant.agreeAgent()
                    ask(request)
                }
            }
            AssistantEvent.DismissConsent -> {
                val request = pending
                pending = null
                updateState { it.copy(consent = null, input = it.input.ifBlank { request?.words.orEmpty() }) }
            }
            is AssistantEvent.AgentSelected -> updateState { state ->
                val choices = state.choices ?: return@updateState state
                // An agent with a model of its own brings it along, as in a new chat.
                val own = choices.agents.firstOrNull { it.id == event.agent }?.model?.takeIf { ref -> choices.models.any { it.ref.key == ref.key } }
                state.copy(choices = choices.copy(agent = event.agent, model = own ?: choices.model))
            }
            is AssistantEvent.AgentModelSelected -> updateState { it.copy(choices = it.choices?.copy(model = event.model)) }
            is AssistantEvent.PickModel -> updateState { it.copy(pickingModel = event.open) }
            is AssistantEvent.Focus -> review { it.copy(focus = event.option) }
            is AssistantEvent.Accept -> review {
                val device = device ?: return
                it.copy(proposal = it.proposal.toggled(event.option, event.accepted, currentState.settings, device), focus = event.option)
            }
            is AssistantEvent.AcceptAll -> review { it.copy(proposal = it.proposal.toggledAll(event.accepted)) }
            AssistantEvent.Apply -> apply()
            AssistantEvent.Discard -> sendEffect(AssistantEffect.NavigateBack)
            AssistantEvent.Undo -> {
                val applied = currentState.stage as? AssistantStage.Applied ?: return
                if (applied.undone) return
                updateState { it.copy(stage = applied.copy(undone = true)) }
                viewModelScope.launch { this@AssistantViewModel.applied.undo(applied.changes) }
            }
        }
    }

    private inline fun review(transform: (AssistantStage.Review) -> AssistantStage) {
        val stage = currentState.stage as? AssistantStage.Review ?: return
        val next = transform(stage)
        updateState { it.copy(stage = next) }
    }

    private fun send(event: AssistantEvent.Send) {
        val words = (event.text ?: currentState.input).trim()
        if (words.isEmpty() && event.attachments.isEmpty()) return
        if (currentState.server == null) {
            updateState { it.copy(input = words) }
            return
        }
        submit(AssistantRequest(words, event.attachments, event.references))
    }

    private fun submit(request: AssistantRequest) {
        if (currentState.server == null || currentState.stage == AssistantStage.Asking) return
        if (askJob?.isActive == true || currentState.consent != null) return
        pending = request
        updateState { it.copy(input = "", agentError = null) }
        askJob = viewModelScope.launch { ask(request) }
    }

    private suspend fun ask(request: AssistantRequest) {
        val device = device ?: return
        val chats = agents ?: return
        val context = agentInstructions(settingsCatalog(settings.settings.value, device, text))
        if (!assistant.agentAgreed.value) {
            val summary = listOf(request.words) + request.attachments.map { it.name }
            updateState { it.copy(consent = summary.joinToString("\n") + "\n\n" + context) }
            return
        }
        updateState { it.copy(stage = AssistantStage.Asking, asked = request.words.takeIf(String::isNotBlank)) }
        val choices = currentState.choices?.let { Result.success(it) } ?: chats.choices()
        val result = choices.fold({ chats.start(it, request, context) }, { Result.failure(it) })
        // Stopped meanwhile: the words are already back in the box.
        currentCoroutineContext().ensureActive()
        result.fold(
            onSuccess = {
                // Still starting until the chat takes the place of this page.
                pending = null
                sendEffect(AssistantEffect.OpenChat(it))
            },
            onFailure = { error ->
                updateState { it.copy(stage = AssistantStage.Idle, asked = null, agentError = error.toUiText(), input = request.words) }
            },
        )
    }

    private fun stop() {
        val request = pending ?: return
        askJob?.cancel()
        askJob = null
        pending = null
        updateState { it.copy(stage = AssistantStage.Idle, asked = null, input = it.input.ifBlank { request.words }) }
    }

    private fun apply() {
        val review = currentState.stage as? AssistantStage.Review ?: return
        if (review.proposal.accepted.isEmpty()) return
        // Not again while the settings are written.
        updateState { it.copy(stage = AssistantStage.Asking) }
        viewModelScope.launch {
            val changes = applied.apply(review.proposal, start.proposal)
            updateState { it.copy(stage = AssistantStage.Applied(changes)) }
        }
    }
}

/** The answer of a chat, checked and ready to review; null when there is none that can be read. */
private fun AssistantStart.review(settings: AppSettings): AssistantStage? {
    val proposal = parseDraft(proposal ?: return null)?.validated(settings, device ?: return null) ?: return null
    return AssistantStage.Review(proposal, proposal.changes.firstOrNull()?.option)
}
