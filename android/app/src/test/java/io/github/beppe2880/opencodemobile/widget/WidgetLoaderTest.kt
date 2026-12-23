package io.github.beppe2880.opencodemobile.widget

import io.github.beppe2880.opencodemobile.core.domain.CredentialKind
import io.github.beppe2880.opencodemobile.core.domain.InMemoryMutedSessions
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.MutedSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.Project
import io.github.beppe2880.opencodemobile.core.domain.ServerInfo
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.Session
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionRepository
import io.github.beppe2880.opencodemobile.core.domain.SessionStateRepository
import io.github.beppe2880.opencodemobile.core.domain.TokenUsage
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLoaderTest {

    private val servers = FakeServers()
    private val sessions = FakeSessions()
    private val mutes = InMemoryMutedSessions()
    private val loader = WidgetLoader(servers, sessions, timeoutMillis = 1_000, mutes = mutes)

    @Test
    fun `muted sessions stay listed but do not contribute to the running count`() = runTest {
        sessions.remote = listOf(session("ses_a", updatedAt = 1))
        sessions.running = setOf("ses_a")
        mutes.setMuted("ses_a", true)
        val model = loader.load() as WidgetModel.Sessions
        assertEquals(0, model.runningCount)
        assertEquals(true, model.sessions.single().muted)
        assertEquals(true, model.sessions.single().running)
    }

    @Test
    fun `the widget uses saved mutes for its server even if the observable set is still empty`() = runTest {
        val saved = object : MutedSessionRepository by mutes {
            override fun mutedForServer(serverId: String) = if (serverId == "srv") setOf("ses_a") else emptySet()
        }
        sessions.remote = listOf(session("ses_a", updatedAt = 1))
        sessions.running = setOf("ses_a")

        val model = WidgetLoader(servers, sessions, mutes = saved).load() as WidgetModel.Sessions

        assertEquals(0, model.runningCount)
        assertEquals(true, model.sessions.single().muted)
    }

    @Test
    fun `running sessions come first, then the most recently updated, without subagents or archived ones`() {
        val recent = listOf(
            session("ses_old", updatedAt = 1),
            session("ses_new", updatedAt = 5),
            session("ses_run", updatedAt = 2),
            session("ses_child", updatedAt = 9, parentId = "ses_new"),
            session("ses_archived", updatedAt = 8, archivedAt = 8),
        )

        val shown = widgetSessions(recent, running = setOf("ses_run"), limit = 12)

        assertEquals(listOf("ses_run", "ses_new", "ses_old"), shown.map { it.id })
        assertEquals(listOf(true, false, false), shown.map { it.running })
        assertEquals("project", shown.first().project)
    }

    @Test
    fun `the widget shows at most a dozen sessions`() {
        val recent = (1..20).map { session("ses_$it", updatedAt = it.toLong()) }

        assertEquals(12, widgetSessions(recent, emptySet(), limit = 12).size)
    }

    @Test
    fun `without an active server the widget asks to connect`() = runTest {
        servers.activeServer.value = null

        assertEquals(WidgetModel.NoServer, loader.load())
    }

    @Test
    fun `sessions and running state come from the server`() = runTest {
        sessions.remote = listOf(session("ses_a", updatedAt = 1), session("ses_b", updatedAt = 2))
        sessions.running = setOf("ses_a")

        val model = loader.load() as WidgetModel.Sessions

        assertEquals("Desktop", model.serverName)
        assertEquals(listOf("ses_a", "ses_b"), model.sessions.map { it.id })
        assertEquals(1, model.runningCount)
        assertEquals(false, model.stale)
    }

    @Test
    fun `sessions listed without what runs are not passed off as current`() = runTest {
        sessions.remote = listOf(session("ses_a", updatedAt = 1), session("ses_b", updatedAt = 2))
        sessions.running = setOf("ses_a")
        sessions.activeFailing = true
        val live = MutableStateFlow(ServerSessionState("srv", running = Tracked.Known(setOf("ses_b"), stale = true)))
        val loader = WidgetLoader(
            servers, sessions, timeoutMillis = 1_000, mutes = mutes,
            live = object : SessionStateRepository {
                override fun observe(serverId: String): StateFlow<ServerSessionState> = live
            },
        )

        val model = loader.load() as WidgetModel.Sessions

        // The list is new, what runs is what the app last knew: the widget says it may be out of date.
        assertEquals(true, model.stale)
        assertEquals(listOf("ses_b"), model.sessions.filter { it.running }.map { it.id })

        // Nothing known at all (a fresh process): nothing is shown as running, and still not as current.
        live.value = ServerSessionState("srv")
        val unknown = loader.load() as WidgetModel.Sessions
        assertEquals(true, unknown.stale)
        assertEquals(0, unknown.runningCount)

        sessions.activeFailing = false
        assertEquals(false, (loader.load() as WidgetModel.Sessions).stale)
    }

    @Test
    fun `an unreachable server falls back to the saved sessions, none of them running`() = runTest {
        sessions.failing = true
        sessions.cached = listOf(session("ses_saved", updatedAt = 1))
        sessions.running = setOf("ses_saved")

        val model = loader.load() as WidgetModel.Sessions

        assertEquals(listOf("ses_saved"), model.sessions.map { it.id })
        assertEquals(0, model.runningCount)
        assertEquals(true, model.stale)
    }

    @Test
    fun `a server that does not answer in time also falls back to the saved sessions`() = runTest {
        sessions.hanging = true
        sessions.cached = listOf(session("ses_saved", updatedAt = 1))

        val model = loader.load() as WidgetModel.Sessions

        assertEquals(true, model.stale)
        assertEquals(listOf("ses_saved"), model.sessions.map { it.id })
    }

    @Test
    fun `widgets refreshed together share one read of the server`() = runTest {
        sessions.remote = listOf(session("ses_a", updatedAt = 1))
        sessions.running = setOf("ses_a")
        sessions.gate = CompletableDeferred()

        val loads = List(3) { async { loader.load() } }
        runCurrent()
        sessions.gate!!.complete(Unit)
        val models = loads.awaitAll()

        assertEquals(1, sessions.listReads)
        assertEquals(1, sessions.activeReads)
        models.forEach { assertEquals(listOf("ses_a"), (it as WidgetModel.Sessions).sessions.map { s -> s.id }) }
        assertEquals(1, models.distinct().size)
    }

    @Test
    fun `a later refresh reads the server again`() = runTest {
        sessions.remote = listOf(session("ses_a", updatedAt = 1))
        loader.load()
        sessions.remote = listOf(session("ses_b", updatedAt = 2))

        val model = loader.load() as WidgetModel.Sessions

        assertEquals(2, sessions.listReads)
        assertEquals(2, sessions.activeReads)
        assertEquals(listOf("ses_b"), model.sessions.map { it.id })
    }

    @Test
    fun `a load for another server is not shared`() = runTest {
        sessions.remote = listOf(session("ses_a", updatedAt = 1))
        sessions.gate = CompletableDeferred()
        val first = async { loader.load() }
        runCurrent()

        servers.activeServer.value = servers.profile.copy(id = "srv2", name = "Laptop")
        val second = async { loader.load() }
        runCurrent()
        sessions.gate!!.complete(Unit)

        assertEquals("Desktop", (first.await() as WidgetModel.Sessions).serverName)
        assertEquals("Laptop", (second.await() as WidgetModel.Sessions).serverName)
        assertEquals(2, sessions.listReads)
    }

    @Test
    fun `widgets waiting on a load whose caller left load on their own`() = runTest {
        sessions.remote = listOf(session("ses_a", updatedAt = 1))
        sessions.gate = CompletableDeferred()
        val leaving = async { loader.load() }
        runCurrent()
        val staying = async { loader.load() }
        runCurrent()

        leaving.cancel()
        runCurrent()
        sessions.gate!!.complete(Unit)

        assertEquals(listOf("ses_a"), (staying.await() as WidgetModel.Sessions).sessions.map { it.id })
        assertEquals(2, sessions.listReads)
    }

    @Test
    fun `widgets refreshed together while the server hangs all fall back to the saved sessions once`() = runTest {
        sessions.hanging = true
        sessions.cached = listOf(session("ses_saved", updatedAt = 1))

        val models = List(3) { async { loader.load() } }.awaitAll()

        assertEquals(1, sessions.listReads)
        models.forEach {
            it as WidgetModel.Sessions
            assertEquals(true, it.stale)
            assertEquals(listOf("ses_saved"), it.sessions.map { s -> s.id })
        }
    }

    private fun session(id: String, updatedAt: Long, parentId: String? = null, archivedAt: Long? = null) =
        Session(id, parentId, "prj", "Title $id", "/home/user/project", null, null, 0.0, TokenUsage(), null, 0, updatedAt, archivedAt)
}

private class FakeSessions : SessionRepository {
    var remote: List<Session> = emptyList()
    var cached: List<Session>? = null
    var running: Set<String> = emptySet()
    var failing = false
    var activeFailing = false
    var hanging = false

    /** When set, list reads wait for it: loads stay on their way until the test opens it. */
    var gate: CompletableDeferred<Unit>? = null
    var listReads = 0
    var activeReads = 0

    override suspend fun list(search: String?, directory: String?, limit: Int, archived: Boolean?): Result<List<Session>> {
        listReads++
        if (hanging) awaitCancellation()
        gate?.await()
        return if (failing) Result.failure(OpenCodeError.Unreachable("down")) else Result.success(remote)
    }

    override suspend fun active(): Result<Set<String>> {
        activeReads++
        return if (failing || activeFailing) Result.failure(OpenCodeError.Unreachable("down")) else Result.success(running)
    }

    override suspend fun cachedList(serverId: String, directory: String?) = cached
    override suspend fun get(sessionId: String) = error("unused")
    override suspend fun create(directory: String, agent: String?, model: ModelRef?) = error("unused")
    override suspend fun rename(sessionId: String, title: String) = Result.success(Unit)
    override suspend fun delete(sessionId: String) = Result.success(Unit)
    override suspend fun fork(sessionId: String, beforeMessageId: String?) = error("unused")
    override suspend fun projects() = Result.success(emptyList<Project>())
    override suspend fun export(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit) = error("unused")
    override suspend fun exportJson(sessionId: String, onProgress: suspend (SessionExportProgress) -> Unit) = error("unused")
}

private class FakeServers : ServerRepository {
    val profile = ServerProfile("srv", "Desktop", "http://localhost:4096", secret = "x", credential = CredentialKind.Password, addedAt = 0)
    override val servers = MutableStateFlow(listOf(profile))
    override val activeServer = MutableStateFlow<ServerProfile?>(profile)
    override suspend fun probe(baseUrl: String, password: String?) = Result.success(ServerInfo("2", emptyList()))
    override suspend fun pair(baseUrl: String, code: String, name: String?) = Result.success(profile)
    override suspend fun addWithPassword(baseUrl: String, password: String, name: String?) = Result.success(profile)
    override suspend fun activate(serverId: String) = Unit
    override suspend fun rename(serverId: String, name: String) = Unit
    override suspend fun remove(serverId: String) = Unit
}
