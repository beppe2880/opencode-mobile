package io.github.beppe2880.opencodemobile.fake

import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The demo has no server, so its "Ask AI" only says that one is needed. */
internal class FakeAssistant : AssistantRepository {
    private val _agentAgreed = MutableStateFlow(false)
    override val agentAgreed: StateFlow<Boolean> = _agentAgreed.asStateFlow()

    override suspend fun agreeAgent() {
        _agentAgreed.value = true
    }
}
