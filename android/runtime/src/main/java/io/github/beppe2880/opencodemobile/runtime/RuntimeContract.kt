package io.github.beppe2880.opencodemobile.runtime

/**
 * Messenger protocol of [RuntimeService], shared with the OpenCode Mobile client.
 *
 * The client binds explicitly to `<runtime package>/io.github.beppe2880.opencodemobile.runtime.RuntimeService`
 * holding `<runtime package>.permission.CONTROL`, sends a [android.os.Message] with `what` set to
 * [MSG_STATUS], [MSG_START], [MSG_STOP] or [MSG_RESUME] and `replyTo` set, and receives one reply with the same
 * `what` whose data holds [KEY_STATE] and, only while [STATE_RUNNING], [KEY_PORT] and [KEY_PASSWORD]
 * (HTTP Basic auth, username `opencode`, at `http://127.0.0.1:<port>`). Requests carry no
 * arguments. While starting the client polls [MSG_STATUS].
 */
object RuntimeContract {
    const val MSG_STATUS = 1
    const val MSG_START = 2
    const val MSG_STOP = 3

    /** Starts the service only if it was running and nobody stopped it: after a reboot, an update or a crash. */
    const val MSG_RESUME = 4

    const val KEY_STATE = "state"
    const val KEY_PORT = "port"
    const val KEY_PASSWORD = "password"

    const val STATE_UNAVAILABLE = "unavailable"
    const val STATE_STOPPED = "stopped"
    const val STATE_STARTING = "starting"
    const val STATE_RUNNING = "running"
    const val STATE_STOPPING = "stopping"
    const val STATE_ERROR = "error"

    /** The values of a reply; the connection details appear only while running. */
    fun reply(status: RuntimeStatus): Map<String, Any> = when (status) {
        is RuntimeStatus.Running -> mapOf(KEY_STATE to STATE_RUNNING, KEY_PORT to status.port, KEY_PASSWORD to status.password)
        RuntimeStatus.Unavailable -> mapOf(KEY_STATE to STATE_UNAVAILABLE)
        RuntimeStatus.Stopped -> mapOf(KEY_STATE to STATE_STOPPED)
        RuntimeStatus.Starting -> mapOf(KEY_STATE to STATE_STARTING)
        RuntimeStatus.Stopping -> mapOf(KEY_STATE to STATE_STOPPING)
        RuntimeStatus.Error -> mapOf(KEY_STATE to STATE_ERROR)
    }
}

sealed interface RuntimeStatus {
    /** This build bundles no service (or none for this device's ABI). */
    data object Unavailable : RuntimeStatus
    data object Stopped : RuntimeStatus
    data object Starting : RuntimeStatus

    /** Ready: `/api/info` answered with these credentials and refused requests without them. */
    class Running(val port: Int, val password: String) : RuntimeStatus {
        override fun equals(other: Any?) = other is Running && other.port == port && other.password == password
        override fun hashCode() = 31 * port + password.hashCode()
        override fun toString() = "Running(port=$port)"
    }

    data object Stopping : RuntimeStatus

    /** The service failed to start or exited on its own. */
    data object Error : RuntimeStatus
}
