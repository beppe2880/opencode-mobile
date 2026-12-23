package io.github.beppe2880.opencodemobile.fake

import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import io.github.beppe2880.opencodemobile.core.domain.AssistantSetup
import io.github.beppe2880.opencodemobile.core.domain.AssistantSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The demo's "Ask AI": already set up, with canned answers to the examples it suggests. Nothing
 * reaches a provider, and keys typed in the demo are dropped.
 */
internal class FakeAssistant : AssistantRepository {
    private val model = AiModel("demo/sample-model", "Sample model")
    private val _setup = MutableStateFlow(
        AssistantSetup(models = AiProvider.entries.associateWith { model }, keys = AiProvider.entries.toSet()),
    )
    override val setup: StateFlow<AssistantSetup> = _setup.asStateFlow()

    override suspend fun selectSource(source: AssistantSource) = _setup.update { it.copy(source = source) }
    override suspend fun agreeAgent() = _setup.update { it.copy(agentAgreed = true) }
    override suspend fun hideShortcut() = _setup.update { it.copy(shortcutHidden = true) }
    override suspend fun selectProvider(provider: AiProvider) = _setup.update { it.copy(provider = provider) }
    override suspend fun selectModel(provider: AiProvider, model: AiModel) = _setup.update { it.copy(models = it.models + (provider to model)) }
    override suspend fun saveKey(provider: AiProvider, key: String) = _setup.update { it.copy(keys = it.keys + provider) }
    override suspend fun removeKey(provider: AiProvider) = _setup.update { it.copy(keys = it.keys - provider) }
    override suspend fun useDictationKey(provider: AiProvider) = saveKey(provider, "")
    override suspend fun agree(provider: AiProvider) = _setup.update { it.copy(agreed = it.agreed + provider) }

    override suspend fun models(provider: AiProvider): Result<List<AiModel>> {
        delay(400)
        return Result.success(listOf(model))
    }

    override suspend fun ask(provider: AiProvider, request: AiRequest): Result<String> {
        delay(1_200)
        val words = request.messages.last().text.lowercase()
        return Result.success(
            when {
                listOf("code", "cod", "cost").any { it in words } -> CODE
                listOf("live", "edit", "read").any { it in words } -> LIVE
                listOf("smaller", "bit", "less").any { it in words } -> SMALLER
                else -> COMPACT
            },
        )
    }

    private companion object {
        const val COMPACT = """{"summary":"A denser chat, with less text around each answer.","changes":[
            {"setting":"ChatTextSize","value":"90","reason":"More of each answer fits on the screen."},
            {"setting":"ToolMediaSize","value":"Small","reason":"Screenshots take less room."},
            {"setting":"CompactComposerOnScroll","value":"true","reason":"The message box shrinks while you read."},
            {"setting":"ShowCost","value":"false","reason":"One less line under each answer."}]}"""
        const val SMALLER = """{"summary":"The same, with even smaller text.","changes":[
            {"setting":"ChatTextSize","value":"80","reason":"Noticeably smaller answers."},
            {"setting":"ToolMediaSize","value":"Small","reason":"Screenshots take less room."},
            {"setting":"CompactComposerOnScroll","value":"true","reason":"The message box shrinks while you read."}]}"""
        const val CODE = """{"summary":"Larger code, and no costs under the answers.","changes":[
            {"setting":"CodeTextSize","value":"120","reason":"Code blocks and diffs are easier to read."},
            {"setting":"ShowCost","value":"false","reason":"The price of each turn is hidden."}]}"""
        const val LIVE = """{"summary":"Edits open while they happen; reads stay closed.","changes":[
            {"setting":"LiveEdits","value":"true","reason":"You see each diff as soon as it is applied."},
            {"setting":"LiveReads","value":"false","reason":"Files being read stay on one line."},
            {"setting":"LiveThinking","value":"false","reason":"Only edits open by themselves."}]}"""
    }
}
