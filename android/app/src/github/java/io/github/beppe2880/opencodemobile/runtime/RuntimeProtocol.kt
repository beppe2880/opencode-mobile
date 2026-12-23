package io.github.beppe2880.opencodemobile.runtime

import io.github.beppe2880.opencodemobile.core.domain.LocalRuntimeState
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice

/**
 * The control protocol of OpenCode Runtime (`RuntimeService`; its side is `RuntimeContract` in the
 * `:runtime` module, keep both equal), over an Android Messenger: a
 * request's `what` is the command and `replyTo` receives one answer with the same `what`, whose
 * data holds [KEY_STATE] and, only while running, [KEY_PORT] and [KEY_PASSWORD].
 */
internal object RuntimeProtocol {
    const val STATUS = 1
    const val START = 2
    const val STOP = 3

    /** Starts the server only if it was running and the user did not stop it. */
    const val RESUME = 4

    const val KEY_STATE = "state"
    const val KEY_PORT = "port"
    const val KEY_PASSWORD = "password"

    const val SERVICE_CLASS = "io.github.beppe2880.opencodemobile.runtime.RuntimeService"

    /** The permission the companion declares, at signature level, to guard its service. */
    fun controlPermission(runtimePackage: String): String = "$runtimePackage.permission.CONTROL"

    /**
     * Reads an answer. A running server without a usable port or password, or a state this app
     * does not know, is an incompatible companion: it is never taken for a running server.
     */
    fun parse(state: String?, port: Int?, password: String?): LocalRuntimeState = when (state) {
        "unavailable" -> LocalRuntimeState.Unavailable
        "stopped" -> LocalRuntimeState.Stopped
        "starting" -> LocalRuntimeState.Starting
        "stopping" -> LocalRuntimeState.Stopping
        "error" -> LocalRuntimeState.Failed
        "running" -> if (port != null && ThisDevice.isValidPort(port) && !password.isNullOrEmpty()) {
            LocalRuntimeState.Running(port, password)
        } else {
            LocalRuntimeState.Unsupported
        }
        else -> LocalRuntimeState.Unsupported
    }
}
