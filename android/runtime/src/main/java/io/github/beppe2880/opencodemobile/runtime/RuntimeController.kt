package io.github.beppe2880.opencodemobile.runtime

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Supervises one service process: launches it with a fresh password, keeps its stdin open (the
 * service exits when it closes), drains its output without keeping or logging it, waits for the
 * listening line and authenticated readiness, and stops it cleanly. [scope] must use a dispatcher
 * that allows blocking I/O.
 */
class RuntimeController(
    private val scope: CoroutineScope,
    isBundled: () -> Boolean,
    private val prepare: (password: String) -> LaunchSpec,
    private val probe: ReadinessProbe = HttpReadinessProbe(),
    private val newPassword: () -> String = { newRuntimePassword() },
    private val listenTimeout: Duration = 90.seconds,
    private val readyTimeout: Duration = 60.seconds,
    private val stopTimeout: Duration = 5.seconds,
    /** Told whether the user wants the service running: true on every start, false on every stop. */
    private val onWanted: (Boolean) -> Unit = {},
) {
    private val lock = Any()
    private val _status = MutableStateFlow(if (isBundled()) RuntimeStatus.Stopped else RuntimeStatus.Unavailable)
    val status: StateFlow<RuntimeStatus> = _status.asStateFlow()

    /** Incremented by every start and stop: a launch only changes the state while it is current. */
    private var generation = 0L
    private var job: Job? = null
    private var process: Process? = null

    /** Starts the service unless it is unavailable, already starting or running, or stopping. */
    fun start(): Boolean = synchronized(lock) {
        when (_status.value) {
            RuntimeStatus.Unavailable, RuntimeStatus.Stopping -> return false
            RuntimeStatus.Starting, is RuntimeStatus.Running -> return true
            RuntimeStatus.Stopped, RuntimeStatus.Error -> Unit
        }
        onWanted(true)
        _status.value = RuntimeStatus.Starting
        val launch = ++generation
        // A stopped launch may still be preparing or ending its process: wait for it first.
        val previous = job
        job = scope.launch {
            previous?.join()
            launch(launch)
        }
        true
    }

    /**
     * Replaces a starting or running service with a new launch (for another engine), without
     * passing through stopped: the foreground service stays up. Otherwise false, nothing changes.
     */
    fun restart(): Boolean = synchronized(lock) {
        if (_status.value != RuntimeStatus.Starting && _status.value !is RuntimeStatus.Running) return false
        _status.value = RuntimeStatus.Starting
        val launch = ++generation
        val previous = job
        val running = process
        process = null
        previous?.cancel()
        job = scope.launch {
            running?.let(::terminate)
            previous?.join()
            launch(launch)
        }
        true
    }

    fun stop() {
        val running = synchronized(lock) {
            if (_status.value != RuntimeStatus.Starting && _status.value !is RuntimeStatus.Running) return
            onWanted(false)
            _status.value = RuntimeStatus.Stopping
            generation++
            job?.cancel()
            process.also { process = null }
        }
        scope.launch {
            running?.let(::terminate)
            synchronized(lock) { if (_status.value == RuntimeStatus.Stopping) _status.value = RuntimeStatus.Stopped }
        }
    }

    private suspend fun launch(launch: Long) {
        val password = newPassword()
        var timeout = listenTimeout
        val started = runCatching {
            val spec = prepare(password)
            spec.listenTimeout?.let { timeout = it }
            ProcessBuilder(spec.command).directory(spec.workingDirectory).apply { environment().putAll(spec.environment) }.start()
        }.getOrElse {
            synchronized(lock) { if (generation == launch) _status.value = RuntimeStatus.Error }
            return
        }
        val owned = synchronized(lock) {
            (generation == launch).also { if (it) process = started }
        }
        if (!owned) {
            terminate(started)
            return
        }

        val port = CompletableDeferred<Int?>()
        scope.launch { drain(started.errorStream) }
        scope.launch {
            started.inputStream.buffered().use { stream ->
                port.complete(runCatching { readListeningPort(stream) }.getOrNull())
                drain(stream)
            }
        }
        scope.launch {
            runCatching { started.waitFor() }
            fail(started)
        }

        val listening = withTimeoutOrNull(timeout) { port.await() } ?: return fail(started)
        val readiness = withTimeoutOrNull(readyTimeout) {
            var result = probe.check(listening, password)
            while (result == Readiness.NotYet) {
                delay(PROBE_INTERVAL)
                result = probe.check(listening, password)
            }
            result
        }
        if (readiness != Readiness.Ready) return fail(started)
        synchronized(lock) {
            if (generation == launch && process === started) _status.value = RuntimeStatus.Running(listening, password)
        }
    }

    /** The service exited or failed while this controller still owned it. */
    private fun fail(failed: Process) {
        val owned = synchronized(lock) {
            (process === failed).also {
                if (it) {
                    process = null
                    generation++
                    _status.value = RuntimeStatus.Error
                }
            }
        }
        if (owned) scope.launch { terminate(failed) }
    }

    /** Closing stdin asks the service to exit; then SIGTERM, then SIGKILL, [stopTimeout] apart. */
    private fun terminate(target: Process) {
        runCatching { target.outputStream.close() }
        if (target.waitFor(stopTimeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)) return
        target.destroy()
        if (target.waitFor(stopTimeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)) return
        target.destroyForcibly()
        target.waitFor(stopTimeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)
    }

    /** Reads and discards the rest of [stream]; it fails when the process goes away. */
    private fun drain(stream: InputStream) {
        val buffer = ByteArray(8 * 1024)
        try {
            stream.use { while (it.read(buffer) >= 0) continue }
        } catch (_: IOException) {
            // The process ended or was stopped.
        }
    }

    private companion object {
        val PROBE_INTERVAL = 250.milliseconds
    }
}
