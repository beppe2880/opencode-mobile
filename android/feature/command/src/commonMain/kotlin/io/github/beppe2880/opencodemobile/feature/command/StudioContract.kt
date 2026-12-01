package io.github.beppe2880.opencodemobile.feature.command

import io.github.beppe2880.opencodemobile.core.domain.GeneratedImages
import io.github.beppe2880.opencodemobile.core.domain.ServerVoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.VideoJob
import io.github.beppe2880.opencodemobile.core.domain.WebSearchProviderOption
import io.github.beppe2880.opencodemobile.core.domain.WebSearchResults
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

enum class StudioTab { Text, Image, Video, Search, Voice }

data class StudioState(
    val loading: Boolean = true,
    val error: UiText? = null,
    val tab: StudioTab = StudioTab.Text,
    val busy: Boolean = false,
    val model: String = "openrouter/anthropic/claude-sonnet-4",
    val prompt: String = "",
    val aspect: String = "1:1",
    val textResult: String = "",
    val images: GeneratedImages? = null,
    val video: VideoJob? = null,
    val searchQuery: String = "",
    val searchProviders: List<WebSearchProviderOption> = emptyList(),
    val searchProviderId: String? = null,
    val searchResults: WebSearchResults? = null,
    val voiceEngines: List<ServerVoiceEngine> = emptyList(),
    val selectedVoice: String? = null,
    val voiceSession: String? = null,
)

sealed interface StudioEvent {
    data object Back : StudioEvent
    data class SelectTab(val tab: StudioTab) : StudioEvent
    data class ModelChanged(val value: String) : StudioEvent
    data class PromptChanged(val value: String) : StudioEvent
    data class AspectChanged(val value: String) : StudioEvent
    data object GenerateText : StudioEvent
    data object GenerateImage : StudioEvent
    data object GenerateVideo : StudioEvent
    data object RefreshVideo : StudioEvent
    data class SearchQueryChanged(val value: String) : StudioEvent
    data class SelectProvider(val id: String?) : StudioEvent
    data object RunSearch : StudioEvent
    data class SelectVoice(val model: String) : StudioEvent
    data object StartVoice : StudioEvent
    data object Refresh : StudioEvent
}

sealed interface StudioEffect {
    data object NavigateBack : StudioEffect
}
