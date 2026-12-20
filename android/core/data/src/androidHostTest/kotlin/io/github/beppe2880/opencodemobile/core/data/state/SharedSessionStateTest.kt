package io.github.beppe2880.opencodemobile.core.data.state

import io.github.beppe2880.opencodemobile.core.data.FakeServerStore
import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.baseUrl
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryMessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.testMediaCache
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.profile
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.PermissionRequest
import io.github.beppe2880.opencodemobile.core.domain.RunningWork
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.ServerSessionState
import io.github.beppe2880.opencodemobile.core.domain.SessionAttention
import io.github.beppe2880.opencodemobile.core.domain.Tracked
import io.github.beppe2880.opencodemobile.core.domain.isFresh
import io.github.beppe2880.opencodemobile.core.domain.valueOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The repositories as the app wires them, against a server: what several consumers (the list, a
 * chat, the notification monitor, the widget) read and change meets in one shared state.
 */
class SharedSessionStateTest {

    /** A server answering from [answers] by path, counting requests; a path in [held] waits for its latch. */
    private class Api : Dispatcher() {
        val answers = ConcurrentHashMap<String, String>()
        val requests = CopyOnWriteArrayList<String>()

        /** The path and the Authorization header of every request, to tell connections apart. */
        val authorizations = CopyOnWriteArrayList<Pair<String, String>>()
        val held = ConcurrentHashMap<String, CountDownLatch>()
        val arrived = ConcurrentHashMap<String, CountDownLatch>()

        /** The folders whose commands were listed, in the order asked; their answers by folder; how long each takes. */
        val shellReads = CopyOnWriteArrayList<String>()
        val shellsIn = ConcurrentHashMap<String, String>()

        @Volatile
        var slowShellMillis = 0L

        override fun dispatch(request: RecordedRequest): MockResponse {
            val path = request.path.orEmpty().substringBefore('?')
            requests += "${request.method} $path"
            authorizations += path to request.getHeader("Authorization").orEmpty()
            val folder = request.requestUrl?.queryParameter("location[directory]")?.takeIf { path == "/api/shell" && request.method == "GET" }
            if (folder != null) shellReads += folder
            // What the server holds when the request arrives is what it answers, however late.
            val body = folder?.let { shellsIn[it] } ?: answers[path]
            if (folder != null && slowShellMillis > 0) Thread.sleep(slowShellMillis)
            arrived[path]?.countDown()
            held[path]?.await(5, TimeUnit.SECONDS)
            if (request.method == "DELETE") return MockResponse().setResponseCode(204)
            if (body == null) return MockResponse().setResponseCode(404)
            return MockResponse().setHeader("Content-Type", "application/json").setBody(body)
        }

        fun count(path: String) = requests.count { it == "GET $path" }
    }

    private val first = MockWebServer()
    private val second = MockWebServer()
    private val api = Api()
    private val otherApi = Api()
    private val scope = CoroutineScope(SupervisorJob())
    private val visible = MutableStateFlow(true)
    private val store = InMemorySessionStore()
    private val writer = SessionWriter(store, scope)
    private lateinit var projection: SessionProjection
    private lateinit var graph: TestGraph
    private lateinit var sessions: RemoteSessionRepository
    private lateinit var chat: RemoteChatRepository
    private lateinit var shared: SharedSessionState
    private lateinit var reads: SessionReads

    @Before
    fun setUp() {
        first.dispatcher = api
        second.dispatcher = otherApi
        first.start()
        second.start()
        val servers = StoredServers(listOf(profile("s1", first.baseUrl()), profile("s2", second.baseUrl())), activeId = "s1")
        // As the app wires them: the clients tell the shared state of a new connection, which asks who is saved.
        graph = TestGraph(FakeServerStore(servers), onReplaced = { id, generation -> projection.connectionChanged(id, generation) })
        projection = SessionProjection(writes = writer, isSaved = graph.clients::isSaved).also { writer.snapshots = it }
        val flights = SingleFlight(scope)
        sessions = RemoteSessionRepository(graph.clients, store = store, projection = projection, flights = flights, writer = writer)
        chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache(), projection = projection, flights = flights)
        reads = RemoteSessionReads(sessions, chat)
        shared = SharedSessionState(projection, reads, graph.servers, visible, scope, writer, settleMillis = 20, streamGraceMillis = 200)
        shared.start()
        runBlocking { graph.servers.loaded.first { it } }
        for (server in listOf(api, otherApi)) server.answers["/api/info"] = """{"version":"2.3.2","pid":1,"urls":[],"paths":{"tmp":"/tmp"}}"""
        api.answers["/api/session/active"] = active()
        api.answers["/api/session/root/permission"] = permissions()
        api.answers["/api/session/root/form"] = "{\"data\":[]}"
        api.answers["/api/shell"] = shells()
        api.answers["/api/session/root"] = "{\"data\":${session("root")}}"
        api.answers["/api/session"] = "{\"data\":[${session("root")}],\"cursor\":{}}"
    }

    @After
    fun tearDown() {
        scope.cancel()
        first.shutdown()
        second.shutdown()
    }

    private fun active(vararg ids: String) = "{\"data\":{${ids.joinToString(",") { "\"$it\":{}" }}}}"

    private fun session(id: String) =
        "{\"id\":\"$id\",\"projectID\":\"p\",\"cost\":0," +
            "\"tokens\":{\"input\":0,\"output\":0,\"reasoning\":0,\"cache\":{\"read\":0,\"write\":0}}," +
            "\"time\":{\"created\":1,\"updated\":2},\"location\":{\"directory\":\"/repo\"},\"title\":\"$id\"}"

    private fun shells(vararg ids: String) = "{\"location\":{\"directory\":\"/repo\"},\"data\":[" +
        ids.joinToString(",") { id ->
            "{\"id\":\"$id\",\"status\":\"running\",\"command\":\"sleep 60\",\"cwd\":\"/repo\",\"shell\":\"/bin/sh\",\"file\":\"/tmp/$id.out\"," +
                "\"metadata\":{\"sessionID\":\"root\"},\"time\":{\"started\":5}}"
        } + "]}"

    private fun shellsOf(directory: String, vararg ids: String) = shells(*ids).replace("/repo", directory)

    private fun permissions(vararg ids: String) = "{\"data\":[" +
        ids.joinToString(",") { "{\"id\":\"$it\",\"sessionID\":\"root\",\"action\":\"edit\",\"resources\":[\"a.kt\"]}" } + "]}"

    private val state: ServerSessionState get() = shared.observe("s1").value

    private suspend fun await(condition: (ServerSessionState) -> Boolean) = withTimeout(5_000) { shared.observe("s1").first(condition) }

    private suspend fun arrivedAt(on: Api, path: String) =
        withContext(Dispatchers.IO) { assertTrue(on.arrived.getValue(path).await(5, TimeUnit.SECONDS)) }

    private fun hold(path: String, on: Api = api): CountDownLatch {
        on.arrived[path] = CountDownLatch(1)
        return CountDownLatch(1).also { on.held[path] = it }
    }

    /** Suspends, so the request this waits for can start on the test's own thread. */
    private suspend fun arrived(path: String) =
        withContext(Dispatchers.IO) { assertTrue(api.arrived.getValue(path).await(5, TimeUnit.SECONDS)) }

    @Test
    fun `consumers asking the same thing together share one request and one answer`() = runBlocking {
        api.answers["/api/session/active"] = active("root")
        val release = hold("/api/session/active")

        // The list, a chat, the monitor and the widget, at the same moment.
        val asked = List(4) { async { sessions.active() } } + List(3) { async { chat.permissions("root") } }
        arrived("/api/session/active")
        delay(100)
        release.countDown()
        val answers = asked.awaitAll()

        assertEquals(1, api.count("/api/session/active"))
        assertEquals(1, api.count("/api/session/root/permission"))
        assertTrue(answers.all { it.isSuccess })
        assertEquals(setOf("root"), state.running.valueOrNull)
        // Nothing is cached: the next question is a new request.
        sessions.active()
        assertEquals(2, api.count("/api/session/active"))
    }

    @Test
    fun `an answer on its way does not undo an event and is not joined after it`() = runBlocking {
        projection.onStream("s1", connected = true)
        api.answers["/api/session/root/permission"] = permissions("per_1")
        val release = hold("/api/session/root/permission")
        val early = async { chat.permissions("root") }
        arrived("/api/session/root/permission")

        // Answered elsewhere while the list was being read.
        projection.onEvent("s1", ServerEvent.PermissionChanged("root", repliedId = "per_1"))
        api.held.remove("/api/session/root/permission")
        api.answers["/api/session/root/permission"] = permissions()
        // Asked after the event: a request of its own, not the one sent before it.
        val late = chat.permissions("root").getOrThrow()
        release.countDown()

        assertEquals(emptyList<PermissionRequest>(), late)
        assertEquals(emptyList<PermissionRequest>(), early.await().getOrThrow())
        assertEquals(2, api.count("/api/session/root/permission"))
        assertEquals(Tracked.Known(emptyList<PermissionRequest>()), state.permissions["root"])
    }

    @Test
    fun `a command stopped in a chat is gone from the list at once and a scan on its way does not bring it back`() = runBlocking {
        projection.onStream("s1", connected = true)
        val list = shared.observe("s1").launchIn(scope)
        sessions.list().getOrThrow()
        api.answers["/api/shell"] = shells("sh_1")
        sessions.active().getOrThrow()
        chat.runningShells("/repo").getOrThrow()
        assertEquals(listOf("sh_1"), await { it.work["root"] != null }.work.getValue("root").commands.map { it.id })

        // The list's scan left before the stop and still lists the command.
        val release = hold("/api/shell")
        val scan = async { chat.runningShells("/repo") }
        arrived("/api/shell")
        val reads = api.count("/api/shell")
        api.held.remove("/api/shell/sh_1")
        chat.stopShell("/repo", "sh_1").getOrThrow()

        // Zero without another read and without waiting for a poll.
        assertEquals(Tracked.Known(RunningWork()), state.workOf(state.sessions.getValue("root")))
        assertEquals(reads, api.count("/api/shell"))
        release.countDown()
        assertEquals(emptyList<Any>(), scan.await().getOrThrow())
        assertTrue(state.work.isEmpty())
        list.cancel()
    }

    @Test
    fun `an answer of the previous server never reaches the one switched to`() = runBlocking {
        api.answers["/api/session/active"] = active("theirs")
        otherApi.answers["/api/session/active"] = active()
        val release = hold("/api/session/active")
        val before = async { sessions.active() }
        arrived("/api/session/active")

        graph.servers.activate("s2")
        release.countDown()

        assertEquals(setOf("theirs"), before.await().getOrThrow())
        assertEquals(setOf("theirs"), shared.observe("s1").value.running.valueOrNull)
        assertEquals(Tracked.Unknown, shared.observe("s2").value.running)
        assertEquals(emptySet<String>(), sessions.active().getOrThrow())
        assertEquals(emptySet<String>(), shared.observe("s2").value.running.valueOrNull)
        assertEquals(setOf("theirs"), shared.observe("s1").value.running.valueOrNull)
    }

    @Test
    fun `returning to the app reconciles what was pending without a new stream and together with a reconnect`() = runBlocking {
        val watcher = shared.observe("s1").launchIn(scope)
        projection.onStream("s1", connected = true)
        sessions.list().getOrThrow()
        api.answers["/api/session/active"] = active("root")
        api.answers["/api/session/root/permission"] = permissions("per_1")
        api.answers["/api/shell"] = shells("sh_1")
        sessions.active().getOrThrow()
        chat.permissions("root").getOrThrow()
        chat.runningShells("/repo").getOrThrow()
        withTimeout(5_000) { while (shared.reconciliations < 1) delay(10) }
        delay(100)
        val reconciled = shared.reconciliations
        val activeReads = api.count("/api/session/active")

        // Everything ended while the app was away; no event says so.
        api.answers["/api/session/active"] = active()
        api.answers["/api/session/root/permission"] = permissions()
        api.answers["/api/shell"] = shells()
        visible.value = false
        delay(50)
        visible.value = true
        // The stream reconnects at the same moment: one reconciliation, not two.
        projection.onStream("s1", connected = false)
        projection.onStream("s1", connected = true)
        // Until the server answers, what was known stays on screen, as provisional.
        assertEquals(SessionAttention.Permission, state.attentionOf(listOf("root"))?.valueOrNull)
        assertTrue((state.running as Tracked.Known).stale)

        await { it.running == Tracked.Known(emptySet<String>()) && it.permissions["root"] == Tracked.Known(emptyList<PermissionRequest>()) }
        await { it.work.isEmpty() && it.shells["/repo"]?.valueOrNull?.isEmpty() == true }
        delay(150)
        assertEquals(reconciled + 1, shared.reconciliations)
        assertEquals(activeReads + 1, api.count("/api/session/active"))
        watcher.cancel()
    }

    @Test
    fun `a hole in a session's event sequence reads that session again and a server full of holes is not read at every one`() = runBlocking {
        val watcher = shared.observe("s1").launchIn(scope)
        projection.onStream("s1", connected = true)
        api.answers["/api/session/active"] = active("root")
        api.answers["/api/session/root/permission"] = permissions("per_1")
        sessions.active().getOrThrow()
        chat.permissions("root").getOrThrow()
        chat.forms("root").getOrThrow()
        withTimeout(5_000) { while (shared.reconciliations < 1) delay(10) }
        delay(100)
        val activeReads = api.count("/api/session/active")
        val permissionReads = api.count("/api/session/root/permission")

        // The events that ended the turn and answered the request never arrived.
        api.answers["/api/session/active"] = active()
        api.answers["/api/session/root/permission"] = permissions()
        projection.onSequence("s1", "root", 3)
        projection.onSequence("s1", "root", 9)
        // Meanwhile everything stays as it was known, undimmed.
        assertEquals(Tracked.Known(setOf("root")), state.running)

        await { it.running == Tracked.Known(emptySet<String>()) && it.permissions["root"] == Tracked.Known(emptyList<PermissionRequest>()) }
        assertEquals(activeReads + 1, api.count("/api/session/active"))
        assertEquals(permissionReads + 1, api.count("/api/session/root/permission"))

        // More holes right after are counted, not read: some servers do not send every event.
        repeat(20) { projection.onSequence("s1", "root", 20L + it * 2) }
        delay(200)
        assertEquals(21, projection.gaps("s1"))
        assertEquals(activeReads + 1, api.count("/api/session/active"))
        watcher.cancel()
    }

    @Test
    fun `folders the list is scanning are not listed a second time by the reconciliation of a return or a reconnect`() = runBlocking {
        withTimeout(20_000) {
            val watcher = shared.observe("s1").launchIn(scope)
            projection.onStream("s1", connected = true)
            // Six folders; the two with a command running are the last the scan gets to.
            val folders = (1..6).map { "/d$it" }
            val busy = listOf("/d5", "/d6")
            folders.forEach { api.shellsIn[it] = shellsOf(it) }
            busy.forEach { api.shellsIn[it] = shellsOf(it, "sh_${it.takeLast(1)}") }
            sessions.active().getOrThrow()
            folders.forEach { chat.runningShells(it).getOrThrow() }
            while (shared.reconciliations < 1) delay(10)
            delay(100)
            // Each list takes a while: the scan of six folders is much slower than the reconciliation is to start.
            api.slowShellMillis = 70

            /** The session list on screen: it says which folders it is about to list, then lists them one by one. */
            suspend fun scan(upTo: Int = folders.size): List<String> {
                api.shellReads.clear()
                val claim = shared.claimShellReads("s1", folders)
                try {
                    folders.take(upTo).forEach { chat.runningShells(it).getOrThrow() }
                } finally {
                    claim.release()
                }
                // Long enough for a reconciliation that was held back to run, if one has anything to read.
                delay(400)
                return api.shellReads.toList()
            }

            // The app returns: everything is in doubt, the reconciliation is mandatory, the list scans.
            visible.value = false
            delay(50)
            visible.value = true
            assertEquals(folders, scan())
            assertTrue(busy.all { state.shells.getValue(it).isFresh })

            // The stream reconnects: the same again.
            projection.onStream("s1", connected = false)
            projection.onStream("s1", connected = true)
            assertEquals(folders, scan())

            // The scan stops before it gets to the busy folders (the list was left, a request failed):
            // what it took on and did not read is read for it, once; folders showing nothing are not.
            projection.onStream("s1", connected = false)
            projection.onStream("s1", connected = true)
            val stopped = scan(upTo = 3)
            assertEquals(folders.take(3), stopped.take(3))
            assertEquals(busy.toSet(), stopped.drop(3).toSet())
            assertEquals(5, stopped.size)
            assertTrue(busy.all { state.shells.getValue(it).isFresh })

            // No list on screen (a chat is open, or only the notifications watch): nothing is claimed,
            // and the reconciliation reads what was running, as before.
            api.shellReads.clear()
            projection.onStream("s1", connected = false)
            projection.onStream("s1", connected = true)
            await { shared -> busy.all { shared.shells.getValue(it).isFresh } }
            assertEquals(busy.toSet(), api.shellReads.toSet())
            assertEquals(2, api.shellReads.size)

            // Something happens in a folder the scan already listed: that is news, not the scan's any more.
            projection.onStream("s1", connected = false)
            projection.onStream("s1", connected = true)
            api.shellReads.clear()
            val claim = shared.claimShellReads("s1", folders)
            chat.runningShells("/d5").getOrThrow()
            projection.onEvent("s1", ServerEvent.ShellsChanged("/d5"))
            shared.requestReconcile("s1")
            (folders - "/d5").forEach { chat.runningShells(it).getOrThrow() }
            claim.release()
            delay(400)
            assertEquals(2, api.shellReads.count { it == "/d5" })
            assertEquals(1, api.shellReads.count { it == "/d6" })
            assertEquals(7, api.shellReads.size)
            watcher.cancel()
        }
    }

    @Test
    fun `nothing is read for a server nobody watches`() = runBlocking {
        sessions.active().getOrThrow()
        val requests = api.requests.size

        visible.value = false
        delay(50)
        visible.value = true
        projection.onStream("s1", connected = true)
        delay(200)

        assertEquals(requests, api.requests.size)
    }

    @Test
    fun `another server kept connected is reconciled on its own stream, and one without a stream is not read`() = runBlocking {
        otherApi.answers["/api/session/active"] = active("other_root")
        val watcher = shared.observe("s2").launchIn(scope)
        withTimeout(5_000) { while (projection.watchers("s2") == 0) delay(10) }

        // Watched but neither active nor connected: nothing keeps an answer current, so nothing is asked.
        projection.markStale("s2")
        shared.requestReconcile("s2")
        delay(300)
        assertEquals(0, otherApi.count("/api/session/active"))

        // Its stream connects while s1 stays active: what runs there is read from it, not from s1.
        projection.onStream("s2", connected = true)
        withTimeout(5_000) { shared.observe("s2").first { it.running.valueOrNull == setOf("other_root") } }
        assertEquals(1, otherApi.count("/api/session/active"))
        assertEquals(0, api.count("/api/session/active"))
        watcher.cancel()
    }

    @Test
    fun `a removed server keeps nothing and an answer still on its way is neither stored nor returned`() = runBlocking {
        val watcher = shared.observe("s1").launchIn(scope)
        sessions.list().getOrThrow()
        assertEquals(listOf("root"), store.lists.getValue("s1" to "sessions:"))
        val release = hold("/api/session")
        val late = async { sessions.list() }
        arrived("/api/session")

        graph.servers.remove("s1")
        projection.forgetServer("s1")
        writer.clearServer("s1")
        release.countDown()

        // The answer came through a connection that is no longer a saved server's.
        assertTrue(late.await().isFailure)
        assertTrue(store.lists.keys.none { it.first == "s1" })
        assertTrue(store.sessions.keys.none { it.first == "s1" })
        // The screen still watching, and rows it would store, build nothing up again.
        sessions.cacheList("s1", null, listOf(testSession("ghost")))
        assertTrue(shared.observe("s1").value.sessions.isEmpty())
        assertTrue(store.lists.keys.none { it.first == "s1" })
        delay(100)
        assertEquals(0, projection.watchers("s1"))
        watcher.cancel()
    }

    @Test
    fun `a reconciliation asks the server it is about, also when another one became active meanwhile`() = runBlocking {
        val watcher = shared.observe("s1").launchIn(scope)
        projection.onStream("s1", connected = true)
        api.answers["/api/session/active"] = active("root")
        api.answers["/api/session/root/permission"] = permissions("per_1")
        api.answers["/api/shell"] = shells("sh_1")
        sessions.active().getOrThrow()
        chat.permissions("root").getOrThrow()
        chat.runningShells("/repo").getOrThrow()
        withTimeout(5_000) { while (shared.reconciliations < 1) delay(10) }
        delay(100)
        api.requests.clear()

        // The stream reconnects; the reconciliation's first request is on its way when the user switches server.
        val release = hold("/api/session/active")
        projection.onStream("s1", connected = false)
        projection.onStream("s1", connected = true)
        arrived("/api/session/active")
        graph.servers.activate("s2")
        release.countDown()
        delay(300)

        // Nothing of the first server (its session, its folder) was asked of the second.
        assertTrue(otherApi.requests.none { "root" in it || "/api/shell" in it || "/api/session/active" in it })
        // A read that names its server reaches it whichever is active.
        api.held.clear()
        assertEquals(listOf("per_1"), (reads.permissions("s1", "root").getOrThrow() as List<*>).map { (it as PermissionRequest).id })
        assertEquals(setOf("root"), reads.active("s1").getOrThrow())
        assertTrue(otherApi.requests.none { "root" in it })
        watcher.cancel()
    }

    @Test
    fun `an answer asked with the credentials a server had before it was paired again is neither kept nor returned`() = runBlocking {
        projection.onStream("s1", connected = true)
        api.answers["/api/session/active"] = active("before")
        sessions.active().getOrThrow()
        val release = hold("/api/session/active")
        val old = async { sessions.active() }
        val oldToo = async { sessions.active() }
        arrived("/api/session/active")

        // Paired again at the same address: the same saved server, another secret.
        graph.servers.addWithPassword(first.baseUrl(), "another-secret").getOrThrow()
        assertEquals("s1", graph.servers.activeServer.value?.id)
        api.held.clear()
        api.answers["/api/session/active"] = active("after")
        // Asked with the new credentials: a request of its own, not the one the old ones sent.
        val fresh = sessions.active()
        release.countDown()

        assertEquals(setOf("after"), fresh.getOrThrow())
        // The old answer is about whatever the old secret reached: it fails like its connection.
        assertTrue(old.await().isFailure)
        assertTrue(oldToo.await().isFailure)
        assertEquals(setOf("after"), state.running.valueOrNull)
        assertEquals(3, api.count("/api/session/active"))
        // The requests of the two connections never carried the same secret.
        assertEquals(2, api.authorizations.filter { it.first == "/api/session/active" }.map { it.second }.distinct().size)
    }

    @Test
    fun `an answer confirms what it read also while the stream is down and stays so through reconnect attempts`() = runBlocking {
        val watcher = shared.observe("s1").launchIn(scope)
        projection.onStream("s1", connected = true)
        api.answers["/api/session/active"] = active("root")
        sessions.active().getOrThrow()
        withTimeout(5_000) { while (shared.reconciliations < 1) delay(10) }
        delay(100)

        projection.onStream("s1", connected = false)
        assertEquals(Tracked.Known(setOf("root"), stale = true), state.running)

        // The stream stays down, the server answers: what it said is not shown as doubtful.
        sessions.active().getOrThrow()
        assertEquals(Tracked.Known(setOf("root")), state.running)
        // Every further attempt to reconnect is no news.
        repeat(3) { projection.onStream("s1", connected = false) }
        assertEquals(Tracked.Known(setOf("root")), state.running)
        watcher.cancel()
    }

    @Test
    fun `returning to the app reconciles also without a stream and reads once when the stream connects right after`() = runBlocking {
        val watcher = shared.observe("s1").launchIn(scope)
        api.answers["/api/session/active"] = active("root")
        sessions.active().getOrThrow()
        val reads = api.count("/api/session/active")
        api.answers["/api/session/active"] = active()

        // No stream at all (it never connected): the return still reads.
        visible.value = false
        delay(50)
        visible.value = true
        await { it.running == Tracked.Known(emptySet<String>()) }
        assertEquals(reads + 1, api.count("/api/session/active"))

        // The usual return: the stream paused in the background and connects a moment later.
        visible.value = false
        delay(50)
        visible.value = true
        delay(60)
        projection.onStream("s1", connected = true)
        delay(500)
        // One read, made after the connection, for both triggers.
        assertEquals(reads + 2, api.count("/api/session/active"))
        assertEquals(Tracked.Known(emptySet<String>()), state.running)
        watcher.cancel()
    }

    @Test
    fun `triggers arriving while a reconciliation ends are not lost`() = runBlocking {
        val watcher = shared.observe("s1").launchIn(scope)
        projection.onStream("s1", connected = true)
        sessions.active().getOrThrow()
        withTimeout(5_000) { while (shared.reconciliations < 1) delay(10) }
        // Many triggers, some of them landing just as a pass ends: every one is followed by a pass.
        repeat(40) {
            projection.markStale("s1")
            shared.requestReconcile("s1")
            delay(7)
        }
        await { it.running.isFresh }
        watcher.cancel()
    }
}
