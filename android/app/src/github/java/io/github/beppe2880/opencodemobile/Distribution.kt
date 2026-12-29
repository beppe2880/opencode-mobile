package io.github.beppe2880.opencodemobile

import android.content.Context
import android.os.Build
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import io.github.beppe2880.opencodemobile.core.domain.ConnectionState
import io.github.beppe2880.opencodemobile.core.domain.EventRepository
import io.github.beppe2880.opencodemobile.core.domain.LocalRuntime
import io.github.beppe2880.opencodemobile.core.domain.RuntimeInstaller
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer
import io.github.beppe2880.opencodemobile.core.domain.UpdateInstaller
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.network.GitHubReleases
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import io.github.beppe2880.opencodemobile.runtime.AndroidLocalRuntime
import io.github.beppe2880.opencodemobile.runtime.AndroidRuntimeInstaller
import io.github.beppe2880.opencodemobile.update.AndroidUpdateInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.koin.androidContext
import org.koin.core.Koin
import org.koin.dsl.module

/**
 * The `github` build, the APK attached to GitHub releases: the update notice downloads the
 * release's APK and hands it to the system installer, and This device controls the companion app
 * running an OpenCode server on the phone.
 */
internal val distributionUpdateTarget: UpdateTarget = UpdateTarget.Android

/**
 * False in the nightly build: the runtime companion accepts only the stable app. The companion needs
 * Android 10: older versions kill or refuse system calls the server makes.
 */
internal val DISTRIBUTION_HAS_THIS_DEVICE: Boolean
    get() = BuildConfig.HAS_THIS_DEVICE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

internal val distributionModule = module {
    single<UpdateInstaller> { AndroidUpdateInstaller(androidContext()) }
    // Without it This device is hidden (LocalRuntime.None).
    if (DISTRIBUTION_HAS_THIS_DEVICE) {
        single { AndroidLocalRuntime(androidContext(), BuildConfig.RUNTIME_APPLICATION_ID) }
        single<LocalRuntime> { get<AndroidLocalRuntime>() }
        // Debug builds pair with a debug companion, which is not published.
        if (!BuildConfig.DEBUG) single<RuntimeInstaller> { AndroidRuntimeInstaller(androidContext(), GitHubReleases()) }
    }
}

/** How long the server on this device may be unreachable before the companion is asked about it. */
private const val LOST_SERVER_MILLIS = 3_000L

/**
 * The password of the server on this device is used only right after the companion gave it. It is
 * dropped whenever the app leaves the screen, since the companion may stop or restart meanwhile and
 * another program take its port. Back on screen, and when that server becomes active without one,
 * the companion is asked again (only while that server is saved). It is also asked when the active
 * server stops answering while on screen. The companion then starts it again, unless the user stopped it.
 */
@Suppress("UnusedReceiverParameter")
internal fun Context.startDistribution(koin: Koin, scope: CoroutineScope) {
    if (!DISTRIBUTION_HAS_THIS_DEVICE) return
    val servers = koin.get<ServerRepository>()
    val thisDevice = koin.get<ThisDeviceServer>()
    val visible = ProcessLifecycleOwner.get().lifecycle.currentStateFlow.map { it.isAtLeast(Lifecycle.State.STARTED) }
    val waiting = servers.activeServer.map { it != null && it.isThisDevice && it.secret.isEmpty() }
    val runtime = koin.get<AndroidLocalRuntime>()
    scope.launch {
        combine(visible, servers.activeServer) { shown, server ->
            shown && server != null && server.isThisDevice && server.secret.isNotEmpty()
        }.distinctUntilChanged().collectLatest { usingLocalServer ->
            if (usingLocalServer) runtime.holdWhileVisible()
        }
    }
    scope.launch {
        combine(visible, waiting, ::Pair).distinctUntilChanged().collectLatest { (shown, needsPassword) ->
            // Back on screen the companion is asked again, whatever is known; leaving always drops it.
            if (shown) thisDevice.sync() else withContext(NonCancellable) { thisDevice.release() }
        }
    }
    val events = koin.get<EventRepository>()
    scope.launch {
        combine(visible, servers.activeServer, events.connection) { shown, server, connection ->
            shown && server != null && server.isThisDevice && server.secret.isNotEmpty() &&
                (connection == ConnectionState.Reconnecting || connection == ConnectionState.Disconnected)
        }.distinctUntilChanged().collectLatest { lost ->
            if (lost) {
                delay(LOST_SERVER_MILLIS)
                thisDevice.sync()
            }
        }
    }
}
