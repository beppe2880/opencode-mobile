package io.github.beppe2880.opencodemobile.core.data.services

import io.github.beppe2880.opencodemobile.api.models.ExperimentalVoiceSessionRequest
import io.github.beppe2880.opencodemobile.api.models.VoiceTransportInput
import io.github.beppe2880.opencodemobile.api.models.VoiceWebSocketTransportInput
import io.github.beppe2880.opencodemobile.api.models.WebsearchQueryRequest
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.ServerVoiceEngine
import io.github.beppe2880.opencodemobile.core.domain.ServerVoiceSession
import io.github.beppe2880.opencodemobile.core.domain.VoiceServiceRepository
import io.github.beppe2880.opencodemobile.core.domain.WebSearchHit
import io.github.beppe2880.opencodemobile.core.domain.WebSearchProviderOption
import io.github.beppe2880.opencodemobile.core.domain.WebSearchResults
import io.github.beppe2880.opencodemobile.core.domain.WebsearchRepository
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import kotlinx.serialization.json.Json

internal class RemoteWebsearchRepository(
    private val clients: OpenCodeClients,
) : WebsearchRepository {

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    override suspend fun providers(directory: String?): Result<List<WebSearchProviderOption>> = resultOf {
        awaitBody { clients.active().websearch.websearchProviders(locationDirectory = directory) }
            .data.map { WebSearchProviderOption(id = it.id.orEmpty(), name = it.name) }
    }

    override suspend fun query(query: String, providerId: String?, directory: String?): Result<WebSearchResults> = resultOf {
        val data = awaitBody {
            clients.active().websearch.websearchQuery(
                WebsearchQueryRequest(query = query, providerID = providerId),
                locationDirectory = directory,
            )
        }.data
        WebSearchResults(
            providerId = data.providerID,
            hits = data.results.map { WebSearchHit(title = it.title, url = it.url, snippet = it.content) },
        )
    }
}

internal class RemoteVoiceServiceRepository(
    private val clients: OpenCodeClients,
) : VoiceServiceRepository {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    override suspend fun models(): Result<List<ServerVoiceEngine>> = resultOf {
        awaitBody { clients.active().voice.experimentalVoiceModels() }.data.models.map { model ->
            ServerVoiceEngine(
                model = model.model,
                name = model.name,
                engine = model.engine,
                provider = model.provider,
                transports = model.transports.map { it.value },
                available = model.available,
            )
        }
    }

    override suspend fun session(model: String?, transport: String): Result<ServerVoiceSession> = resultOf {
        val descriptor = json.decodeFromString(VoiceTransportInput.serializer(), transport)
        val response = awaitBody {
            clients.active().voice.experimentalVoiceSession(
                ExperimentalVoiceSessionRequest(model = model, transport = descriptor),
            )
        }
        ServerVoiceSession(json.encodeToString(io.github.beppe2880.opencodemobile.api.models.VoiceTransport.serializer(), response.data.transport))
    }

    /** A websocket transport descriptor, the default the mobile client can carry. */
    fun websocketTransport(): String = json.encodeToString(
        VoiceTransportInput.serializer(),
        VoiceTransportInput.WebsocketWrapper(VoiceWebSocketTransportInput(type = VoiceWebSocketTransportInput.Type.WEBSOCKET)),
    )
}
