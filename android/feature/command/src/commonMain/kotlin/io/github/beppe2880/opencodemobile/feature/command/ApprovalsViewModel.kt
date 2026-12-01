package io.github.beppe2880.opencodemobile.feature.command

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.ApprovalAdminRepository
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ApprovalsViewModel(
    private val approvals: ApprovalAdminRepository,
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
            is ApprovalsEvent.RevokeSaved -> revokeSaved(event.id)
        }
    }

    private fun load() {
        loadJob?.cancel()
        updateState { it.copy(refreshing = !it.loading, error = null) }
        loadJob = viewModelScope.launch {
            val board = sessions.list(limit = 20).getOrElse { emptyList() }
            val titles = board.associate { it.id to it.title }
            val pending = approvals.pending().getOrElse { emptyList() }
            val items = buildList {
                pending.forEach { entry ->
                    add(
                        ApprovalItem(
                            sessionId = entry.sessionId,
                            sessionTitle = titles[entry.sessionId] ?: entry.sessionId,
                            kind = ApprovalKind.Permission,
                            requestId = entry.request.id,
                            title = entry.request.action,
                            detail = entry.request.resources.joinToString(" · ").ifBlank { entry.request.message.orEmpty() },
                            canSave = entry.request.canSave,
                        ),
                    )
                }
                board.take(12).forEach { session ->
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
            val saved = approvals.saved().getOrElse { emptyList() }
            updateState {
                it.copy(
                    loading = false,
                    refreshing = false,
                    items = items,
                    saved = saved,
                    error = null,
                )
            }
        }
    }

    private fun revokeSaved(id: String) {
        viewModelScope.launch {
            val result = approvals.removeSaved(id)
            updateState {
                it.copy(
                    saved = if (result.isSuccess) it.saved.filterNot { rule -> rule.id == id } else it.saved,
                    error = result.exceptionOrNull()?.toUiText(),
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
