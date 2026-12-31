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
    /** Written and taken on the main thread. Retain at most the current navigation. */
    class Pending {
        private var entry: Triple<String, String, FirstPrompt>? = null

        fun put(serverId: String, sessionId: String, prompt: FirstPrompt) {
            entry = Triple(serverId, sessionId, prompt)
        }

        fun take(serverId: String, sessionId: String): FirstPrompt? {
            val (server, session, prompt) = entry ?: return null
            if (server != serverId || session != sessionId) return null
            entry = null
            return prompt
        }
    }
}
