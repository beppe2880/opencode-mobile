package io.github.beppe2880.opencodemobile.runtime

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntime
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntimeState
import io.github.beppe2880.opencodemobile.core.domain.settle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Controls the companion app [runtimePackage] through its `RuntimeService` (see [RuntimeProtocol]).
 * Before every bind the companion must be signed with this app's key, declare the control
 * permission at signature level and guard an exported service with it; the bind is explicit, and
 * only answers sent by the companion are read. Nothing is logged: answers carry the password.
 */
class AndroidLocalRuntime(
    private val context: Context,
    private val runtimePackage: String,
) : LocalRuntime {

    override val supported: Boolean = true

    private val component = ComponentName(runtimePackage, RuntimeProtocol.SERVICE_CLASS)
    private val permission = RuntimeProtocol.controlPermission(runtimePackage)
    private val main = Handler(Looper.getMainLooper())

    override suspend fun status(): LocalRuntimeState = request(RuntimeProtocol.STATUS)

    /**
     * The short control exchanges end before the client starts using HTTP. Keep a second,
     * credential-free binding while the UI depends on the local server, so Android raises the
     * companion with this app: some vendors otherwise throttle it while it serves requests.
     * No START command: binding alone must never launch the engine.
     */
    suspend fun holdWhileVisible() = withContext(Dispatchers.Main.immediate) {
        if (trustedUid() == null) return@withContext
        val disconnected = CompletableDeferred<Unit>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) = Unit

            // Android reconnects this binding automatically if the process returns.
            override fun onServiceDisconnected(name: ComponentName) = Unit

            override fun onBindingDied(name: ComponentName) {
                disconnected.complete(Unit)
            }

            override fun onNullBinding(name: ComponentName) {
                disconnected.complete(Unit)
            }
        }
        try {
            val bound = context.bindService(
                Intent().setComponent(component),
                connection,
                Context.BIND_AUTO_CREATE or Context.BIND_IMPORTANT,
            )
            if (bound) disconnected.await()
        } catch (_: SecurityException) {
            // The companion may have been replaced between verification and binding.
        } finally {
            runCatching { context.unbindService(connection) }
        }
    }

    override suspend fun start(): LocalRuntimeState =
        request(RuntimeProtocol.START).settle(LocalRuntimeState.Starting, START_POLL_MILLIS, START_POLLS, ::status)

    override suspend fun resume(): LocalRuntimeState = request(RuntimeProtocol.RESUME)

    override suspend fun stop(): LocalRuntimeState =
        request(RuntimeProtocol.STOP).settle(LocalRuntimeState.Stopping, STOP_POLL_MILLIS, STOP_POLLS, ::status)

    private suspend fun request(what: Int): LocalRuntimeState {
        val companionUid = trustedUid() ?: return untrustedState()
        return withTimeoutOrNull(REPLY_TIMEOUT_MILLIS) { exchange(what, companionUid) } ?: LocalRuntimeState.NoAnswer
    }

    /** Why the companion cannot be used: not installed, or not the one this app trusts. */
    private fun untrustedState(): LocalRuntimeState = if (installed()) LocalRuntimeState.Unsupported else LocalRuntimeState.Missing

    // The flag-object overloads need API 33; plain flags work on every supported version.
    @Suppress("DEPRECATION")
    private fun installed(): Boolean = try {
        context.packageManager.getApplicationInfo(runtimePackage, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** The companion's uid when it can be trusted with the control channel, else null. */
    @Suppress("DEPRECATION")
    private fun trustedUid(): Int? {
        val packages = context.packageManager
        return try {
            val uid = packages.getApplicationInfo(runtimePackage, 0).uid
            // Same signing key as this app: a different app cannot take the companion's package name.
            if (packages.checkSignatures(context.packageName, runtimePackage) != PackageManager.SIGNATURE_MATCH) return null
            val declared = packages.getPermissionInfo(permission, 0)
            val base = declared.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE
            if (declared.packageName != runtimePackage || base != PermissionInfo.PROTECTION_SIGNATURE) return null
            val service = packages.getServiceInfo(component, 0)
            if (!service.exported || service.permission != permission) return null
            if (context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) return null
            uid
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    /** Binds, sends [what] and waits for its answer; unbinds whatever happens. */
    private suspend fun exchange(what: Int, companionUid: Int): LocalRuntimeState = suspendCancellableCoroutine { continuation ->
        val done = AtomicBoolean(false)
        lateinit var connection: ServiceConnection
        fun finish(state: LocalRuntimeState) {
            if (!done.compareAndSet(false, true)) return
            runCatching { context.unbindService(connection) }
            continuation.resume(state)
        }
        val replies = Handler(Looper.getMainLooper()) { message ->
            // Only the companion holds this Messenger; the uid check keeps it that way.
            if (message.what == what && message.sendingUid == companionUid) {
                val data = message.peekData()
                val port = data?.takeIf { it.containsKey(RuntimeProtocol.KEY_PORT) }?.getInt(RuntimeProtocol.KEY_PORT)
                finish(RuntimeProtocol.parse(data?.getString(RuntimeProtocol.KEY_STATE), port, data?.getString(RuntimeProtocol.KEY_PASSWORD)))
            }
            true
        }
        connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                val message = Message.obtain(null, what).apply { replyTo = Messenger(replies) }
                try {
                    Messenger(binder).send(message)
                } catch (_: RemoteException) {
                    finish(LocalRuntimeState.NoAnswer)
                }
            }

            override fun onServiceDisconnected(name: ComponentName) = finish(LocalRuntimeState.NoAnswer)

            override fun onBindingDied(name: ComponentName) = finish(LocalRuntimeState.NoAnswer)

            override fun onNullBinding(name: ComponentName) = finish(LocalRuntimeState.Unsupported)
        }
        continuation.invokeOnCancellation {
            if (done.compareAndSet(false, true)) main.post { runCatching { context.unbindService(connection) } }
        }
        val intent = Intent().setComponent(component)
        val bound = try {
            context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (_: SecurityException) {
            false
        }
        if (!bound) finish(LocalRuntimeState.Unsupported)
    }

    private companion object {
        /** Binding may start the companion's process first. */
        const val REPLY_TIMEOUT_MILLIS = 10_000L
        const val START_POLL_MILLIS = 1_000L

        /** A server starting on a phone can take a while; after two minutes it is reported as still starting. */
        const val START_POLLS = 120
        const val STOP_POLL_MILLIS = 500L
        const val STOP_POLLS = 30
    }
}
