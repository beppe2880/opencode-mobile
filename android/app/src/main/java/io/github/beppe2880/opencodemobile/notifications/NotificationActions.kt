package io.github.beppe2880.opencodemobile.notifications

import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import io.github.beppe2880.opencodemobile.core.domain.FormAnswer
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.initialAnswers
import io.github.beppe2880.opencodemobile.core.domain.reply

/**
 * The work behind the notification action buttons, separate from the Android plumbing so it can
 * be unit tested. Every action starts [SessionMonitorService] on success: the answer resumes a
 * run that the monitor would otherwise not follow, because it stopped while the app was blind.
 */
internal class NotificationActions(
    private val chat: ChatRepository,
    private val notifier: MonitorNotifier,
    private val startMonitor: () -> Unit = {},
) {

    /** Sends the inline reply and replaces its "finished" notification with the sent state. */
    suspend fun reply(sessionId: String, sessionTitle: String?, text: String) {
        chat.prompt(sessionId, text).fold(
            onSuccess = {
                notifier.replySent(sessionId, sessionTitle)
                startMonitor()
            },
            onFailure = {
                // Remove the direct-reply notification still showing the sent text.
                notifier.cancelFinished(sessionId)
                notifier.showReplyFailed(sessionId)
            },
        )
    }

    /**
     * Answers one option of a single-choice form. When the pending form can be read, its
     * [reply] adds the preset answers of hidden fields and drops fields the conditions hide;
     * the raw answer is still sent if the form is gone.
     */
    suspend fun answerForm(sessionId: String, formId: String, fieldKey: String, answerValue: String) {
        val answer = mapOf(fieldKey to FormAnswer.Text(answerValue))
        val form = chat.forms(sessionId).getOrNull()?.firstOrNull { it.id == formId }
        val answers = form?.reply(form.initialAnswers() + answer) ?: answer
        chat.replyForm(sessionId, formId, answers).fold(
            onSuccess = { startMonitor() },
            onFailure = { notifier.showReplyFailed(formId) },
        )
    }

    /** Answers a permission request from its Allow / Reject buttons. */
    suspend fun answerPermission(sessionId: String, requestId: String, decision: PermissionDecision) {
        chat.replyPermission(sessionId, requestId, decision).fold(
            onSuccess = { startMonitor() },
            onFailure = { notifier.showReplyFailed(requestId) },
        )
    }
}
