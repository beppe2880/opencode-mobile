package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.network.BasicCredentials
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClient
import io.github.beppe2880.opencodemobile.core.network.OpenCodeClientFactory
import io.github.beppe2880.opencodemobile.core.network.toOpenCodeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A request pinned to the server and credentials it was made for. [generation] counts the
 * connections (address, secret and headers) a saved server had in this process: it tells two of them apart
 * without holding either, so it can key what is shared between callers.
 */
internal class ServerCall(val profile: ServerProfile, val client: OpenCodeClient, val generation: Int) {
    val serverId: String get() = profile.id
}

/**
 * Caches one authenticated client per saved server, rebuilt when its address, secret or headers change.
 * [onReplaced] is told the server and the new generation whenever that happens.
 *
 * The server on this device without a password (stopped, or its companion not asked since) has no
 * client: every call fails at once with [OpenCodeError.Unauthorized] and nothing is sent, not even
 * to its last port, which another program may hold by now.
 */
internal class OpenCodeClients(
    private val factory: OpenCodeClientFactory,
    private val servers: ServerRepository,
    private val onReplaced: (serverId: String, generation: Int) -> Unit = { _, _ -> },
) {
    private class Entry(val profile: ServerProfile, val client: OpenCodeClient, val generation: Int)

    private val cache = ConcurrentMap<String, Entry>()

    // The last generation of each server, kept when its client is closed so a new one never reuses it.
    private val generations = ConcurrentMap<String, Int>()

    fun forProfile(profile: ServerProfile): OpenCodeClient = entry(profile).client

    private fun entry(profile: ServerProfile): Entry {
        if (profile.isThisDevice && profile.secret.isEmpty()) {
            forget(profile.id)
            throw OpenCodeError.Unauthorized(THIS_DEVICE_STOPPED)
        }
        val previous = cache[profile.id]
        if (previous != null && previous.profile.connectsLike(profile)) return previous
        val generation = maxOf(previous?.generation ?: 0, generations[profile.id] ?: 0) + 1
        val client = factory.create(profile.baseUrl, BasicCredentials(profile.username, profile.secret), profile.headers)
        val next = Entry(profile, client, generation)
        cache[profile.id] = next
        generations[profile.id] = generation
        // The old address or secret is no longer valid; its calls fail like a dropped connection.
        previous?.client?.close()
        if (generation > 1) onReplaced(profile.id, generation)
        return next
    }

    /** Client for the active server; fails with [OpenCodeError.Unauthorized] when none is selected. */
    fun active(): OpenCodeClient = forProfile(activeProfile())

    /** Resolves an explicitly saved server rather than whichever one navigation made active. */
    fun forServer(serverId: String): OpenCodeClient = forProfile(savedProfile(serverId))

    /** The active server profile; fails like [active] when none is selected. */
    fun activeProfile(): ServerProfile =
        servers.activeServer.value ?: throw OpenCodeError.Unauthorized("No server selected")

    fun activeProfileOrNull(): ServerProfile? = servers.activeServer.value

    /**
     * The password of the server on this device is dropped while the app is hidden and asked again
     * once it shows. True when the active server was missing only that and has it within [timeoutMillis].
     */
    suspend fun awaitThisDevicePassword(timeoutMillis: Long): Boolean {
        if (servers.activeServer.value?.let { it.isThisDevice && it.secret.isEmpty() } != true) return false
        return withTimeoutOrNull(timeoutMillis) { servers.activeServer.first { it?.isThisDevice != true || it.secret.isNotEmpty() } } != null
    }

    fun activeIdOrNull(): String? = servers.activeServer.value?.id

    private fun savedProfile(serverId: String): ServerProfile =
        servers.servers.value.firstOrNull { it.id == serverId } ?: throw OpenCodeError.NotFound("Server is no longer saved")

    /** A call to the active server, pinned to it for as long as the call takes. */
    fun activeCall(): ServerCall = call(activeProfile())

    /** A call to saved server [serverId], active or not. */
    fun callTo(serverId: String): ServerCall = call(savedProfile(serverId))

    private fun call(profile: ServerProfile): ServerCall = entry(profile).let { ServerCall(profile, it.client, it.generation) }

    /**
     * Whether an answer to [call] is still about the server as saved now: the server was not
     * removed and neither its address nor its credentials changed since the call was made.
     */
    fun isCurrent(call: ServerCall): Boolean {
        // While the saved servers are still being read, the one a call was made to is the one known.
        val saved = servers.servers.value.firstOrNull { it.id == call.serverId } ?: return !servers.loaded.value
        return saved.connectsLike(call.profile)
    }

    /** Whether [serverId] is a saved server (or the saved servers are not read yet). */
    fun isSaved(serverId: String): Boolean = !servers.loaded.value || servers.servers.value.any { it.id == serverId }

    /** See [OpenCodeClientFactory.dropIdleConnections]. */
    fun dropIdleConnections() = factory.dropIdleConnections()

    /** Closes the client of a removed server, or of the server on this device that lost its password. */
    fun forget(serverId: String) {
        cache.remove(serverId)?.client?.close()
    }

    private companion object {
        const val THIS_DEVICE_STOPPED = "The server on this device is not running"
    }
}

/** An answer that arrived for a server that was removed or re-paired meanwhile is no answer. */
internal fun connectionChanged(): OpenCodeError = OpenCodeError.Unreachable("The server connection changed")

/**
 * Runs a remote operation, reporting every failure except cancellation as an [OpenCodeError].
 * Runs off the main thread: decoding and mapping transcripts or the model catalog is heavy
 * enough to drop frames while a chat opens.
 */
internal suspend fun <T> resultOf(block: suspend () -> T): Result<T> = try {
    Result.success(withContext(Dispatchers.Default) { block() })
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e.toOpenCodeError())
}
