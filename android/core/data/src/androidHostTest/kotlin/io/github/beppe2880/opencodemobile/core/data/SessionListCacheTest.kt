package io.github.beppe2880.opencodemobile.core.data

import com.russhwolf.settings.SharedPreferencesSettings
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryListCache
import io.github.beppe2880.opencodemobile.core.data.cache.ListCache
import io.github.beppe2880.opencodemobile.core.data.cache.SessionStore
import io.github.beppe2880.opencodemobile.core.data.draft.PreferencesDraftRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository
import io.github.beppe2880.opencodemobile.core.data.state.InMemorySessionStore
import io.github.beppe2880.opencodemobile.core.data.state.SessionProjection
import io.github.beppe2880.opencodemobile.core.data.state.SessionWriter
import io.github.beppe2880.opencodemobile.core.data.state.SingleFlight
import io.github.beppe2880.opencodemobile.core.data.state.fullPage
import io.github.beppe2880.opencodemobile.core.data.state.testSession
import io.github.beppe2880.opencodemobile.core.data.state.wholeList
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.ServerEvent
import io.github.beppe2880.opencodemobile.core.domain.SessionExportProgress
import io.github.beppe2880.opencodemobile.core.domain.SessionExportStage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SessionListCacheTest {

    private val server = MockWebServer()
    private val lists = InMemoryListCache()
    private val store = InMemorySessionStore()
    private val scope = CoroutineScope(SupervisorJob())
    private val writer = SessionWriter(store, scope)
    private val projection = SessionProjection(writes = writer)
    private lateinit var graph: TestGraph

    /** A repository wired as in the app: lists in [store], written through [writer] with the shared state. */
    private fun cachingRepository() =
        RemoteSessionRepository(graph.clients, lists, store = store, projection = projection, flights = SingleFlight(scope), writer = writer)

    @Before
    fun setUp() {
        server.start()
        graph = TestGraph.activeOn(server)
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.shutdown()
    }

    private fun fixture(name: String) = requireNotNull(javaClass.classLoader?.getResource(name)).readText()

    @Test
    fun `export requests full original text from the generated API and maps all messages`() = runBlocking {
        val repository = RemoteSessionRepository(graph.clients, lists)
        val info = Json.parseToJsonElement(fixture("session_get.json")).jsonObject.getValue("data")
        val messages = Json.parseToJsonElement(fixture("session_messages.json")).jsonObject.getValue("data")
        val body = JsonObject(mapOf("data" to JsonObject(mapOf("info" to info, "messages" to messages))))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(body.toString()))
        val exported = repository.export("ses_test").getOrThrow()
        val request = server.takeRequest()
        assertEquals("/api/experimental/session/ses_test/export?sanitize=false", request.path)
        assertTrue(exported.any { it is Message.User })
        assertTrue(exported.any { it is Message.Assistant })
        server.enqueue(MockResponse().setResponseCode(404))
        assertTrue(repository.export("ses_test").exceptionOrNull() is OpenCodeError.NotFound)
    }

    @Test
    fun `export accepts legacy provider metadata and current native metadata with identical content`() = runBlocking {
        val repository = RemoteSessionRepository(graph.clients, lists)
        val info = Json.parseToJsonElement(fixture("session_get.json")).jsonObject.getValue("data")
        val original = Json.parseToJsonElement(fixture("session_messages.json")).jsonObject.getValue("data").jsonArray
        val metadata = JsonObject(mapOf("opaque" to JsonPrimitive("fixture-metadata")))
        val baseline = JsonObject(mapOf("data" to JsonObject(mapOf("info" to info, "messages" to original))))
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(baseline.toString()))
        val expected = repository.export("ses_test").getOrThrow()
        server.takeRequest()

        // Contract refresh #246 replaced optional providerState/state with native, and added
        // optional time.firstToken. None should change the user-facing export or require 2.3.2.
        for (legacy in listOf(true, false)) {
            val messages = JsonArray(
                original.map { element ->
                    val message = element.jsonObject
                    if (message["type"] != JsonPrimitive("assistant")) return@map element
                    val content = JsonArray(
                        message.getValue("content").jsonArray.map { item ->
                            val part = item.jsonObject
                            val key = if (legacy) {
                                if (part["type"] == JsonPrimitive("tool")) "providerState" else "state"
                            } else {
                                "native"
                            }
                            val fields = part - "native" - "providerState" - "providerResultState"
                            // A tool's state is its actual input/output, not provider metadata.
                            val clean = if (part["type"] == JsonPrimitive("tool")) fields else fields - "state"
                            JsonObject(clean + (key to metadata))
                        },
                    )
                    val time = message.getValue("time").jsonObject
                    JsonObject(
                        (message - "providerState" - "native") + mapOf(
                            (if (legacy) "providerState" else "native") to metadata,
                            "content" to content,
                            "time" to if (legacy) time else JsonObject(time + ("firstToken" to time.getValue("created"))),
                        ),
                    )
                },
            )
            val body = JsonObject(mapOf("data" to JsonObject(mapOf("info" to info, "messages" to messages))))
            server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(body.toString()))
            assertEquals(expected, repository.export("ses_test").getOrThrow())
            assertEquals("/api/experimental/session/ses_test/export?sanitize=false", server.takeRequest().path)
        }
    }

    @Test
    fun `JSON export preserves native metadata and unknown messages without the HTTP envelope`() = runBlocking {
        val repository = RemoteSessionRepository(graph.clients, lists)
        val info = Json.parseToJsonElement(fixture("session_get.json")).jsonObject.getValue("data").jsonObject
        val original = Json.parseToJsonElement(fixture("session_messages.json")).jsonObject.getValue("data").jsonArray
        val unknown = Json.parseToJsonElement("""{"type":"future-message","native":{"providerState":"retained"}}""")
        val data = JsonObject(
            mapOf(
                "info" to JsonObject(info + ("future-info" to JsonPrimitive("retained"))),
                "messages" to JsonArray(original + unknown),
                "future-field" to JsonPrimitive("retained"),
            ),
        )
        server.enqueue(MockResponse().setBody(JsonObject(mapOf("data" to data)).toString()))
        val exported = Json.parseToJsonElement(repository.exportJson("ses_test").getOrThrow())
        assertEquals(data, exported)
        assertEquals("/api/experimental/session/ses_test/export?sanitize=false", server.takeRequest().path)
    }

    @Test
    fun `repeat exports download the current session again`() = runBlocking {
        val repository = RemoteSessionRepository(graph.clients, lists)
        for (title in listOf("First version", "Updated version")) {
            server.enqueue(MockResponse().setBody("""{"data":{"info":{"title":"$title"},"messages":[]}}"""))
            val stages = mutableListOf<SessionExportProgress>()
            val exported = Json.parseToJsonElement(repository.exportJson("ses_test", stages::add).getOrThrow()).jsonObject
            assertEquals(JsonPrimitive(title), exported.getValue("info").jsonObject.getValue("title"))
            assertEquals("/api/experimental/session/ses_test/export?sanitize=false", server.takeRequest().path)
            assertEquals(SessionExportStage.WaitingForServer, stages.first().stage)
        }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `JSON export rejects invalid documents and preserves HTTP failures`() = runBlocking<Unit> {
        val repository = RemoteSessionRepository(graph.clients, lists)
        for (body in listOf("not json", "{}", """{"data":{"info":{},"messages":"invalid"}}""")) {
            server.enqueue(MockResponse().setBody(body))
            assertTrue(repository.exportJson("ses_test").exceptionOrNull() is OpenCodeError.Server)
            server.takeRequest()
        }
        server.enqueue(MockResponse().setResponseCode(404))
        assertTrue(repository.exportJson("ses_test").exceptionOrNull() is OpenCodeError.NotFound)
        server.takeRequest()
        server.enqueue(MockResponse().setResponseCode(401))
        assertTrue(repository.exportJson("ses_test").exceptionOrNull() is OpenCodeError.Unauthorized)
        server.takeRequest()
    }

    @Test
    fun `unsearched lists and projects are stored per server and directory`() = runBlocking {
        val repository = cachingRepository()
        assertNull(repository.cachedList("s1"))

        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(fixture("session_list.json")))
        val loaded = repository.list(directory = "/home/user/project").getOrThrow()
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(fixture("session_list.json")))
        repository.list(search = "probe").getOrThrow()
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(fixture("project_list.json")))
        val projects = repository.projects().getOrThrow()

        assertEquals(loaded, repository.cachedList("s1", "/home/user/project"))
        // Searches are not stored: they would replace the full list shown on the next start.
        assertNull(repository.cachedList("s1"))
        assertNull(repository.cachedList("s2", "/home/user/project"))
        assertEquals(projects, repository.cachedProjects("s1"))

        lists.clearServer("s1")
        writer.clearServer("s1")
        assertNull(repository.cachedList("s1", "/home/user/project"))
        assertNull(repository.cachedProjects("s1"))
    }

    @Test
    fun `a list changed by events is stored and every list shows the session as it is now`() = runBlocking {
        val repository = cachingRepository()
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(fixture("session_list.json")))
        val loaded = repository.list().getOrThrow()
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(fixture("session_list.json")))
        repository.list(directory = "/home/user/project").getOrThrow()
        val requests = server.requestCount

        val renamed = ServerEvent.SessionChange.Renamed("Renamed by an event")
        projection.onEvent("s1", ServerEvent.SessionChanged(loaded.first().id, change = renamed))
        val changed = listOf(loaded.first().copy(title = "Renamed by an event")) + loaded.drop(1)
        repository.cacheList("s1", null, changed)
        writer.flush()

        // A chat opened from the row shows the same title at once.
        assertEquals("Renamed by an event", repository.cached(loaded.first().id)?.title)
        assertEquals(changed, repository.cachedList("s1"))
        // The session is stored once: no list keeps an older copy of it.
        assertEquals(changed, repository.cachedList("s1", "/home/user/project"))
        assertEquals("Renamed by an event", store.sessions.getValue("s1" to loaded.first().id).title)
        assertEquals(requests, server.requestCount)
    }

    @Test
    fun `a failed load keeps the stored list`() = runBlocking {
        val repository = cachingRepository()
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(fixture("session_list.json")))
        val loaded = repository.list().getOrThrow()
        server.enqueue(MockResponse().setResponseCode(500))

        assertTrue(repository.list().isFailure)
        assertEquals(loaded, repository.cachedList("s1"))
    }

    @Test
    fun `deleting a session removes it from every saved list of that server`() = runBlocking {
        val repository = cachingRepository()
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))
        val loaded = repository.list().getOrThrow()
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))
        repository.list(directory = "/home/user/project").getOrThrow()
        store.writeList("s2", SessionStore.key(null), loaded, wholeList(100))
        val deletedId = loaded.single().id
        server.enqueue(MockResponse().setResponseCode(204))

        repository.delete(deletedId).getOrThrow()
        writer.flush()

        // Gone from the device too, not only hidden by what memory knows.
        assertTrue(store.lists.filterKeys { it.first == "s1" }.values.all { it.isEmpty() })
        assertTrue(repository.cachedList("s1")?.isEmpty() == true)
        assertTrue(repository.cachedList("s1", "/home/user/project")?.isEmpty() == true)
        assertEquals(loaded, repository.cachedList("s2"))
        assertNull(repository.cached(deletedId))
    }

    @Test
    fun `a failed delete keeps the saved lists`() = runBlocking {
        val repository = cachingRepository()
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))
        val loaded = repository.list().getOrThrow()
        server.enqueue(MockResponse().setResponseCode(500))

        assertTrue(repository.delete(loaded.single().id).isFailure)
        assertEquals(loaded, repository.cachedList("s1"))
    }

    @Test
    fun `clearing a server deletes only its drafts`() {
        val values = InMemoryPreferences()
        val prefs = SharedPreferencesSettings(values)
        val store = FakeServerStore(StoredServers(listOf(profile("s1", "http://a"), profile("s2", "http://b")), activeId = "s1"))
        PreferencesDraftRepository(prefs, TestGraph(store).clients).save("ses_1", "mine")
        PreferencesDraftRepository(prefs, TestGraph(FakeServerStore(store.stored.copy(activeId = "s2"))).clients).save("ses_1", "other")

        PreferencesDraftRepository.clearServer(prefs, "s1")

        assertEquals(setOf("s2/ses_1"), values.values.keys)
        PreferencesDraftRepository.clearServer(prefs, "unknown")
        assertEquals(setOf("s2/ses_1"), values.values.keys)
    }

    @Test
    fun `archived lists are not cached and request the archived filter`() = runBlocking {
        val repository = cachingRepository()
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))

        repository.list(archived = true).getOrThrow()

        assertTrue(server.takeRequest().path!!.contains("archived=true"))
        assertNull(repository.cachedList("s1"))
    }

    @Test
    fun `archiving patches the session and drops it from the stored list`() = runBlocking {
        val repository = cachingRepository()
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))
        val loaded = repository.list().getOrThrow()
        server.takeRequest()
        server.enqueue(MockResponse().setResponseCode(204))

        repository.setArchived(loaded.single().id, true).getOrThrow()

        val request = server.takeRequest()
        assertEquals("PATCH", request.method)
        assertTrue(request.path!!.endsWith("/api/session/${loaded.single().id}"))
        assertTrue(request.body.readUtf8().contains("\"archived\":true"))
        assertTrue(repository.cachedList("s1")?.none { it.id == loaded.single().id } != false)
    }

    @Test
    fun `a short list from the widget does not shorten the stored one`() = runBlocking {
        val repository = cachingRepository()
        val sessions = List(40) { testSession("ses_$it", updatedAt = 1_000L - it) }
        store.writeList("s1", SessionStore.key(null), sessions, fullPage(100))
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))

        // One session comes back for a limit of one: the page may be cut short.
        val listed = repository.list(limit = 1).getOrThrow()

        val stored = repository.cachedList("s1")!!
        assertEquals(41, stored.size)
        assertEquals(listed.single().id, stored.first().id)
    }

    @Test
    fun `a list with a row that does not decode replaces nothing and removes no session`() = runBlocking {
        val repository = cachingRepository()
        val sessions = List(40) { testSession("ses_$it", updatedAt = 1_000L - it) }
        store.writeList("s1", SessionStore.key(null), sessions, fullPage(100))
        // Two rows, no cursor, fewer than asked: the whole list, if only both could be read.
        val row = Json.parseToJsonElement(fixture("session_list.json")).jsonObject.getValue("data").jsonArray.first()
        val body =
            JsonObject(mapOf("data" to JsonArray(listOf(row, JsonObject(mapOf("id" to JsonPrimitive("ses_future"))))), "cursor" to JsonObject(emptyMap())))
        server.enqueue(MockResponse().setBody(body.toString()))

        val listed = repository.list().getOrThrow()

        assertEquals(1, listed.size)
        // The row that could not be read may be any of the stored sessions: none is taken for deleted.
        val stored = repository.cachedList("s1")!!
        assertEquals(41, stored.size)
        assertEquals(listed.single().id, stored.first().id)

        // The same answer with every row read is the whole list, and replaces the stored one.
        server.enqueue(MockResponse().setBody(JsonObject(mapOf("data" to JsonArray(listOf(row)), "cursor" to JsonObject(emptyMap()))).toString()))
        repository.list().getOrThrow()
        assertEquals(1, repository.cachedList("s1")!!.size)
    }

    @Test
    fun `a session that moved is no longer in the stored list of the folder it left`() = runBlocking {
        val repository = cachingRepository()
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))
        val loaded = repository.list().getOrThrow().single()
        server.enqueue(MockResponse().setBody(fixture("session_list.json")))
        repository.list(directory = "/home/user/project").getOrThrow()
        assertEquals(listOf(loaded.id), repository.cachedList("s1", "/home/user/project")?.map { it.id })

        // Moved to a worktree, as its event tells.
        projection.onEvent("s1", ServerEvent.SessionChanged(loaded.id, relocation = ServerEvent.SessionLocation("/home/user/worktree", "p2")))

        // At once, before anything is written: the list of the folder it left does not show it.
        assertEquals(emptyList<String>(), repository.cachedList("s1", "/home/user/project")?.map { it.id })
        assertEquals("/home/user/worktree", repository.cachedList("s1")?.single()?.directory)
        writer.flush()
        // On the device too: after a restart, offline, it is still not there.
        assertEquals(emptyList<String>(), store.lists.getValue("s1" to SessionStore.key("/home/user/project")))
        assertEquals(listOf(loaded.id), store.lists.getValue("s1" to SessionStore.key(null)))
        // Rows a screen still shows for the old folder are not stored under it either.
        repository.cacheList("s1", "/home/user/project", listOf(loaded))
        assertEquals(emptyList<String>(), store.lists.getValue("s1" to SessionStore.key("/home/user/project")))
    }
}
