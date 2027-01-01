package io.github.beppe2880.opencodemobile.core.data.assistant

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

internal class PreferencesAssistantRepository(private val prefs: Settings) : AssistantRepository {
    private val _agentAgreed = MutableStateFlow(prefs.getBoolean(AGENT_AGREED, false))
    override val agentAgreed: StateFlow<Boolean> = _agentAgreed.asStateFlow()

    override suspend fun agreeAgent() {
        withContext(Dispatchers.IO) { prefs.putBoolean(AGENT_AGREED, true) }
        _agentAgreed.value = true
    }

    private companion object {
        const val AGENT_AGREED = "assistant_agent_agreed"
    }
}
