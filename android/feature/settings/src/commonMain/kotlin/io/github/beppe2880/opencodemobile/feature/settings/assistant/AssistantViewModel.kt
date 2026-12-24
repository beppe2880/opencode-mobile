package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.AiMessage
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AiRole
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import io.github.beppe2880.opencodemobile.core.domain.AssistantSource
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.text.asString
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * "Ask AI" in Settings: sends the request with the list of settings to the user's provider, checks
 * the answer and shows it. The settings change only on [AssistantEvent.Apply], with what was accepted.
 */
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
        setup = assistant.setup.value,
        settings = settings.settings.value,
        updateTarget = appInfo.updateTarget,
        input = start.request.orEmpty(),
        fromChat = start.proposal != null,
        stage = start.review(settings.settings.value) ?: AssistantStage.Idle,
    ),
) {
    private var device: SettingsDevice? = start.device

    /** The messages so far, ending with the last answer; empty at the start of a conversation. */
    private var history: List<AiMessage> = emptyList()

    /** The request on its way, held for the consent or for a retry. */
    private var pending: Pending? = null
    private var askJob: Job? = null
    private val modelJobs = mutableMapOf<AiProvider, Job>()

    /** [message] is what the provider gets for the user's [words]; [previous] is the proposal it adjusts. */
    private class Pending(val words: String, val message: String, val previous: AssistantStage.Review?)

    init {
        viewModelScope.launch { assistant.setup.collect { s -> updateState { it.copy(setup = s) } } }
        if (agents != null && !start.demo && start.proposal == null) {
            viewModelScope.launch {
                agents.server.collectLatest { name ->
                    updateState { it.copy(server = name, choices = null) }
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
            is AssistantEvent.SourceSelected -> {
                updateState { it.copy(agentError = null) }
                viewModelScope.launch { settings.update { it.copy(assistantSource = event.source) } }
            }
            is AssistantEvent.InputChanged -> updateState { it.copy(input = event.text) }
            is AssistantEvent.Send -> send(event.text ?: currentState.input)
            AssistantEvent.Stop -> stop()
            AssistantEvent.Retry -> pending?.let(::submit)
            AssistantEvent.Agree -> {
                val request = pending ?: return
                val consent = currentState.consent ?: return
                updateState { it.copy(consent = null) }
                viewModelScope.launch {
                    if (consent.provider == null) assistant.agreeAgent() else assistant.agree(consent.provider)
                    submit(request)
                }
            }
            AssistantEvent.DismissConsent -> {
                val request = pending
                pending = null
                updateState { it.copy(consent = null, input = it.input.ifBlank { request?.words.orEmpty() }) }
            }
            is AssistantEvent.Configure -> updateState { it.copy(configuring = event.open) }
            is AssistantEvent.ProviderSelected -> change { selectProvider(event.provider) }
            is AssistantEvent.SaveKey -> change {
                val provider = currentState.setup.provider
                saveKey(provider, event.key)
                forgetModels(provider)
            }
            AssistantEvent.RemoveKey -> change { removeKey(currentState.setup.provider) }
            AssistantEvent.UseDictationKey -> change {
                val provider = currentState.setup.provider
                useDictationKey(provider)
                forgetModels(provider)
            }
            is AssistantEvent.AgentSelected -> updateState { state ->
                val choices = state.choices ?: return@updateState state
                // An agent with a model of its own brings it along, as in a new chat.
                val own = choices.agents.firstOrNull { it.id == event.agent }?.model?.takeIf { ref -> choices.models.any { it.ref.key == ref.key } }
                state.copy(choices = choices.copy(agent = event.agent, model = own ?: choices.model))
            }
            is AssistantEvent.AgentModelSelected -> updateState { it.copy(choices = it.choices?.copy(model = event.model)) }
            is AssistantEvent.PickModel -> {
                updateState { it.copy(pickingModel = event.open) }
                if (currentState.source == AssistantSource.Agent) return
                val list = currentState.models[currentState.setup.provider]
                if (event.open && (list == null || list.error != null)) loadModels()
            }
            AssistantEvent.ReloadModels -> loadModels()
            is AssistantEvent.ModelSelected -> {
                updateState { it.copy(pickingModel = false, error = null) }
                change { selectModel(currentState.setup.provider, event.model) }
            }
            is AssistantEvent.Focus -> review { it.copy(focus = event.option) }
            is AssistantEvent.Accept -> review {
                val device = device ?: return
                it.copy(proposal = it.proposal.toggled(event.option, event.accepted, currentState.settings, device), focus = event.option)
            }
            is AssistantEvent.AcceptAll -> review { it.copy(proposal = it.proposal.toggledAll(event.accepted)) }
            AssistantEvent.Apply -> apply()
            AssistantEvent.Discard -> if (currentState.fromChat) sendEffect(AssistantEffect.NavigateBack) else restart(AssistantStage.Idle)
            AssistantEvent.Undo -> {
                val applied = currentState.stage as? AssistantStage.Applied ?: return
                if (applied.undone) return
                updateState { it.copy(stage = applied.copy(undone = true)) }
                viewModelScope.launch { this@AssistantViewModel.applied.undo(applied.changes) }
            }
        }
    }

    private fun change(block: suspend AssistantRepository.() -> Unit) {
        // A refused key or a missing model is no longer what is set up.
        updateState { it.copy(error = null) }
        viewModelScope.launch { assistant.block() }
    }

    private inline fun review(transform: (AssistantStage.Review) -> AssistantStage) {
        val stage = currentState.stage as? AssistantStage.Review ?: return
        val next = transform(stage)
        updateState { it.copy(stage = next) }
    }

    private fun send(words: String) {
        val request = words.trim().take(MAX_REQUEST)
        if (request.isEmpty() || currentState.stage == AssistantStage.Asking) return
        if (!currentState.ready) {
            // The words wait in the field while the provider is set up.
            updateState { it.copy(input = words, configuring = true) }
            return
        }
        val review = currentState.stage as? AssistantStage.Review
        if (review == null) history = emptyList()
        updateState { it.copy(input = "", asked = if (review == null) emptyList() else it.asked) }
        submit(Pending(request, review?.proposal?.adjustment(request) ?: request, review))
    }

    private fun submit(request: Pending) {
        val device = device ?: return
        if (currentState.stage == AssistantStage.Asking) return
        pending = request
        if (currentState.source == AssistantSource.Agent) {
            askAgent(request, device)
            return
        }
        askJob = viewModelScope.launch {
            val before = settings.settings.value
            val messages = history + AiMessage(AiRole.User, request.message)
            val sent = AiRequest(assistantInstructions(settingsCatalog(before, device, text)), messages, answerSchema(offeredOptions(before, device)))
            // One provider for the consent and the request, whatever is picked meanwhile.
            val setup = assistant.setup.value
            if (setup.provider !in setup.agreed) {
                val text = (listOf(sent.instructions) + messages.map { it.text }).joinToString("\n\n")
                updateState { it.copy(consent = Consent(setup.provider, text)) }
                return@launch
            }
            updateState {
                val asked = if (it.asked.lastOrNull() == request.words) it.asked else it.asked + request.words
                it.copy(stage = AssistantStage.Asking, error = null, asked = asked)
            }
            val result = assistant.ask(setup.provider, sent)
            val draft = result.getOrNull()?.let(::parseDraft)
            if (draft == null) {
                val error = result.exceptionOrNull()?.let { it as? AssistantError ?: AssistantError.Network(it) } ?: AssistantError.Unusable()
                // An adjustment that failed leaves the proposal as it was.
                updateState { it.copy(stage = request.previous ?: AssistantStage.Idle, error = error) }
                return@launch
            }
            pending = null
            val proposal = draft.validated(settings.settings.value, device)
            history = messages + AiMessage(AiRole.Assistant, proposal.asAnswer())
            updateState { it.copy(stage = AssistantStage.Review(proposal, proposal.changes.firstOrNull()?.option)) }
        }
    }

    /** Starts a chat with the user's words, the settings attached, and opens it: the answer comes there. */
    private fun askAgent(request: Pending, device: SettingsDevice) {
        askJob = viewModelScope.launch {
            val context = agentInstructions(settingsCatalog(settings.settings.value, device, text))
            if (!assistant.setup.value.agentAgreed) {
                updateState { it.copy(consent = Consent(null, request.words + "\n\n" + context)) }
                return@launch
            }
            updateState { it.copy(stage = AssistantStage.Asking, agentError = null, error = null, asked = listOf(request.words)) }
            val chats = agents ?: return@launch
            val choices = currentState.choices?.let { Result.success(it) } ?: chats.choices()
            val result = choices.fold({ chats.start(it, request.words, context) }, { Result.failure(it) })
            pending = if (result.isSuccess) null else request
            updateState {
                it.copy(
                    stage = AssistantStage.Idle,
                    asked = emptyList(),
                    agentError = result.exceptionOrNull()?.toUiText(),
                    input = if (result.isSuccess) "" else request.words,
                )
            }
            result.onSuccess { sendEffect(AssistantEffect.OpenChat(it)) }
        }
    }

    private fun stop() {
        val request = pending ?: return
        askJob?.cancel()
        pending = null
        updateState { it.copy(stage = request.previous ?: AssistantStage.Idle, asked = it.asked.dropLast(1), input = it.input.ifBlank { request.words }) }
    }

    private fun apply() {
        val review = currentState.stage as? AssistantStage.Review ?: return
        if (review.proposal.accepted.isEmpty()) return
        // Not again while the settings are written.
        updateState { it.copy(stage = AssistantStage.Asking) }
        viewModelScope.launch {
            restart(AssistantStage.Applied(applied.apply(review.proposal, start.proposal)))
        }
    }

    /** The next request starts a new conversation. */
    private fun restart(stage: AssistantStage) {
        history = emptyList()
        pending = null
        updateState { it.copy(stage = stage, error = null, asked = if (stage == AssistantStage.Idle) emptyList() else it.asked) }
    }

    private fun forgetModels(provider: AiProvider) = updateState { it.copy(models = it.models - provider) }

    private fun loadModels() {
        val provider = currentState.setup.provider
        modelJobs[provider]?.cancel()
        fun set(list: ModelList) = updateState { it.copy(models = it.models + (provider to list)) }
        set(ModelList(models = currentState.models[provider]?.models.orEmpty(), loading = true))
        modelJobs[provider] = viewModelScope.launch {
            assistant.models(provider).fold(
                onSuccess = { set(ModelList(it)) },
                onFailure = { set(ModelList(error = it as? AssistantError ?: AssistantError.Network(it))) },
            )
        }
    }

    private companion object {
        const val MAX_REQUEST = 2_000
    }
}

/** The answer of a chat, checked and ready to review; null when there is none that can be read. */
private fun AssistantStart.review(settings: AppSettings): AssistantStage? {
    val proposal = parseDraft(proposal ?: return null)?.validated(settings, device ?: return null) ?: return null
    return AssistantStage.Review(proposal, proposal.changes.firstOrNull()?.option)
}
