package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository

/** [SessionReads] through the repositories, which share each request with the screens asking for the same. */
internal class RemoteSessionReads(
    private val sessions: RemoteSessionRepository,
    private val chat: RemoteChatRepository,
) : SessionReads {
    override suspend fun active(serverId: String) = sessions.activeOn(serverId)
    override suspend fun permissions(serverId: String, sessionId: String) = chat.permissionsOn(serverId, sessionId)
    override suspend fun forms(serverId: String, sessionId: String) = chat.formsOn(serverId, sessionId)
    override suspend fun shells(serverId: String, directory: String) = chat.runningShellsOn(serverId, directory)
}
