package io.github.beppe2880.opencodemobile.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.beppe2880.opencodemobile.core.data.di.AppScope
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.component.inject

/**
 * Handles form answer actions from notifications.
 *
 * This receiver is triggered when a user taps on a form option button in a notification.
 * It extracts the form ID and selected answer, then answers it through [NotificationActions],
 * which reuses [io.github.beppe2880.opencodemobile.core.domain.Form.reply] for preset answers
 * and conditions.
 */
class FormAnswerReceiver : BroadcastReceiver(), KoinComponent {

    private val chat: ChatRepository by inject()
    private val notifier: MonitorNotifier by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FORM_ANSWER) return
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: return
        val formId = intent.getStringExtra(EXTRA_FORM_ID) ?: return
        val fieldKey = intent.getStringExtra(EXTRA_FIELD_KEY) ?: return
        val answerValue = intent.getStringExtra(EXTRA_ANSWER_VALUE) ?: return

        notifier.cancelAttention(formId)
        val result = goAsync()
        get<CoroutineScope>(AppScope).launch {
            try {
                NotificationActions(chat, notifier) { SessionMonitorService.start(context) }
                    .answerForm(sessionId, formId, fieldKey, answerValue)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val ACTION_FORM_ANSWER = "io.github.beppe2880.opencodemobile.action.FORM_ANSWER"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_FORM_ID = "form_id"
        const val EXTRA_FIELD_KEY = "field_key"
        const val EXTRA_ANSWER_VALUE = "answer_value"
    }
}
