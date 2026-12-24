package io.github.beppe2880.opencodemobile.core.data.shell

import io.github.beppe2880.opencodemobile.api.models.ShellCreateRequest
import io.github.beppe2880.opencodemobile.api.models.ShellInfo1
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import io.github.beppe2880.opencodemobile.core.network.toOpenCodeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How a command ended; [exit] is null when the server stopped it. */
internal class FinishedCommand(val exit: Int?, val output: String)

/**
 * Runs commands with the server's shell API, for what it has no endpoint for. Commands must hold no
 * shell syntax beyond double quotes, so they work in any shell. The first look at a command comes
 * after [pollMillis], the next ones further and further apart.
 */
internal class ShellCommands(private val clients: OpenCodeClients, private val pollMillis: Long) {

    /**
     * Runs [command] to its end, telling [onOutput] what it wrote so far. The app may be hidden
     * meanwhile, in the browser for one: what fails while waiting is asked again until the time is over.
     */
    suspend fun run(command: String, timeoutMillis: Long, directory: String? = null, onOutput: suspend (String) -> Unit = {}): FinishedCommand {
        val request = ShellCreateRequest(command = command, cwd = directory, timeout = timeoutMillis)
        val id = awaitBody { clients.active().shells.shellCreate(request) }.data.id
        try {
            var pause = pollMillis
            return withTimeoutOrNull(timeoutMillis) {
                while (true) {
                    val shell = patiently { awaitBody { clients.active().shells.shellGet(id) }.data }
                    if (shell != null) {
                        val output = patiently { output(id) }
                        if (output != null) {
                            onOutput(output)
                            if (shell.status != ShellInfo1.Status.RUNNING) return@withTimeoutOrNull FinishedCommand(shell.exit?.toInt(), output)
                        }
                    }
                    delay(pause)
                    pause = (pause * 2).coerceAtMost(maxOf(pollMillis, MAX_POLL_MILLIS))
                }
                @Suppress("UNREACHABLE_CODE")
                null
            } ?: throw OpenCodeError.Unreachable("Timed out")
        } finally {
            withContext(NonCancellable) {
                withTimeoutOrNull(REMOVE_MILLIS) { runCatching { awaitSuccess { clients.active().shells.shellRemove(id) } } }
            }
        }
    }

    private suspend fun <T : Any> patiently(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        when (val error = e.toOpenCodeError()) {
            is OpenCodeError.Unreachable, is OpenCodeError.Unauthorized -> null
            else -> throw error
        }
    }

    private suspend fun output(id: String): String {
        val text = StringBuilder()
        var cursor = 0L
        while (true) {
            val page = awaitBody { clients.active().shells.shellOutput(id, cursor = cursor.toString()) }.data
            text.append(page.output.orEmpty())
            if (page.cursor <= cursor || page.cursor >= page.propertySize) return text.toString()
            cursor = page.cursor
        }
    }

    private companion object {
        const val MAX_POLL_MILLIS = 700L
        const val REMOVE_MILLIS = 5_000L
    }
}
