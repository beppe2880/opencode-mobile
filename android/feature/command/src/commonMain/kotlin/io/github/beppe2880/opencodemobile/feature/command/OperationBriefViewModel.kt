package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionInsightRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class OperationBriefViewModel(
    private val sessionId: String,
    private val sessions: SessionRepository,
    private val chat: ChatRepository,
    private val insight: SessionInsightRepository,
) : BaseViewModel<OperationBriefState, OperationBriefEvent, OperationBriefEffect>(
    OperationBriefState(sessionId = sessionId),
) {
    private var loadJob: Job? = null

    init {
        load()
    }

    override fun onEvent(event: OperationBriefEvent) {
        when (event) {
            OperationBriefEvent.Back -> sendEffect(OperationBriefEffect.NavigateBack)
            OperationBriefEvent.Refresh -> load()
            is OperationBriefEvent.SelectTab -> updateState { it.copy(tab = event.tab) }
            OperationBriefEvent.OpenChat -> sendEffect(OperationBriefEffect.NavigateChat(sessionId))
            OperationBriefEvent.Fork -> runBusy {
                sessions.fork(sessionId).onSuccess { fork ->
                    sendEffect(OperationBriefEffect.NavigateChat(fork.id))
                }
            }
            OperationBriefEvent.Compact -> runBusy { chat.compact(sessionId) }
            OperationBriefEvent.Interrupt -> runBusy { chat.interrupt(sessionId) }
            OperationBriefEvent.Background -> runBusy { chat.background(sessionId) }
            is OperationBriefEvent.NewKeyChanged -> updateState { it.copy(newKey = event.value) }
            is OperationBriefEvent.NewValueChanged -> updateState { it.copy(newValue = event.value) }
            OperationBriefEvent.AddInstruction -> addInstruction()
            is OperationBriefEvent.RemoveInstruction -> viewModelScope.launch {
                updateState { it.copy(busy = true) }
                val result = insight.removeInstruction(sessionId, event.key)
                updateState {
                    it.copy(
                        busy = false,
                        error = result.exceptionOrNull()?.toUiText(),
                        instructions = if (result.isSuccess) it.instructions.filterNot { row -> row.key == event.key } else it.instructions,
                    )
                }
            }
        }
    }

    private fun runBusy(action: suspend () -> Result<*>) {
        if (currentState.busy) return
        updateState { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val result = action()
            updateState { it.copy(busy = false, error = result.exceptionOrNull()?.toUiText()) }
            load()
        }
    }

    private fun addInstruction() {
        val key = currentState.newKey.trim()
        val value = currentState.newValue.trim()
        if (key.isEmpty() || value.isEmpty()) return
        viewModelScope.launch {
            updateState { it.copy(busy = true) }
            val result = insight.putInstruction(sessionId, key, value)
            updateState {
                it.copy(
                    busy = false,
                    newKey = "",
                    newValue = "",
                    error = result.exceptionOrNull()?.toUiText(),
                )
            }
            if (result.isSuccess) load()
        }
    }

    private fun load() {
        loadJob?.cancel()
        updateState { it.copy(refreshing = !it.loading, error = null) }
        loadJob = viewModelScope.launch {
            val session = sessions.get(sessionId)
            val context = insight.context(sessionId).getOrElse { it.message ?: "Context unavailable" }
            val log = insight.log(sessionId).getOrElse { it.message ?: "Log unavailable" }
            val instructions = insight.instructions(sessionId).getOrElse { emptyList() }
            val inbox = chat.inbox(sessionId).getOrElse { emptyList() }
            updateState {
                it.copy(
                    loading = false,
                    refreshing = false,
                    session = session.getOrNull(),
                    context = context,
                    log = log,
                    instructions = instructions,
                    inbox = inbox,
                    error = session.exceptionOrNull()?.toUiText(),
                )
            }
        }
    }
}
