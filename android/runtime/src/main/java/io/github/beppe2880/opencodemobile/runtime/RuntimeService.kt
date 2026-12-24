package io.github.beppe2880.opencodemobile.runtime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Control endpoint for the OpenCode Mobile client (see [RuntimeContract]) and the foreground
 * service that keeps a started runtime alive, with a Stop action in its notification. Starting
 * comes from the user, with the client's button or this app's screen, or from the client on screen
 * asking to resume a service the user had started and not stopped.
 */
class RuntimeService : Service() {

    private val controller by lazy { runtimeController }
    private lateinit var verifier: CallerVerifier
    private lateinit var messenger: Messenger
    private var scope: CoroutineScope? = null
    private var foreground = false

    override fun onCreate() {
        super.onCreate()
        verifier = CallerVerifier.from(packageManager, packageName, BuildConfig.CLIENT_PACKAGE)
        messenger = Messenger(Handler(Looper.getMainLooper(), ::handle))
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope ->
            scope.launch { controller.status.collect(::onStatus) }
        }
    }

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                // startForegroundService() requires this even when the start is refused.
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(controller.status.value), type)
                foreground = true
                controller.start()
                onStatus(controller.status.value)
            }
            ACTION_STOP -> controller.stop()
        }
        if (!foreground) stopSelf(startId)
        return START_NOT_STICKY
    }

    private fun handle(message: Message): Boolean {
        // The bind permission admits apps signed with this key; only the client may send requests.
        if (!verifier.isTrusted(message.sendingUid)) {
            Log.w(TAG, "Request from an untrusted caller ignored")
            return true
        }
        val status = when (message.what) {
            RuntimeContract.MSG_STATUS -> controller.status.value
            RuntimeContract.MSG_START -> requestStart()
            RuntimeContract.MSG_RESUME -> if (runtimeApplication.wanted) requestStart() else controller.status.value
            RuntimeContract.MSG_STOP -> controller.stop().let { controller.status.value }
            else -> return true
        }
        val reply = Message.obtain(null, message.what).apply { data = bundleOf(RuntimeContract.reply(status)) }
        try {
            message.replyTo?.send(reply)
        } catch (_: RemoteException) {
            // The client went away; it asks again when it reconnects.
        }
        return true
    }

    private fun requestStart(): RuntimeStatus {
        if (controller.status.value == RuntimeStatus.Unavailable) return RuntimeStatus.Unavailable
        return try {
            ContextCompat.startForegroundService(this, startIntent(this))
            controller.start()
            controller.status.value
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException: the request came while no user action allowed it.
            Log.w(TAG, "Start refused: ${e.javaClass.simpleName}")
            RuntimeStatus.Error
        }
    }

    private fun onStatus(status: RuntimeStatus) {
        if (!foreground) return
        when (status) {
            RuntimeStatus.Starting, is RuntimeStatus.Running, RuntimeStatus.Stopping ->
                getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(status))
            RuntimeStatus.Stopped, RuntimeStatus.Error, RuntimeStatus.Unavailable -> {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                foreground = false
                stopSelf()
            }
        }
    }

    private fun notification(status: RuntimeStatus): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.runtime_channel_name), NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(this, 0, Intent(this, RuntimeActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, RuntimeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_runtime)
            .setContentTitle(getString(R.string.runtime_notification_title))
            .setContentText(statusText(this, status))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.runtime_stop), stop)
            .build()
    }

    override fun onDestroy() {
        scope?.cancel()
        scope = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "RuntimeService"
        private const val CHANNEL_ID = "runtime"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_START = "io.github.beppe2880.opencodemobile.runtime.action.START"
        private const val ACTION_STOP = "io.github.beppe2880.opencodemobile.runtime.action.STOP"

        fun startIntent(context: Context): Intent = Intent(context, RuntimeService::class.java).setAction(ACTION_START)

        private fun bundleOf(values: Map<String, Any>) = Bundle().apply {
            values.forEach { (key, value) ->
                when (value) {
                    is Int -> putInt(key, value)
                    else -> putString(key, value.toString())
                }
            }
        }
    }
}

fun statusText(context: Context, status: RuntimeStatus): String = when (status) {
    RuntimeStatus.Unavailable -> context.getString(R.string.runtime_state_unavailable)
    RuntimeStatus.Stopped -> context.getString(R.string.runtime_state_stopped)
    RuntimeStatus.Starting -> context.getString(R.string.runtime_state_starting)
    is RuntimeStatus.Running -> context.getString(R.string.runtime_state_running, status.port)
    RuntimeStatus.Stopping -> context.getString(R.string.runtime_state_stopping)
    RuntimeStatus.Error -> context.getString(R.string.runtime_state_error)
}
