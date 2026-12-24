package io.github.beppe2880.opencodemobile.navigation

import io.github.beppe2880.opencodemobile.feature.chat.AskComposer
import io.github.beppe2880.opencodemobile.feature.chat.ModelLabel
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AssistantComposerContent

/** The chat's message box for "Ask AI": Settings cannot depend on the chat, so the app hands it over. */
internal val assistantComposer: AssistantComposerContent = { state ->
    AskComposer(
        text = state.text,
        onTextChange = state.onTextChange,
        label = state.label,
        placeholders = state.placeholders,
        canSend = state.canSend,
        onSend = state.onSend,
        busy = state.busy,
        onStop = state.onStop,
        model = state.model,
        modelLabel = state.modelName?.let { ModelLabel(it, state.providerName.orEmpty()) },
        onPickModel = state.onPickModel,
        testTagPrefix = "assistant",
        agents = state.agents,
        agent = state.agent,
        onSelectAgent = state.onSelectAgent,
        agentOutline = state.agentOutline,
    )
}
