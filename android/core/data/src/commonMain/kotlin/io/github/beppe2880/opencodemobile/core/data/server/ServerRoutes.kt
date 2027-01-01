package io.github.beppe2880.opencodemobile.core.data.server

import io.github.beppe2880.opencodemobile.core.domain.ServerInfo

/**
 * Keeps every address of a saved server and moves it to the best one that answers: the address
 * the user chose, then another direct address (LAN or VPN), otherwise the OpenTunnel relay.
 */
internal interface ServerRoutes {
    /**
     * Probes the addresses of [serverId] and switches its address to the best reachable one.
     * True when the address changed: the active server then restarts its connections.
     */
    suspend fun reroute(serverId: String): Boolean

    /**
     * Replaces the known addresses of [serverId] with the ones it reports now in `/api/info`; best
     * effort. Returns what the server reported (its version too), null when it could not be read.
     */
    suspend fun refresh(serverId: String): ServerInfo?

    object None : ServerRoutes {
        override suspend fun reroute(serverId: String) = false
        override suspend fun refresh(serverId: String): ServerInfo? = null
    }
}
