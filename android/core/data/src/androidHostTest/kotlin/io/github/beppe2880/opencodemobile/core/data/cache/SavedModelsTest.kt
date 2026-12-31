package io.github.beppe2880.opencodemobile.core.data.cache

import androidx.room.Room
import io.github.beppe2880.opencodemobile.core.data.FakeServerStore
import io.github.beppe2880.opencodemobile.core.data.TestGraph
import io.github.beppe2880.opencodemobile.core.data.baseUrl
import io.github.beppe2880.opencodemobile.core.data.catalog.RemoteCatalogRepository
import io.github.beppe2880.opencodemobile.core.data.profile
import io.github.beppe2880.opencodemobile.core.data.server.StoredServerRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The model lists saved on the device, from the server's answer to the Room table and back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SavedModelsTest {

    private val server = MockWebServer()
    private lateinit var db: CacheDatabase
    private lateinit var graph: TestGraph
    private var now = 1L
    private var models: () -> MockResponse = { json(fixture()) }
    private var providers: () -> MockResponse = { json(PROVIDERS) }

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), CacheDatabase::class.java).build()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.requestUrl?.encodedPath) {
                "/api/model" -> models()
                "/api/provider" -> providers()
                else -> MockResponse().setResponseCode(404)
            }
        }
        server.start()
        graph = TestGraph(
            FakeServerStore(StoredServers(listOf(profile("s1", server.baseUrl()), profile("s2", server.baseUrl())), activeId = "s1")),
        )
    }

    @After
    fun tearDown() {
        db.close()
        server.shutdown()
    }

    private fun lists(keep: Int = 20) = RoomListCache({ db.lists() }, keep) { now++ }

    /** A repository without anything in memory, as after a restart of the app. */
    private fun restarted() = RemoteCatalogRepository(graph.clients, lists())

    @Test
    fun `after a restart the last models show without asking the server and offline`() = runBlocking {
        val shown = restarted().models("/repo").getOrThrow()
        val asked = server.requestCount

        val catalog = restarted()
        assertTrue(shown.isNotEmpty())
        assertEquals(shown, catalog.savedModels("/repo"))
        assertEquals(asked, server.requestCount)

        server.shutdown()
        assertTrue(catalog.models("/repo").isFailure)
        assertEquals(shown, catalog.savedModels("/repo"))
    }

    @Test
    fun `an error or an empty answer keeps the saved models`() = runBlocking {
        val shown = restarted().models("/repo").getOrThrow()

        models = { MockResponse().setResponseCode(500) }
        assertTrue(restarted().models("/repo").isFailure)
        assertEquals(shown, restarted().savedModels("/repo"))

        models = { json(EMPTY) }
        assertTrue(restarted().models("/repo").getOrThrow().isEmpty())
        assertEquals(shown, restarted().savedModels("/repo"))
    }

    @Test
    fun `a model gone from the server leaves the saved models`() = runBlocking {
        models = { json(list("old", "kept")) }
        restarted().models("/repo").getOrThrow()
        models = { json(list("kept")) }
        restarted().models("/repo").getOrThrow()

        assertEquals(listOf("kept"), restarted().savedModels("/repo").map { it.ref.id })
    }

    @Test
    fun `each server and folder has its own saved models`() = runBlocking {
        models = { json(list("one")) }
        restarted().models("/repo").getOrThrow()
        models = { json(list("two")) }
        restarted().models("/other").getOrThrow()

        assertEquals(listOf("one"), restarted().savedModels("/repo").map { it.ref.id })
        assertEquals(listOf("two"), restarted().savedModels("/other").map { it.ref.id })
        assertTrue(restarted().savedModels("/new").isEmpty())

        graph.servers.activate("s2")
        assertTrue(restarted().savedModels("/repo").isEmpty())
    }

    @Test
    fun `an answer that arrives after a provider changed is not saved over newer models`() = runBlocking {
        val catalog = restarted()
        models = {
            catalog.invalidateModels("s1")
            json(list("before"))
        }
        catalog.models("/repo").getOrThrow()

        assertTrue(catalog.savedModels("/repo").isEmpty())
    }

    @Test
    fun `provider names saved before are kept when they cannot be read`() = runBlocking {
        restarted().models("/repo").getOrThrow()
        providers = { MockResponse().setResponseCode(500) }

        assertEquals("Anthropic", restarted().models("/repo").getOrThrow().first().providerName)
    }

    @Test
    fun `no provider setting or key is saved`() = runBlocking {
        restarted().models("/repo").getOrThrow()

        val saved = requireNotNull(db.lists().read("s1", ListCache.modelsKey("/repo")))
        assertTrue("Anthropic" in saved)
        for (secret in listOf("not-a-real-key", "apiKey", "settings", "headers", "package")) assertFalse(secret, secret in saved)
    }

    @Test
    fun `removing a server removes its saved models`() = runBlocking {
        restarted().models("/repo").getOrThrow()
        val servers = StoredServerRepository(
            FakeServerStore(StoredServers(listOf(profile("s1", server.baseUrl())), activeId = "s1")),
            graph.factory,
            // As the data module wires it.
            onRemoved = { lists().clearServer(it) },
        )

        servers.remove("s1")

        assertNull(db.lists().read("s1", ListCache.modelsKey("/repo")))
    }

    @Test
    fun `an answer for a server removed meanwhile is not saved`() = runBlocking {
        models = {
            runBlocking { graph.servers.remove("s1") }
            json(list("late"))
        }
        restarted().models("/repo")

        assertNull(db.lists().read("s1", ListCache.modelsKey("/repo")))
    }

    @Test
    fun `models of many folders are bounded and never drop the projects`() = runBlocking {
        val lists = lists(keep = 2)
        lists.write("s1", ListCache.PROJECTS_KEY, "[]")
        for (folder in listOf("/a", "/b", "/c")) lists.write("s1", ListCache.modelsKey(folder), "[]")

        assertEquals("[]", lists.read("s1", ListCache.PROJECTS_KEY))
        assertNull(lists.read("s1", ListCache.modelsKey("/a")))
        assertEquals("[]", lists.read("s1", ListCache.modelsKey("/b")))
        assertEquals("[]", lists.read("s1", ListCache.modelsKey("/c")))
    }

    @Test
    fun `saved models that cannot be read count as none`() = runBlocking {
        lists().write("s1", ListCache.modelsKey("/repo"), "{not a list")

        assertTrue(restarted().savedModels("/repo").isEmpty())
    }

    private fun fixture() = requireNotNull(javaClass.classLoader?.getResource("model_list.json")).readText()

    /** The first model of the fixture under each of [ids]. */
    private fun list(vararg ids: String): String {
        val root = Json.parseToJsonElement(fixture()) as JsonObject
        val first = (root.getValue("data") as JsonArray)
            .first { (it as JsonObject)["enabled"]?.toString() != "false" } as JsonObject
        val data = ids.map { JsonObject(first + ("id" to JsonPrimitive(it))) }
        return JsonObject(root + ("data" to JsonArray(data))).toString()
    }

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    private companion object {
        const val EMPTY = """{"location":{"directory":"/repo"},"data":[]}"""
        const val PROVIDERS = """{"location":{"directory":"/repo"},"data":[{"id":"anthropic","integrationID":"anthropic","name":"Anthropic",""" +
            """"activation":"enabled","package":"@opencode/ai/providers/anthropic","settings":{"apiKey":"not-a-real-key"}}]}"""
    }
}
