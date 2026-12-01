package io.github.beppe2880.opencodemobile.core.data.services

import io.github.beppe2880.opencodemobile.api.models.ConfigModelEntry
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.DiagnosticsRepository
import io.github.beppe2880.opencodemobile.core.domain.HeapDump
import io.github.beppe2880.opencodemobile.core.domain.ServerConfigRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerLocation
import io.github.beppe2880.opencodemobile.core.domain.SkillRepository
import io.github.beppe2880.opencodemobile.core.domain.SkillSummary
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.awaitSuccess
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive

internal class RemoteServerConfigRepository(
    private val clients: OpenCodeClients,
) : ServerConfigRepository {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        explicitNulls = false
    }

    override suspend fun modelConfig(directory: String?): Result<String> = resultOf {
        json.encodeToString(
            ListSerializer(ConfigModelEntry.serializer()),
            awaitBody { clients.active().config.configGet(locationDirectory = directory) },
        )
    }
}

internal class RemoteSkillRepository(
    private val clients: OpenCodeClients,
) : SkillRepository {

    override suspend fun list(directory: String?): Result<List<SkillSummary>> = resultOf {
        awaitBody { clients.active().skills.skillList(locationDirectory = directory) }.data.map { skill ->
            SkillSummary(
                id = skill.id.orEmpty(),
                name = skill.name.orEmpty(),
                path = skill.path,
                description = skill.description,
                autoinvoke = skill.autoinvoke ?: false,
                content = skill.content,
            )
        }
    }
}

internal class RemoteDiagnosticsRepository(
    private val clients: OpenCodeClients,
) : DiagnosticsRepository {

    override suspend fun heapDump(directory: String?): Result<HeapDump> = resultOf {
        val dump = awaitBody { clients.active().debug.debugHeapDump(directory = directory) }
        HeapDump(
            path = dump.path,
            pid = dump.pid,
            usedBytes = dump.memory.heapUsed?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
            totalBytes = dump.memory.heapTotal?.jsonPrimitive?.content?.toLongOrNull() ?: 0L,
        )
    }

    override suspend fun locations(): Result<List<ServerLocation>> = resultOf {
        awaitBody { clients.active().debug.debugLocationList() }.map { ServerLocation(it?.directory, sessions = null) }
    }

    override suspend fun evictLocation(directory: String?): Result<Unit> = resultOf {
        awaitSuccess { clients.active().debug.debugLocationEvict(locationDirectory = directory) }
    }
}
