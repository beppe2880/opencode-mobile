package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ApprovalsViewModel(
    private val sessions: SessionRepository,
    private val chat: ChatRepository,
) : BaseViewModel<ApprovalsState, ApprovalsEvent, ApprovalsEffect>(ApprovalsState()) {

    private var loadJob: Job? = null

    init {
        load()
    }

    override fun onEvent(event: ApprovalsEvent) {
        when (event) {
            ApprovalsEvent.Refresh -> load()
            ApprovalsEvent.Back -> sendEffect(ApprovalsEffect.NavigateBack)
            is ApprovalsEvent.OpenSession -> sendEffect(ApprovalsEffect.NavigateSession(event.sessionId))
            is ApprovalsEvent.Allow -> reply(event.item, PermissionDecision.Once)
            is ApprovalsEvent.Always -> reply(event.item, PermissionDecision.Always)
            is ApprovalsEvent.Reject -> reply(event.item, PermissionDecision.Reject)
        }
    }

    private fun load() {
        loadJob?.cancel()
        updateState { it.copy(refreshing = !it.loading, error = null) }
        loadJob = viewModelScope.launch {
            val board = sessions.list(limit = 20).getOrElse { emptyList() }
            val items = buildList {
                board.take(12).forEach { session ->
                    chat.permissions(session.id).getOrNull().orEmpty().forEach { request ->
                        add(
                            ApprovalItem(
                                sessionId = session.id,
                                sessionTitle = session.title,
                                kind = ApprovalKind.Permission,
                                requestId = request.id,
                                title = request.action,
                                detail = request.resources.joinToString(" · ").ifBlank { request.message.orEmpty() },
                                canSave = request.canSave,
                            ),
                        )
                    }
                    chat.forms(session.id).getOrNull().orEmpty().forEach { form ->
                        add(
                            ApprovalItem(
                                sessionId = session.id,
                                sessionTitle = session.title,
                                kind = ApprovalKind.Form,
                                requestId = form.id,
                                title = form.title,
                                detail = "${form.fields.size} fields",
                            ),
                        )
                    }
                }
            }
            updateState {
                it.copy(
                    loading = false,
                    refreshing = false,
                    items = items,
                    error = null,
                )
            }
        }
    }

    private fun reply(item: ApprovalItem, decision: PermissionDecision) {
        if (item.kind != ApprovalKind.Permission) {
            sendEffect(ApprovalsEffect.NavigateSession(item.sessionId))
            return
        }
        if (item.requestId in currentState.busy) return
        updateState { it.copy(busy = it.busy + item.requestId) }
        viewModelScope.launch {
            val result = chat.replyPermission(item.sessionId, item.requestId, decision)
            updateState {
                it.copy(
                    busy = it.busy - item.requestId,
                    error = result.exceptionOrNull()?.toUiText(),
                    items = if (result.isSuccess) it.items.filterNot { row -> row.requestId == item.requestId } else it.items,
                )
            }
        }
    }
}
