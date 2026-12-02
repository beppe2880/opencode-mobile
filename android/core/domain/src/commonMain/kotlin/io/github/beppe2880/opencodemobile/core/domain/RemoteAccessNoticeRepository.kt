package io.github.beppe2880.opencodemobile.core.domain

import kotlinx.coroutines.flow.StateFlow

/**
 * The one-time notice above the sessions telling people who used the app before remote access
 * that a VPN is no longer needed: `opencode pair --remote` makes their server reachable anywhere.
 */
interface RemoteAccessNoticeRepository {
    /** True while the notice is on screen, in the run of the app where it was shown. */
    val visible: StateFlow<Boolean>

    /**
     * The session list was opened. The first time, decides once and for all: the notice shows
     * when a server was saved a while before (the app was used before) and none of them is
     * reachable through OpenTunnel yet. A new user never sees it.
     */
    suspend fun check()

    /** The notice was closed. */
    suspend fun dismiss()
}
