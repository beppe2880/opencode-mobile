package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.StateFlow

/** What "Ask AI" remembers; the agents of the active OpenCode server answer it. */
interface AssistantRepository {
    /** The user agreed to send the settings to their agents, after seeing what is sent. */
    val agentAgreed: StateFlow<Boolean>

    suspend fun agreeAgent()
}
