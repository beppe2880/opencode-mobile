package io.github.beppe2880.opencodemobile.core.domain

/** One per-session instruction override, stored as raw JSON like the server does. */
data class SessionInstruction(val key: String, val value: String)

/**
 * Server-side session introspection the normal transcript does not show: context messages,
 * the session log, instruction entries and the execution environment.
 */
interface SessionInsightRepository {
    /** Complete context the model receives, pretty-printed JSON. */
    suspend fun context(sessionId: String): Result<String>

    /** The session log, as rendered by `GET /experimental/session/{id}/log`. */
    suspend fun log(sessionId: String): Result<String>

    suspend fun instructions(sessionId: String): Result<List<SessionInstruction>>

    /** [value] is a JSON document (for example `"high"` or `{"mode":"fast"}`). */
    suspend fun putInstruction(sessionId: String, key: String, value: String): Result<Unit>

    suspend fun removeInstruction(sessionId: String, key: String): Result<Unit>

    suspend fun setEnvironment(sessionId: String, variables: Map<String, String>): Result<Unit>

    /** Imports a native OpenCode session export document; returns the new session id. */
    suspend fun importSession(json: String): Result<String>
}
