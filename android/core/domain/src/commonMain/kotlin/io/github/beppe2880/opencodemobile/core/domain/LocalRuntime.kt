package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * What the companion app that runs an OpenCode server on this device reports. Only [Running]
 * carries the server's port and temporary password; they are never saved.
 */
sealed interface LocalRuntimeState {
    /** No companion app is installed. */
    data object Missing : LocalRuntimeState

    /**
     * A companion is installed but is not trusted or not compatible: another signer, no control
     * service, the control permission not granted, or an answer this app does not understand.
     */
    data object Unsupported : LocalRuntimeState

    /** The companion did not answer in time. */
    data object NoAnswer : LocalRuntimeState

    /** The companion cannot run a server on this device. */
    data object Unavailable : LocalRuntimeState

    data object Stopped : LocalRuntimeState
    data object Starting : LocalRuntimeState
    data object Stopping : LocalRuntimeState

    /** The server failed to start or stopped with an error. */
    data object Failed : LocalRuntimeState

    /** The server answers on loopback [port] with Basic auth and [password]. */
    class Running(val port: Int, val password: String) : LocalRuntimeState {
        val baseUrl: String get() = ThisDevice.baseUrl(port)

        override fun equals(other: Any?): Boolean = other is Running && other.port == port && other.password == password
        override fun hashCode(): Int = 31 * port + password.hashCode()

        // Never prints the password, so logging a state cannot leak it.
        override fun toString(): String = "Running(port=$port)"
    }
}

/**
 * The companion app that runs an OpenCode server on this device, controlled only on request:
 * only [resume] starts it without a tap, and never after the user stopped it.
 */
interface LocalRuntime {
    /** Whether this build can control a companion at all (the Android GitHub build). */
    val supported: Boolean

    suspend fun status(): LocalRuntimeState

    /** Asks the companion to start its server and follows it, for a bounded time, while it starts. */
    suspend fun start(): LocalRuntimeState

    /** Asks the companion to start its server again if it was running and the user did not stop it; else like [status]. */
    suspend fun resume(): LocalRuntimeState = status()

    /** Asks the companion to stop its server and follows it, for a bounded time, while it stops. */
    suspend fun stop(): LocalRuntimeState

    /** Builds without a companion: iOS, Google Play, tests. */
    object None : LocalRuntime {
        override val supported: Boolean = false
        override suspend fun status(): LocalRuntimeState = LocalRuntimeState.Missing
        override suspend fun start(): LocalRuntimeState = LocalRuntimeState.Missing
        override suspend fun stop(): LocalRuntimeState = LocalRuntimeState.Missing
    }
}

/** Downloads the companion app and hands it to the system installer; absent where this build cannot. */
interface RuntimeInstaller {
    /** The system lets this app install apps; false until the user allows it in the settings. */
    fun canInstall(): Boolean

    /** Opens the system setting where the user allows this app to install apps. */
    fun openInstallSettings()

    /**
     * Downloads the build for this phone's processor, checked like an update; one already kept is
     * not downloaded again. Throws when there is none, or when the download or its checks fail.
     */
    fun download(): Flow<UpdateDownloadProgress>

    /** Opens the system installer for what [download] kept. */
    fun install()

    /** Deletes what [download] kept, once the companion is installed. */
    fun deleteDownloaded()
}

/** Whether the user closed the notice about This device above the sessions; kept on the device. */
interface ThisDeviceNoticePreferences {
    var dismissed: Boolean
}

/** The saved server the companion runs on this device. */
object ThisDevice {
    /** Where the companion is published, apart from the app's own releases. */
    const val DOWNLOAD_URL = "https://github.com/beppe2880/opencode-mobile/releases/tag/runtime-beta"

    /** Its id stays the same whatever port the server gets, so it is saved only once. */
    const val SERVER_ID = "this-device"

    /** Only loopback: the temporary password never leaves the phone. */
    fun baseUrl(port: Int): String = "http://127.0.0.1:$port"

    fun isValidPort(port: Int): Boolean = port in 1..65_535
}

val ServerProfile.isThisDevice: Boolean get() = id == ThisDevice.SERVER_ID

/**
 * Asks [poll] again every [intervalMillis] while the answer is [transient], at most [attempts]
 * times. A companion still in [transient] after that is reported as such, never as running.
 */
suspend fun LocalRuntimeState.settle(
    transient: LocalRuntimeState,
    intervalMillis: Long,
    attempts: Int,
    poll: suspend () -> LocalRuntimeState,
): LocalRuntimeState {
    var current = this
    repeat(attempts) {
        if (current != transient) return current
        delay(intervalMillis)
        current = poll()
    }
    return current
}

/**
 * Brings the saved server on this device in line with [state], a fresh answer of the companion:
 * the current port and password while it runs. Any other answer, silence included, drops the
 * password, so nothing reaches with an old password whatever listens on that port later; the next
 * answer that it runs brings it back. Never adds the server.
 */
suspend fun ServerRepository.followThisDevice(state: LocalRuntimeState) {
    loaded.first { it }
    val saved = servers.value.firstOrNull { it.isThisDevice } ?: return
    if (state !is LocalRuntimeState.Running) {
        if (saved.secret.isNotEmpty()) forgetThisDevice()
        return
    }
    if (saved.baseUrl == state.baseUrl && saved.secret == state.password) return
    if (connectThisDevice(state.port, state.password, activate = false).isFailure) forgetThisDevice()
}

/** What the companion answered, and the connection made with it when it runs and one was asked. */
class ThisDeviceAnswer(val state: LocalRuntimeState, val connection: Result<ServerProfile>? = null)

/**
 * The only way to the companion: each request and what its answer changes on the saved server run
 * one at a time, so an older answer never overwrites a newer one, nor revives a password dropped
 * meanwhile. The password is used only right after the companion gave it.
 */
class ThisDeviceServer(
    private val runtime: LocalRuntime,
    private val servers: ServerRepository,
    private val settings: SettingsRepository,
    /** Whether this build offers its beta features at all. */
    private val betaAvailable: Boolean,
) {
    private val mutex = Mutex()
    private val _starting = MutableStateFlow(false)

    /** The server on this device is starting without the user asking, see [sync]. */
    val starting: StateFlow<Boolean> = _starting.asStateFlow()

    val supported: Boolean get() = runtime.supported

    /**
     * Whether to offer This device: a beta feature, so only in builds that offer those and with
     * [AppSettings.betaFeatures] on. A server already saved keeps its entry in any case, or it could not be started,
     * stopped or reconnected.
     */
    val shown: Flow<Boolean> = flow {
        if (!runtime.supported) {
            emit(false)
            return@flow
        }
        servers.loaded.first { it }
        emitAll(combine(settings.settings.map { it.betaFeatures }, servers.servers) { beta, saved -> (betaAvailable && beta) || saved.any { it.isThisDevice } })
    }.distinctUntilChanged()

    /** Whether to offer turning on the beta features for This device: this build has it, but does not show it yet. */
    val offered: Flow<Boolean> = shown.map { !it && runtime.supported && betaAvailable }.distinctUntilChanged()

    /** This build can run a server on this phone, and the user has only other servers so far. */
    val unused: Flow<Boolean> = flow {
        if (!runtime.supported || !betaAvailable) {
            emit(false)
            return@flow
        }
        servers.loaded.first { it }
        emitAll(servers.servers.map { saved -> saved.isNotEmpty() && saved.none { it.isThisDevice } })
    }.distinctUntilChanged()

    /** Turns on the beta features, which [shown] follows. */
    suspend fun enableBeta() = settings.update { it.copy(betaFeatures = true) }

    /** Asks the companion now and follows its answer. */
    suspend fun refresh(): LocalRuntimeState = mutex.withLock {
        runtime.status().also { servers.followThisDevice(it) }
    }

    /**
     * Like [refresh], only when the server on this device is saved: nothing to ask otherwise. When it
     * is the active one it also starts again, unless the user stopped it: after a reboot, an update
     * or when Android ended it. Asks again while the companion is starting or does not answer, as
     * when both apps just started.
     */
    suspend fun sync() {
        servers.loaded.first { it }
        var resume = servers.activeServer.value?.isThisDevice == true
        try {
            while (servers.servers.value.any { it.isThisDevice }) {
                val state = if (resume) mutex.withLock { runtime.resume().also { servers.followThisDevice(it) } } else refresh()
                if (state != LocalRuntimeState.NoAnswer) resume = false
                if (state != LocalRuntimeState.NoAnswer && state != LocalRuntimeState.Starting) return
                _starting.value = state == LocalRuntimeState.Starting
                delay(SYNC_RETRY_MILLIS)
            }
        } finally {
            _starting.value = false
        }
    }

    /** Drops the password without asking the companion, when it can no longer be trusted to be current. */
    suspend fun release() {
        mutex.withLock {
            servers.loaded.first { it }
            if (servers.servers.value.any { it.isThisDevice && it.secret.isNotEmpty() }) servers.forgetThisDevice()
        }
    }

    /** Starts the server, then connects to it and activates it; [name] names it when first saved. */
    suspend fun start(name: String?): ThisDeviceAnswer = mutex.withLock { use(runtime.start(), name) }

    /** Connects to the server already running and activates it, with the password it has now. */
    suspend fun connect(name: String?): ThisDeviceAnswer = mutex.withLock { use(runtime.status(), name) }

    suspend fun stop(): LocalRuntimeState = mutex.withLock {
        val state = runtime.stop()
        // Even while it is still stopping, its password must not be used again.
        if (state is LocalRuntimeState.Running) servers.followThisDevice(state) else servers.forgetThisDevice()
        state
    }

    private suspend fun use(state: LocalRuntimeState, name: String?): ThisDeviceAnswer {
        if (state !is LocalRuntimeState.Running) {
            servers.followThisDevice(state)
            return ThisDeviceAnswer(state)
        }
        val connection = servers.connectThisDevice(state.port, state.password, name, activate = true)
        if (connection.isFailure) servers.forgetThisDevice()
        return ThisDeviceAnswer(state, connection)
    }

    private companion object {
        const val SYNC_RETRY_MILLIS = 1_000L
    }
}
