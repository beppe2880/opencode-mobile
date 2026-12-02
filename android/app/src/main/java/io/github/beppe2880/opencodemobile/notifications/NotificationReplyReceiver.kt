package io.github.beppe2880.opencodemobile.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import io.github.beppe2880.opencodemobile.core.data.di.AppScope
import io.github.beppe2880.opencodemobile.core.domain.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.component.inject

/** Handles inline replies from finished-session notifications. */
class NotificationReplyReceiver : BroadcastReceiver(), KoinComponent {

    private val chat: ChatRepository by inject()
    private val notifier: MonitorNotifier by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REPLY) return
        val sessionId = intent.getStringExtra(EXTRA_SESSION_ID) ?: return
        val sessionTitle = intent.getStringExtra(EXTRA_SESSION_TITLE)
        val result = RemoteInput.getResultsFromIntent(intent)
        val text = result?.getCharSequence(KEY_REPLY)?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return
        val goAsync = goAsync()
        get<CoroutineScope>(AppScope).launch {
            try {
                // A notification action lets the app start the foreground service, so the next
                // run is followed even though the monitor stopped while the app was hidden.
                NotificationActions(chat, notifier) { SessionMonitorService.start(context) }
                    .reply(sessionId, sessionTitle, text)
            } finally {
                goAsync.finish()
            }
        }
    }

    companion object {
        const val ACTION_REPLY = "io.github.beppe2880.opencodemobile.action.REPLY_FINISHED"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_SESSION_TITLE = "session_title"
        const val KEY_REPLY = "reply_text"
    }
}
