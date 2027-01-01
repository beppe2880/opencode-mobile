package io.github.beppe2880.opencodemobile.navigation

import io.github.beppe2880.opencodemobile.feature.chat.AskComposer
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AssistantComposerContent
import io.github.beppe2880.opencodemobile.feature.settings.assistant.AssistantRequest

/** The chat's message box for "Ask AI": Settings cannot depend on the chat, so the app hands it over. */
internal val assistantComposer: AssistantComposerContent = { state ->
    AskComposer(
        text = state.text,
        label = state.label,
        placeholders = state.placeholders,
        onSend = { text, files, references -> state.onSend(AssistantRequest(text, files, references)) },
        busy = state.busy,
        onStop = state.onStop,
        model = state.choices?.model,
        models = state.choices?.models.orEmpty(),
        commands = state.choices?.commands.orEmpty(),
        directory = state.choices?.directory.orEmpty(),
        onPickModel = state.onPickModel,
        agents = state.choices?.agents.orEmpty(),
        agent = state.choices?.agent,
        onSelectAgent = state.onSelectAgent,
    )
}
