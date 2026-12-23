package io.github.beppe2880.opencodemobile.core.data.catalog

import io.github.beppe2880.opencodemobile.api.apis.FilesystemApi
import io.github.beppe2880.opencodemobile.api.models.FileSystemEntry
import io.github.beppe2880.opencodemobile.core.data.ConcurrentMap
import io.github.beppe2880.opencodemobile.core.data.OpenCodeClients
import io.github.beppe2880.opencodemobile.core.data.files.sameWorkspaceDirectory
import io.github.beppe2880.opencodemobile.core.data.files.workspacePath
import io.github.beppe2880.opencodemobile.core.data.nowMillis
import io.github.beppe2880.opencodemobile.core.data.resultOf
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.FileMatches
import io.github.beppe2880.opencodemobile.core.domain.FolderListing
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerPaths
import io.github.beppe2880.opencodemobile.core.domain.Skill
import io.github.beppe2880.opencodemobile.core.network.awaitBody
import io.github.beppe2880.opencodemobile.core.network.mapping.configuredModel
import io.github.beppe2880.opencodemobile.core.network.mapping.toDomain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal class RemoteCatalogRepository(
    private val clients: OpenCodeClients,
    private val clock: () -> Long = ::nowMillis,
) : CatalogRepository {

    /**
     * Agents, models and commands rarely change and every chat needs them: they are kept per
     * server, folder and kind for [CATALOG_TTL_MS], so switching chats does not reload them.
     */
    private data class MemoKey(val serverId: String?, val kind: String, val directory: String?, val revision: Any?)
    private val memo = ConcurrentMap<MemoKey, Pair<Long, Any>>()
    private val modelRevisions = ConcurrentMap<String, Any>()

    override fun invalidateModels(serverId: String) {
        // A model read started before invalidation must not repopulate the current cache.
        modelRevisions[serverId] = Any()
        memo.removeMatching { it.serverId == serverId && it.kind == "models" }
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Any> remembered(kind: String, directory: String?, load: suspend () -> T): Result<T> {
        val serverId = clients.activeIdOrNull()
        val key = MemoKey(serverId, kind, directory, if (kind == "models" && serverId != null) modelRevisions[serverId] else null)
        memo[key]?.let { (at, value) -> if (clock() - at < CATALOG_TTL_MS) return Result.success(value as T) }
        // A server that just started answers without models until it has loaded its providers.
        return resultOf { load() }.onSuccess { if (kind != "models" || (it as? List<*>)?.isEmpty() != true) memo[key] = clock() to it }
    }

    override suspend fun agents(directory: String?): Result<List<Agent>> = remembered("agents", directory) {
        val api = clients.active().agents
        awaitBody { api.agentList(locationDirectory = directory) }.data.map { it.toDomain() }
    }

    override suspend fun models(directory: String?): Result<List<ModelInfo>> = remembered("models", directory) {
        coroutineScope {
            val client = clients.active()
            val names = async { providerNames(directory) }
            val models = awaitBody { client.models.modelList(locationDirectory = directory) }.data
            val providers = names.await()
            models
                .map { it.toDomain(providers) }
                .filter { it.enabled }
                .sortedByDescending { it.releasedAt }
        }
    }

    override suspend fun configuredModel(directory: String?): Result<ModelRef?> = remembered("config-model", directory) {
        val api = clients.active().config
        listOf(awaitBody { api.configGet(locationDirectory = directory) }.configuredModel())
    }.map { it.single() }

    override suspend fun commands(directory: String?): Result<List<Command>> = remembered("commands", directory) {
        val api = clients.active().commands
        awaitBody { api.commandList(locationDirectory = directory) }.data
            .map { Command(it.name, it.description) }
            .sortedBy { it.name }
    }

    override suspend fun skills(directory: String?): Result<List<Skill>> = remembered("skills", directory) {
        val api = clients.active().skills
        awaitBody { api.skillList(locationDirectory = directory) }.data
            .map { Skill(it.id, it.name, it.description?.takeIf(String::isNotBlank)) }
            .sortedBy { it.name.lowercase() }
    }

    override suspend fun findFiles(directory: String, query: String, limit: Int): Result<FileMatches> = resultOf {
        require(limit > 0)
        val api = clients.active().files
        val response = awaitBody {
            api.fsFind(query = query, locationDirectory = directory, type = FilesystemApi.TypeFsFind.FILE, limit = limit.toString())
        }
        if (!sameWorkspaceDirectory(response.location.directory, directory)) {
            throw OpenCodeError.NotFound("The session directory is unavailable")
        }
        val windows = ServerPaths.isWindows(directory)
        val paths = response.data.asSequence().mapNotNull { workspacePath(it.path, windows) }.distinct().take(limit).toList()
        FileMatches(paths, reachedLimit = limit.takeIf { response.data.size >= it })
    }

    override suspend fun serverDirectory(): Result<String?> = resultOf {
        // Without a location the server answers with its default one: the folder it runs in.
        awaitBody { clients.active().locations.locationGet() }.directory.takeIf { it.isNotBlank() }
    }

    override suspend fun listFolders(path: String?): Result<FolderListing> = resultOf {
        val api = clients.active().files
        // No location: browsing must not open a workspace for each folder.
        val response = awaitBody { api.fsList(path = path) }
        // The server lists entries relative to its own folder, in its own path style.
        val base = response.location?.directory?.takeIf { it.isNotBlank() }
        val listedPath = when {
            base == null -> ServerPaths.normalize(requireNotNull(path))
            path == null -> ServerPaths.normalize(base)
            else -> ServerPaths.resolve(base, path)
        }
        val names = response.data.filter { it.type == FileSystemEntry.Type.DIRECTORY }
            .mapNotNull { entry ->
                val entryPath = entry.path ?: return@mapNotNull null
                if (base == null) return@mapNotNull ServerPaths.name(entryPath)
                val resolved = ServerPaths.resolve(base, entryPath)
                if (resolved == listedPath || ServerPaths.parent(resolved) == null) null else ServerPaths.name(resolved)
            }
            .filter { it.isNotBlank() && it != ".." }
            .distinct()
        FolderListing(listedPath, ServerPaths.parent(listedPath), sortFolderNames(names))
    }

    /**
     * Provider display names; models stay usable with raw IDs when the lookup fails.
     * The response also carries provider settings such as API keys: keep only id and name.
     */
    private suspend fun providerNames(directory: String?): Map<String, String> = try {
        val api = clients.active().providers
        awaitBody { api.providerList(locationDirectory = directory) }.data
            .mapNotNull { provider -> provider.id?.let { it to provider.name } }
            .toMap()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyMap()
    }

    private companion object {
        const val CATALOG_TTL_MS = 5 * 60_000L
    }
}

private fun sortFolderNames(names: List<String>): List<String> =
    names.sortedWith(compareBy<String> { it.startsWith('.') }.thenBy { it.lowercase() })
