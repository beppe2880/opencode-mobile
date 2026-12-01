package io.github.beppe2880.opencodemobile.core.data.mcp

import io.github.beppe2880.opencodemobile.api.models.ExperimentalMcpAddRequest
import io.github.beppe2880.opencodemobile.api.models.ExperimentalMcpAddRequestConfig
import io.github.beppe2880.opencodemobile.api.models.McpLocalConfigEncoded
import io.github.beppe2880.opencodemobile.api.models.McpRemoteConfigEncoded
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.McpRepository
import io.github.beppe2880.opencodemobile.core.domain.McpResource
import io.github.beppe2880.opencodemobile.core.domain.McpServer
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain

internal class RemoteMcpRepository(private val clients: OpenCodeClients) : McpRepository {
    override suspend fun list(directory: String): Result<List<McpServer>> = resultOf {
        awaitBody { clients.active().mcps.mcpList(locationDirectory = directory) }.data
            .map { it.toDomain() }.sortedBy { it.name }
    }

    override suspend fun setConnected(directory: String, name: String, connected: Boolean): Result<Unit> = resultOf {
        val api = clients.active().mcps
        awaitSuccess {
            if (connected) api.experimentalMcpConnect(name, locationDirectory = directory)
            else api.experimentalMcpDisconnect(name, locationDirectory = directory)
        }
    }

    override suspend fun addLocal(directory: String, name: String, command: List<String>): Result<Unit> = resultOf {
        val config = ExperimentalMcpAddRequestConfig.LocalWrapper(
            McpLocalConfigEncoded(type = McpLocalConfigEncoded.Type.LOCAL, command = command),
        )
        awaitSuccess {
            clients.active().mcps.experimentalMcpAdd(
                server = name,
                experimentalMcpAddRequest = ExperimentalMcpAddRequest(config),
                locationDirectory = directory,
            )
        }
    }

    override suspend fun addRemote(
        directory: String,
        name: String,
        url: String,
        headers: Map<String, String>,
    ): Result<Unit> = resultOf {
        val config = ExperimentalMcpAddRequestConfig.RemoteWrapper(
            McpRemoteConfigEncoded(
                type = McpRemoteConfigEncoded.Type.REMOTE,
                url = url,
                headers = headers.ifEmpty { null },
            ),
        )
        awaitSuccess {
            clients.active().mcps.experimentalMcpAdd(
                server = name,
                experimentalMcpAddRequest = ExperimentalMcpAddRequest(config),
                locationDirectory = directory,
            )
        }
    }

    override suspend fun remove(directory: String, name: String): Result<Unit> = resultOf {
        awaitSuccess { clients.active().mcps.experimentalMcpRemove(name, locationDirectory = directory) }
    }

    override suspend fun resources(directory: String): Result<List<McpResource>> = resultOf {
        awaitBody { clients.active().mcps.mcpResourceCatalog(locationDirectory = directory) }.data.resources.map {
            McpResource(
                server = it.server,
                name = it.name,
                uri = it.uri,
                description = it.description,
                mimeType = it.mimeType,
            )
        }
    }
}
