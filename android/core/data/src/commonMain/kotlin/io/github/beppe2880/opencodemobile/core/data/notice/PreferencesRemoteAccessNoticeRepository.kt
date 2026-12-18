package io.github.beppe2880.opencodemobile.core.data.notice

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.domain.RemoteAccessNoticeRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * Whether the remote access notice was already decided, in app preferences. It is decided the
 * first time the session list opens and marked as soon as it shows, so it appears in one run of
 * the app only, even when it is not closed.
 */
internal class PreferencesRemoteAccessNoticeRepository(
    private val prefs: Settings,
    private val servers: ServerRepository,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : RemoteAccessNoticeRepository {

    private val mutex = Mutex()
    private val current = MutableStateFlow(false)
    override val visible: StateFlow<Boolean> = current.asStateFlow()

    override suspend fun check() {
        mutex.withLock {
            if (prefs.getBoolean(KEY_DECIDED, false)) return
            servers.loaded.first { it }
            // The server on this phone is never reached remotely: on it the notice waits for another server.
            if (servers.activeServer.value?.isThisDevice == true) return
            val saved = servers.servers.value.filterNot { it.isThisDevice }
            // A server paired just now belongs to someone opening the app for the first time.
            val usedBefore = saved.any { now() - it.addedAt >= NEW_USER_MILLIS }
            val usesRelay = saved.any { it.route != null }
            prefs.putBoolean(KEY_DECIDED, true)
            current.value = usedBefore && !usesRelay
        }
    }

    override suspend fun dismiss() {
        current.value = false
    }

    internal companion object {
        const val KEY_DECIDED = "remote_access_notice_decided"
        const val NEW_USER_MILLIS = 60L * 60 * 1000
    }
}
