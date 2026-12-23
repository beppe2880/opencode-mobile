package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** A pseudo-terminal running on the server in a project folder. */
data class TerminalInfo(
    val id: String,
    val title: String,
    val running: Boolean,
    /** Started by this request, so the shell's first output is drawn at the server's initial size. */
    val created: Boolean = false,
)

/** A command run in a terminal of its own instead of a shell. */
data class TerminalProgram(val command: String, val args: List<String>, val title: String)

/**
 * Signing in to Claude Code, which the Claude Agent provider of the server runs. Only Claude Code's
 * own command does it, unmodified, in a terminal: Anthropic does not let other apps offer a Claude
 * login, so this app never asks for, reads or keeps the code or the token.
 */
object ClaudeCodeLogin {
    const val INTEGRATION_ID = "claude-agent"
    const val METHOD_ID = "claude-login"
    val program = TerminalProgram("claude", listOf("auth", "login"), "Claude Code")
}

enum class TerminalLink { Connecting, Connected, Reconnecting, Exited }

/** What an attached terminal reports: its output, and how the connection is doing. */
sealed interface TerminalUpdate {
    /** Terminal output, escape sequences included. */
    class Output(val text: String) : TerminalUpdate

    data class Link(val state: TerminalLink) : TerminalUpdate
}

interface TerminalRepository {
    /** The running terminal of [directory], or a new one when there is none. */
    suspend fun open(directory: String): Result<TerminalInfo>

    /** A new terminal of [directory] running [program]; one left from an earlier run ends. [open] never returns it. */
    suspend fun run(directory: String, program: TerminalProgram): Result<TerminalInfo> =
        Result.failure(OpenCodeError.NotFound("Programs cannot run here"))

    suspend fun resize(directory: String, terminalId: String, columns: Int, rows: Int): Result<Unit>

    /** Ends the shell and removes the terminal from the server. */
    suspend fun close(directory: String, terminalId: String): Result<Unit>

    /**
     * Streams the terminal while collected, sending each [input] chunk as typed. Starts with the
     * output the server kept, reconnects after drops without replaying it again, and ends after
     * [TerminalLink.Exited] once the shell is gone. Fails with [OpenCodeError.Unauthorized].
     * While [visible] is false the connection is closed instead of kept alive; collecting again
     * resumes from the last cursor.
     */
    fun attach(
        directory: String,
        terminalId: String,
        input: Flow<ByteArray>,
        visible: Flow<Boolean> = flowOf(true),
    ): Flow<TerminalUpdate>
}
