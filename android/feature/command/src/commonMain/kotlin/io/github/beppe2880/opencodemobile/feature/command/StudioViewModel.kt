package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.GenerateRepository
import io.github.beppe2880.opencodemobile.core.domain.VoiceServiceRepository
import io.github.beppe2880.opencodemobile.core.domain.WebsearchRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.launch

class StudioViewModel(
    private val generate: GenerateRepository,
    private val search: WebsearchRepository,
    private val voice: VoiceServiceRepository,
) : BaseViewModel<StudioState, StudioEvent, StudioEffect>(StudioState()) {

    init {
        refresh()
    }

    override fun onEvent(event: StudioEvent) {
        when (event) {
            StudioEvent.Back -> sendEffect(StudioEffect.NavigateBack)
            StudioEvent.Refresh -> refresh()
            is StudioEvent.SelectTab -> updateState { it.copy(tab = event.tab) }
            is StudioEvent.ModelChanged -> updateState { it.copy(model = event.value) }
            is StudioEvent.PromptChanged -> updateState { it.copy(prompt = event.value) }
            is StudioEvent.AspectChanged -> updateState { it.copy(aspect = event.value) }
            StudioEvent.GenerateText -> run { generate.text(currentState.prompt, currentState.model) }
            StudioEvent.GenerateImage -> run {
                generate.image(currentState.model, currentState.prompt, aspect = currentState.aspect)
            }
            StudioEvent.GenerateVideo -> run {
                generate.video(currentState.model, currentState.prompt, aspect = currentState.aspect)
            }
            StudioEvent.RefreshVideo -> {
                val id = currentState.video?.id ?: return
                run { generate.videoStatus(id) }
            }
            is StudioEvent.SearchQueryChanged -> updateState { it.copy(searchQuery = event.value) }
            is StudioEvent.SelectProvider -> updateState { it.copy(searchProviderId = event.id) }
            StudioEvent.RunSearch -> run {
                search.query(currentState.searchQuery, currentState.searchProviderId)
            }
            is StudioEvent.SelectVoice -> updateState { it.copy(selectedVoice = event.model, voiceSession = null) }
            StudioEvent.StartVoice -> {
                val model = currentState.selectedVoice ?: return
                run {
                    voice.session(model, WEBSOCKET_TRANSPORT)
                }
            }
        }
    }

    private fun run(action: suspend () -> Result<*>) {
        if (currentState.busy) return
        viewModelScope.launch {
            updateState { it.copy(busy = true, error = null) }
            val result = action()
            updateState { state ->
                when (val value = result.getOrNull()) {
                    is String -> state.copy(busy = false, textResult = value)
                    is io.github.beppe2880.opencodemobile.core.domain.GeneratedImages -> state.copy(busy = false, images = value)
                    is io.github.beppe2880.opencodemobile.core.domain.VideoJob -> state.copy(busy = false, video = value)
                    is io.github.beppe2880.opencodemobile.core.domain.WebSearchResults -> state.copy(busy = false, searchResults = value)
                    is io.github.beppe2880.opencodemobile.core.domain.ServerVoiceSession -> state.copy(busy = false, voiceSession = value.transport)
                    else -> state.copy(busy = false)
                }.copy(error = result.exceptionOrNull()?.toUiText())
            }
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            updateState { it.copy(loading = true, error = null) }
            val providers = search.providers().getOrElse { emptyList() }
            val engines = voice.models().getOrElse { emptyList() }
            updateState {
                it.copy(
                    loading = false,
                    searchProviders = providers,
                    searchProviderId = it.searchProviderId ?: providers.firstOrNull()?.id,
                    voiceEngines = engines,
                    selectedVoice = it.selectedVoice ?: engines.firstOrNull { engine -> engine.available }?.model,
                )
            }
        }
    }

    private companion object {
        /** Minimal websocket descriptor accepted by `POST /experimental/voice/session`. */
        const val WEBSOCKET_TRANSPORT = """{"type":"websocket"}"""
    }
}
