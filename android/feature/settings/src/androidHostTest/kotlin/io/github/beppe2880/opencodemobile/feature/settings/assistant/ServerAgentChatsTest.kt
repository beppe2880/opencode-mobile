package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.RecentModelRepository
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.feature.settings.FakeServers
import io.github.beppe2880.opencodemobile.feature.settings.FakeSettings
import io.github.beppe2880.opencodemobile.feature.settings.usage.FakeCatalog
import io.github.beppe2880.opencodemobile.feature.settings.usage.FakeSessions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerAgentChatsTest {
    private val answer = CompletableDeferred<Unit>()
    private val sessions = SlowSessions(answer)
    private val sent = mutableListOf<Pair<String, List<PromptAttachment>>>()
    private val chats = ServerAgentChats(FakeServers(), sessions, FakeCatalog(), NoRecents, FakeSettings()) { id, request, context, _ ->
        sent += id to request.attachments + context
    }
    private val file = PromptAttachment("data:,a", "a.txt")

    @Test
    fun `the new chat gets the files and the settings`() = runTest {
        answer.complete(Unit)
        assertEquals("ses_1", chats.start(AgentChoices("/srv"), AssistantRequest("hi", listOf(file)), "settings").getOrThrow())
        assertEquals(listOf("a.txt", "opencode-mobile-settings.txt"), sent.single().second.map { it.name })
        assertEquals(emptyList<String>(), sessions.deleted)
    }

    @Test
    fun `a chat created after stop is deleted and gets no message`() = runTest {
        val start = launch { chats.start(AgentChoices("/srv"), AssistantRequest("hi"), "settings") }
        advanceUntilIdle()
        start.cancel()
        answer.complete(Unit)
        advanceUntilIdle()
        assertEquals(listOf("ses_1"), sessions.deleted)
        assertEquals(0, sent.size)
    }
}

private class SlowSessions(private val answer: CompletableDeferred<Unit>) : SessionRepository by FakeSessions() {
    val deleted = mutableListOf<String>()
    override suspend fun create(directory: String, agent: String?, model: ModelRef?): Result<Session> {
        answer.await()
        return Result.success(Session("ses_1", null, "p", "", directory, agent, model, 0.0, TokenUsage(), null, 0, 0, null))
    }
    override suspend fun delete(sessionId: String): Result<Unit> {
        deleted += sessionId
        return Result.success(Unit)
    }
}

private object NoRecents : RecentModelRepository {
    override fun recent(): List<ModelRef> = emptyList()
    override fun used(model: ModelRef) = Unit
    override fun favorites(): List<ModelRef> = emptyList()
    override fun setFavorite(model: ModelRef, favorite: Boolean) = Unit
}
