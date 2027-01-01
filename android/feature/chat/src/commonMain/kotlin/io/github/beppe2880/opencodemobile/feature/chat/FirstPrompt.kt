package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptReference

/** A confirmed first message, passed in memory so files are never serialized into a route. */
class FirstPrompt(
    val text: String,
    val attachments: List<PromptAttachment>,
    val references: List<PromptReference>,
    val commands: List<Command>,
) {
    /** What waits for its chat to open. Written and taken on the main thread. */
    class Pending {
        private val prompts = mutableMapOf<Pair<String, String>, FirstPrompt>()

        fun put(serverId: String, sessionId: String, prompt: FirstPrompt) {
            prompts[serverId to sessionId] = prompt
        }

        fun take(serverId: String, sessionId: String): FirstPrompt? = prompts.remove(serverId to sessionId)
    }
}
