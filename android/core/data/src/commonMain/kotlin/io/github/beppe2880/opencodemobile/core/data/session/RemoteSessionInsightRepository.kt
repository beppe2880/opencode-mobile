package io.github.beppe2880.opencodemobile.core.data.session

import io.github.beppe2880.opencodemobile.api.models.ExperimentalSessionImportRequest
import io.github.beppe2880.opencodemobile.api.models.ExperimentalSessionInstructionsEntryPutRequest
import io.github.beppe2880.opencodemobile.api.models.SessionEnvironmentRequest
import io.github.beppe2880.opencodemobile.api.models.SessionMessageInfo
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.SessionInsightRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionInstruction
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

internal class RemoteSessionInsightRepository(
    private val clients: OpenCodeClients,
) : SessionInsightRepository {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private val wireJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    override suspend fun context(sessionId: String): Result<String> = resultOf {
        val messages = awaitBody { clients.active().sessions.sessionContext(sessionId) }.data
        json.encodeToString(ListSerializer(SessionMessageInfo.serializer()), messages)
    }

    override suspend fun log(sessionId: String): Result<String> = resultOf {
        awaitBody { clients.active().sessions.experimentalSessionLog(sessionId) }.data
    }

    override suspend fun instructions(sessionId: String): Result<List<SessionInstruction>> = resultOf {
        awaitBody { clients.active().sessions.experimentalSessionInstructionsEntryList(sessionId) }
            .data.map { SessionInstruction(it.key, it.value?.toString().orEmpty()) }
    }

    override suspend fun putInstruction(sessionId: String, key: String, value: String): Result<Unit> = resultOf {
        val parsed = runCatching { json.parseToJsonElement(value) }.getOrNull()
            ?: JsonPrimitive(value)
        awaitSuccess {
            clients.active().sessions.experimentalSessionInstructionsEntryPut(
                sessionId,
                key,
                ExperimentalSessionInstructionsEntryPutRequest(parsed),
            )
        }
    }

    override suspend fun removeInstruction(sessionId: String, key: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().sessions.experimentalSessionInstructionsEntryRemove(sessionId, key) }
    }

    override suspend fun setEnvironment(sessionId: String, variables: Map<String, String>): Result<Unit> = resultOf {
        awaitSuccess {
            clients.active().sessions.sessionEnvironment(sessionId, SessionEnvironmentRequest(variables))
        }
    }

    override suspend fun importSession(json: String): Result<String> = resultOf {
        val request = wireJson.decodeFromString(ExperimentalSessionImportRequest.serializer(), json)
        awaitBody { clients.active().sessions.experimentalSessionImport(request) }.data.id.orEmpty()
    }
}
