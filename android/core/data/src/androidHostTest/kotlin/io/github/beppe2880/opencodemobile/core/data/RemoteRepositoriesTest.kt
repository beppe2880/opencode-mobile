package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.cache.CachedEntry
import io.github.beppe2880.opencodemobile.core.data.cache.CachedTranscript
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryMessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.testMediaCache
import io.github.beppe2880.opencodemobile.core.data.catalog.RemoteCatalogRepository
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServerRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.FolderListing
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.ShellOutput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RemoteRepositoriesTest {

    private val server = MockWebServer()
    private lateinit var graph: TestGraph

    @Before
    fun setUp() {
        server.start()
        graph = TestGraph.activeOn(server)
    }

    @After
    fun tearDown() = server.shutdown()

    private fun fixture(name: String) = requireNotNull(javaClass.classLoader?.getResource(name)).readText()

    private fun userMessage(index: Int) =
        """{"id":"msg_$index","time":{"created":$index},"type":"user","text":"prompt $index"}"""

    private fun idleMessage(index: Int, outcome: String = "succeeded") =
        """{"id":"msg_$index","time":{"created":$index},"type":"idle","outcome":"$outcome"}"""

    private fun sessionJson(id: String, updated: Long) =
        """{"id":"$id","projectID":"p","cost":0,""" +
            """"tokens":{"input":0,"output":0,"reasoning":0,"cache":{"read":0,"write":0}},""" +
            """"time":{"created":1,"updated":$updated},"location":{"directory":"/repo"}}"""

    @Test
    fun `archiving support comes from the server version`() = runBlocking {
        val sessions = RemoteSessionRepository(graph.clients)
        server.enqueue(json("""{"version":"2.1.0","pid":1,"urls":[],"paths":{"tmp":"/tmp"}}"""))
        server.enqueue(json("""{"version":"2.0.27","pid":1,"urls":[],"paths":{"tmp":"/tmp"}}"""))

        assertTrue(sessions.archiveSupported())
        assertFalse(sessions.archiveSupported())
        assertEquals("/api/info", server.takeRequest().path)
        assertEquals("/api/info", server.takeRequest().path)
    }

    @Test
    fun `the server temp folder comes with the archive check and is read once`() = runBlocking {
        val sessions = RemoteSessionRepository(graph.clients)
        server.enqueue(json("""{"version":"2.1.0","pid":1,"urls":[],"paths":{"tmp":"/var/folders/xy/T/opencode"}}"""))

        assertTrue(sessions.archiveSupported())
        assertEquals("/var/folders/xy/T/opencode", sessions.temporaryDirectory())
        assertEquals("/var/folders/xy/T/opencode", sessions.temporaryDirectory())
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a date range keeps reading older pages until the cutoff`() = runBlocking {
        val sessions = RemoteSessionRepository(graph.clients)
        server.enqueue(
            json(
                """{"data":[${sessionJson("ses_1", 100)},${sessionJson("ses_2", 90)}],""" +
                    """"cursor":{"previous":null,"next":"c2"}}""",
            ),
        )
        server.enqueue(
            json(
                """{"data":[${sessionJson("ses_3", 80)},${sessionJson("ses_4", 50)}],""" +
                    """"cursor":{"previous":"c1","next":"c3"}}""",
            ),
        )

        val list = sessions.listUntil(limit = 500, archived = false, notBefore = 60).getOrThrow()

        assertEquals(listOf("ses_1", "ses_2", "ses_3", "ses_4"), list.map { it.id })
        val first = server.takeRequest()
        val second = server.takeRequest()
        assertEquals("200", first.requestUrl!!.queryParameter("limit"))
        assertNull(first.requestUrl!!.queryParameter("cursor"))
        assertEquals("c2", second.requestUrl!!.queryParameter("cursor"))
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `marking a session viewed posts the idle watermark`() = runBlocking {
        val sessions = RemoteSessionRepository(graph.clients)
        server.enqueue(MockResponse().setResponseCode(204))

        sessions.markViewed("ses_1", 1_791_910_789_786L).getOrThrow()

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/session/ses_1/view", request.path)
        val body = Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals(1_791_910_789_786.0, body.getValue("idle").jsonPrimitive.content.toDouble(), 0.0)
    }

    @Test
    fun `running shell mapping keeps owner and location and stop targets that shell`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(
            json(
                """
            {"data":[{"id":"sh_test","status":"running","command":"build","cwd":"/repo/sub",
            "shell":"sh","file":"/output","metadata":{"sessionID":"ses_1"},"time":{"started":1000}}]}
                """.trimIndent(),
            ),
        )
        val command = chat.runningShells("/repo").getOrThrow().single()
        assertEquals("ses_1", command.sessionId)
        assertEquals("/repo", command.directory)
        assertEquals(1000L, command.startedAt)
        assertEquals("/repo", server.takeRequest().requestUrl!!.queryParameter("location[directory]"))
        server.enqueue(MockResponse().setResponseCode(204))
        chat.stopShell(command.directory, command.id).getOrThrow()
        val stop = server.takeRequest()
        assertEquals("DELETE", stop.method)
        assertEquals("/api/shell/sh_test", stop.requestUrl!!.encodedPath)
        assertEquals("/repo", stop.requestUrl!!.queryParameter("location[directory]"))
    }

    @Test
    fun `a recorded running bash shell names its session and command`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(json(fixture("shell_running_list.json")))
        val command = chat.runningShells("/home/user/project").getOrThrow().single()
        assertEquals("sh_19846bb5a0016Hcm0TX7E0r087", command.id)
        assertEquals("ses_e67beca81ffe2jOx0y5gIe6nFA", command.sessionId)
        assertEquals("for i in \$(seq 1 30); do echo line \$i; sleep 1; done", command.command)
        assertEquals(1793556134746L, command.startedAt)
    }

    @Test
    fun `output tail seeks near end instead of downloading old output`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(json("""{"data":{"output":"a","cursor":1,"size":1000000,"truncated":true}}"""))
        server.enqueue(json("""{"data":{"output":"recent output","cursor":1000000,"size":1000000,"truncated":false}}"""))
        assertEquals("recent output", chat.shellTail("/repo", "sh_test").getOrThrow())
        assertEquals("1", server.takeRequest().requestUrl!!.queryParameter("limit"))
        val tail = server.takeRequest().requestUrl!!
        assertEquals("991808", tail.queryParameter("cursor"))
        assertEquals("8192", tail.queryParameter("limit"))
    }

    @Test
    fun `a new session loads its newest page first and older pages on demand`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        val newest = (254 downTo 205).joinToString(",") { userMessage(it) }
        val middle = (204 downTo 5).joinToString(",") { userMessage(it) }
        val oldest = listOf(
            userMessage(4),
            """{"id":"msg_sys","time":{"created":3},"type":"system","text":"ctx"}""",
            userMessage(2),
        ).joinToString(",")
        server.enqueue(session())
        server.enqueue(json("""{"data":[$newest],"cursor":{"next":"c1"}}"""))
        server.enqueue(json("""{"data":[$middle],"cursor":{"next":"c2"}}"""))
        server.enqueue(json("""{"data":[$oldest],"cursor":{"next":"c3"}}"""))

        val first = chat.messages("ses_1").getOrThrow()
        assertEquals("msg_205", first.first().id)
        assertEquals("msg_254", first.last().id)
        assertEquals("/api/session/ses_1", server.takeRequest().path)
        assertEquals("/api/session/ses_1/message?limit=50", server.takeRequest().path)

        val middlePage = chat.olderMessages("ses_1").getOrThrow()!!
        assertEquals(listOf("msg_5", "msg_204"), listOf(middlePage.first().id, middlePage.last().id))
        assertEquals("/api/session/ses_1/message?limit=200&cursor=c1", server.takeRequest().path)

        assertEquals(listOf("msg_2", "msg_4"), chat.olderMessages("ses_1").getOrThrow()!!.map { it.id })
        assertEquals("/api/session/ses_1/message?limit=200&cursor=c2", server.takeRequest().path)
        // The last page was short, so the history is complete.
        assertEquals(null, chat.olderMessages("ses_1").getOrThrow())
        assertEquals(4, server.requestCount)

        val cached = chat.cachedMessages("ses_1")
        assertEquals(252, cached.size)
        assertEquals(listOf("msg_2", "msg_254"), listOf(cached.first().id, cached.last().id))
        assertTrue(cached.all { it is Message.User })
    }

    @Test
    fun `history beyond the cache cap is still loaded but not stored`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache(), maxMessages = 150)
        server.enqueue(session())
        server.enqueue(page(*(250 downTo 201).map(::userMessage).toTypedArray(), next = "c1"))
        server.enqueue(page(*(200 downTo 1).map(::userMessage).toTypedArray(), next = "c2"))
        server.enqueue(page(userMessage(0), next = "c3"))

        chat.messages("ses_1").getOrThrow()
        // The whole page is shown even though only 100 entries fit in the cache.
        assertEquals(200, chat.olderMessages("ses_1").getOrThrow()!!.size)
        assertEquals(listOf("msg_0"), chat.olderMessages("ses_1").getOrThrow()!!.map { it.id })
        repeat(3) { server.takeRequest() }
        assertEquals("/api/session/ses_1/message?limit=200&cursor=c2", server.takeRequest().path)
        assertEquals(null, chat.olderMessages("ses_1").getOrThrow())
        assertEquals(4, server.requestCount)

        val cached = chat.cachedMessages("ses_1")
        assertEquals(150, cached.size)
        assertEquals("msg_101", cached.first().id)
    }

    @Test
    fun `older history is found again after a sync trimmed the cache`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache(), maxMessages = 3)
        server.enqueue(session(updated = 1))
        server.enqueue(page(userMessage(3), userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()
        // Two new messages push the oldest two out of the capped cache, and its cursor with them.
        server.enqueue(session(updated = 2))
        server.enqueue(page(userMessage(5), userMessage(4), userMessage(3), next = "c1"))
        assertEquals(listOf("msg_3", "msg_4", "msg_5"), chat.messages("ses_1").getOrThrow().map { it.id })
        assertEquals(null, cache.sessions["s1" to "ses_1"]?.olderCursor)
        repeat(4) { server.takeRequest() }

        server.enqueue(page(userMessage(5), userMessage(4), userMessage(3), userMessage(2), userMessage(1), next = "c2"))
        assertEquals(listOf("msg_1", "msg_2"), chat.olderMessages("ses_1").getOrThrow()!!.map { it.id })
        assertEquals("/api/session/ses_1/message?limit=200", server.takeRequest().path)
        // That page was short: the history is complete.
        assertEquals(null, chat.olderMessages("ses_1").getOrThrow())
        assertEquals(5, server.requestCount)
        assertEquals(listOf("msg_3", "msg_4", "msg_5"), chat.cachedMessages("ses_1").map { it.id })
    }

    @Test
    fun `undecodable messages are skipped without ending the history`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        val newest = (51 downTo 3).map(::userMessage) + """{"id":"msg_x","type":"from-the-future"}"""
        server.enqueue(session())
        server.enqueue(page(*newest.toTypedArray(), next = "c1"))
        server.enqueue(page(userMessage(2), userMessage(1)))

        assertEquals(49, chat.messages("ses_1").getOrThrow().size)
        // The page counted 50 entries, so older history is still requested.
        assertEquals(listOf("msg_1", "msg_2"), chat.olderMessages("ses_1").getOrThrow()!!.map { it.id })
    }

    @Test
    fun `prefetch stores the last messages of sessions not cached yet`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        cache.sessions["s1" to "ses_cached"] = CachedTranscript(listOf(CachedEntry("msg_1", userMessage(1))))
        server.enqueue(page(userMessage(9), userMessage(8), next = "c1"))

        chat.prefetch(listOf("ses_cached", "ses_new"), lastMessages = 2)

        assertEquals("/api/session/ses_new/message?limit=2", server.takeRequest().path)
        assertEquals(1, server.requestCount)
        assertEquals(listOf("msg_8", "msg_9"), chat.cachedMessages("ses_new").map { it.id })
        assertEquals("c1", cache.sessions["s1" to "ses_new"]?.olderCursor)
    }

    @Test
    fun `prefetch tops up sessions cached with fewer messages than asked`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        cache.sessions["s1" to "ses_short"] = CachedTranscript(listOf(CachedEntry("msg_8", userMessage(8))), olderCursor = "c0")
        server.enqueue(page(userMessage(9), userMessage(8), userMessage(7), next = "c1"))

        chat.prefetch(listOf("ses_short"), lastMessages = 3)

        assertEquals("/api/session/ses_short/message?limit=3", server.takeRequest().path)
        assertEquals(listOf("msg_7", "msg_8", "msg_9"), chat.cachedMessages("ses_short").map { it.id })
    }

    @Test
    fun `folder listings extract child names from server-relative paths and put dot folders last`() = runBlocking {
        server.enqueue(
            json(
                """{"location":{"directory":"/srv/opencode/project"},"data":[
                    {"path":"../../../home/u/Zoo/","type":"directory"},
                    {"path":"../../../home/u/.zsh/","type":"directory"},
                    {"path":"../../../home/u/alpha/","type":"directory"},
                    {"path":"../../../home/u/README.md","type":"file"},
                    {"path":"../../../home/u/.Cache/","type":"directory"},
                    {"path":"../../../home/u/Beta/","type":"directory"},
                    {"path":"/","type":"directory"},
                    {"path":"  ","type":"directory"}
                ]}
                """.trimIndent(),
            ),
        )

        val listing = RemoteCatalogRepository(graph.clients).listFolders("/home/u///").getOrThrow()

        assertEquals(FolderListing("/home/u", "/home", listOf("alpha", "Beta", "Zoo", ".Cache", ".zsh")), listing)
        val request = server.takeRequest().requestUrl!!
        assertEquals("/api/fs/list", request.encodedPath)
        assertEquals(setOf("path"), request.queryParameterNames)
        assertEquals("/home/u///", request.queryParameter("path"))
    }

    @Test
    fun `browsing an ancestor names its child from the resolved server relative path`() = runBlocking {
        server.enqueue(json("""{"location":{"directory":"/home/dev/bots"},"data":[{"path":"../","type":"directory"}]}"""))

        assertEquals(
            FolderListing("/home", "/", listOf("dev")),
            RemoteCatalogRepository(graph.clients).listFolders("/home").getOrThrow(),
        )
    }

    @Test
    fun `browsing the server parent names dot folders and the server folder itself`() = runBlocking {
        server.enqueue(
            json(
                """{"location":{"directory":"/home/dev/bots"},"data":[
                    {"path":"../.android/","type":"directory"},
                    {"path":"./","type":"directory"}
                ]}
                """.trimIndent(),
            ),
        )

        assertEquals(
            FolderListing("/home/dev", "/home", listOf("bots", ".android")),
            RemoteCatalogRepository(graph.clients).listFolders("/home/dev").getOrThrow(),
        )
    }

    @Test
    fun `root children resolve ancestor segments and never traverse above root`() = runBlocking {
        server.enqueue(
            json(
                """{"location":{"directory":"/home/dev/bots"},"data":[
                    {"path":"../../","type":"directory"},
                    {"path":"../../../boot/","type":"directory"},
                    {"path":"../../../.././../","type":"directory"}
                ]}
                """.trimIndent(),
            ),
        )

        assertEquals(
            FolderListing("/", null, listOf("boot", "home")),
            RemoteCatalogRepository(graph.clients).listFolders("/").getOrThrow(),
        )
    }

    @Test
    fun `empty entries name the server folder as a child but self entries are excluded`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        server.enqueue(json("""{"location":{"directory":"/home/dev/bots"},"data":[{"path":"","type":"directory"}]}"""))

        assertEquals(listOf("bots"), catalog.listFolders("/home/dev").getOrThrow().folders)

        server.enqueue(
            json(
                """{"location":{"directory":"/home/dev/bots"},"data":[
                    {"path":"./","type":"directory"},
                    {"path":"","type":"directory"},
                    {"path":"../bots//./","type":"directory"}
                ]}
                """.trimIndent(),
            ),
        )
        assertEquals(emptyList<String>(), catalog.listFolders("/home/dev/bots/").getOrThrow().folders)
    }

    @Test
    fun `folder entries without a response location keep the last segment rule`() = runBlocking {
        server.enqueue(
            json(
                """{"location":null,"data":[
                    {"path":"../.cache/","type":"directory"},
                    {"path":"../alpha/","type":"directory"},
                    {"path":"","type":"directory"}
                ]}
                """.trimIndent(),
            ),
        )

        assertEquals(
            FolderListing("/home", "/", listOf("alpha", ".cache")),
            RemoteCatalogRepository(graph.clients).listFolders("/home").getOrThrow(),
        )
    }

    @Test
    fun `a null folder path lists the server folder without a location`() = runBlocking {
        server.enqueue(json("""{"location":{"directory":"/srv/opencode/"},"data":[{"path":"src/","type":"directory"}]}"""))

        assertEquals(
            FolderListing("/srv/opencode", "/srv", listOf("src")),
            RemoteCatalogRepository(graph.clients).listFolders(null).getOrThrow(),
        )
        assertEquals("/api/fs/list", server.takeRequest().path)
    }

    @Test
    fun `root has no parent and a top level folder has root as its parent`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        repeat(2) { server.enqueue(json("""{"location":{"directory":"/srv/opencode"},"data":[]}""")) }

        assertEquals(FolderListing("/", null, emptyList()), catalog.listFolders("/").getOrThrow())
        assertEquals(FolderListing("/home", "/", emptyList()), catalog.listFolders("/home").getOrThrow())
        repeat(2) { assertEquals(setOf("path"), server.takeRequest().requestUrl!!.queryParameterNames) }
    }

    @Test
    fun `a windows server folder lists in windows style also with forward slashes`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        server.enqueue(json("""{"location":{"directory":"C:\\Users\\dev\\proj"},"data":[{"path":"src\\","type":"directory"}]}"""))
        server.enqueue(json("""{"location":{"directory":"C:/Users/dev/proj"},"data":[{"path":"src\\","type":"directory"}]}"""))

        repeat(2) {
            assertEquals(FolderListing("C:\\Users\\dev\\proj", "C:\\Users\\dev", listOf("src")), catalog.listFolders(null).getOrThrow())
        }
    }

    @Test
    fun `a windows drive root lists plain names from server relative entries`() = runBlocking {
        server.enqueue(
            json(
                """{"location":{"directory":"C:\\Users\\dev\\proj"},"data":[
                    {"path":"..\\..\\..\\Windows\\","type":"directory"},
                    {"path":"..\\..\\..\\src\\","type":"directory"},
                    {"path":"..\\..\\","type":"directory"},
                    {"path":"..\\..\\..\\..\\","type":"directory"},
                    {"path":"..\\..\\..\\pagefile.sys","type":"file"}
                ]}
                """.trimIndent(),
            ),
        )

        assertEquals(
            FolderListing("C:\\", null, listOf("src", "Users", "Windows")),
            RemoteCatalogRepository(graph.clients).listFolders("/").getOrThrow(),
        )
        assertEquals("/", server.takeRequest().requestUrl!!.queryParameter("path"))
    }

    @Test
    fun `a windows ancestor of the server folder names the server folder and its siblings`() = runBlocking {
        server.enqueue(
            json(
                """{"location":{"directory":"C:\\Users\\dev\\proj"},"data":[
                    {"path":"..\\src\\","type":"directory"},
                    {"path":".\\","type":"directory"},
                    {"path":"","type":"directory"}
                ]}
                """.trimIndent(),
            ),
        )

        assertEquals(
            FolderListing("C:\\Users\\dev", "C:\\Users", listOf("proj", "src")),
            RemoteCatalogRepository(graph.clients).listFolders("C:\\Users\\dev").getOrThrow(),
        )
    }

    @Test
    fun `a folder on another windows drive keeps absolute entries`() = runBlocking {
        server.enqueue(json("""{"location":{"directory":"C:\\Users\\dev\\proj"},"data":[{"path":"D:\\work\\src\\","type":"directory"}]}"""))

        assertEquals(
            FolderListing("D:\\work", "D:\\", listOf("src")),
            RemoteCatalogRepository(graph.clients).listFolders("D:\\work").getOrThrow(),
        )
    }

    @Test
    fun `a missing windows folder is a failure`() = runBlocking {
        server.enqueue(json("""{"_tag":"FileNotFoundError","path":"C:\\home"}""").setResponseCode(404))

        assertTrue(RemoteCatalogRepository(graph.clients).listFolders("/home").isFailure)
    }

    @Test
    fun `a missing folder is a failure`() = runBlocking {
        server.enqueue(json("""{"_tag":"FileNotFoundError","path":"/missing"}""").setResponseCode(404))

        assertTrue(RemoteCatalogRepository(graph.clients).listFolders("/missing").isFailure)
        assertEquals(setOf("path"), server.takeRequest().requestUrl!!.queryParameterNames)
    }

    @Test
    fun `the catalog is fetched once and reused until it expires`() = runBlocking {
        var now = 0L
        val catalog = RemoteCatalogRepository(graph.clients, clock = { now })
        repeat(2) { server.enqueue(json("""{"location":{"directory":"/p"},"data":[{"name":"review"}]}""")) }

        catalog.commands("/p")
        catalog.commands("/p")
        assertEquals(1, server.requestCount)

        now += 6 * 60_000L
        assertEquals(listOf("review"), catalog.commands("/p").getOrThrow().map { it.name })
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `the configured model is read from the last config document that sets one and cached`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        server.enqueue(
            json(
                """[{"type":"document","path":"/g/opencode.json","info":{"model":"openai/gpt-5","theme":"x"}},""" +
                    """{"type":"document","path":"/p/opencode.json",""" +
                    """"info":{"model":{"providerID":"anthropic","model":"claude-haiku-4-5","variant":"high"}}},""" +
                    """{"type":"document","path":"/p/.opencode/opencode.json","info":{"agent":{}}},""" +
                    """{"type":"directory","path":"/p/.opencode"}]""",
            ),
        )
        assertEquals(ModelRef("claude-haiku-4-5", "anthropic", "high"), catalog.configuredModel("/p").getOrThrow())
        assertEquals(ModelRef("claude-haiku-4-5", "anthropic", "high"), catalog.configuredModel("/p").getOrThrow())
        assertEquals(1, server.requestCount)
        assertEquals("/api/config?location%5Bdirectory%5D=%2Fp", server.takeRequest().path)

        server.enqueue(json("""[{"type":"document","path":"/g/opencode.json","info":{"model":"openai/gpt-5#low"}}]"""))
        assertEquals(ModelRef("gpt-5", "openai", "low"), catalog.configuredModel("/q").getOrThrow())
        server.enqueue(json("""[{"type":"document","path":"/g/opencode.json","info":{}},{"type":"directory","path":"/g"}]"""))
        assertEquals(null, catalog.configuredModel("/r").getOrThrow())
        server.enqueue(MockResponse().setResponseCode(500))
        assertTrue(catalog.configuredModel("/s").isFailure)
    }

    private fun assistant(id: String, created: Int, completed: Int?) =
        """{"id":"$id","time":{"created":$created${completed?.let { ",\"completed\":$it" }.orEmpty()}},"type":"assistant",""" +
            """"agent":"build","model":{"id":"m","providerID":"p"},"content":[]}"""

    private fun session(id: String = "ses_1", updated: Long = 1) = json("""{"data":${sessionJson(id, updated)}}""")

    private fun page(vararg newestFirst: String, next: String? = null) =
        json("""{"data":[${newestFirst.joinToString(",")}],"cursor":{${next?.let { "\"next\":\"$it\"" }.orEmpty()}}}""")

    @Test
    fun `a synced transcript is cached and later syncs fetch only newer messages`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        server.enqueue(session(updated = 1))
        server.enqueue(page(userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()
        repeat(2) { server.takeRequest() }

        assertEquals(listOf("msg_1", "msg_2"), chat.cachedMessages("ses_1").map { it.id })

        // The newest page holds two new messages, then the last cached one: paging stops there.
        server.enqueue(session(updated = 2))
        server.enqueue(page(userMessage(4), userMessage(3), userMessage(2), userMessage(1), next = "c1"))
        val synced = chat.messages("ses_1").getOrThrow()

        assertEquals(listOf("msg_1", "msg_2", "msg_3", "msg_4"), synced.map { it.id })
        server.takeRequest()
        assertEquals("/api/session/ses_1/message?limit=50", server.takeRequest().path)
        assertEquals(4, server.requestCount)
        assertEquals(synced, chat.cachedMessages("ses_1"))
    }

    @Test
    fun `an unchanged idle session is shown from the cache without reading the server`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(session(updated = 1))
        server.enqueue(page(idleMessage(3), userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()
        repeat(2) { server.takeRequest() }

        val cached = chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow()

        assertEquals(listOf("msg_1", "msg_2", "msg_3"), cached.map { it.id })
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `a running session is fetched even when its record did not move`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(session(updated = 1))
        server.enqueue(page(idleMessage(3), userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()
        repeat(2) { server.takeRequest() }

        server.enqueue(page(idleMessage(3), userMessage(2), userMessage(1)))
        chat.messages("ses_1", updatedAt = 1, running = true).getOrThrow()

        assertEquals("/api/session/ses_1/message?limit=50", server.takeRequest().path)
    }

    @Test
    fun `an idle message written after the fetch is fetched on the next open`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        // The fetch lands in the window: the step is complete and time.updated is final,
        // but the server has not written the idle message yet.
        server.enqueue(session(updated = 5))
        server.enqueue(page(assistant("msg_2", 2, completed = 4), userMessage(1)))
        chat.messages("ses_1").getOrThrow()
        repeat(2) { server.takeRequest() }

        // The server now also has the idle message, with the same time.updated.
        server.enqueue(page(idleMessage(3), assistant("msg_2", 2, completed = 4), userMessage(1)))
        val reopened = chat.messages("ses_1", updatedAt = 5, running = false).getOrThrow()

        assertTrue(reopened.any { it is Message.Idle })
    }

    @Test
    fun `a sync without the running state fetches even when the cache is current`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(session(updated = 1))
        server.enqueue(page(idleMessage(3), userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()

        server.enqueue(session(updated = 1))
        server.enqueue(page(idleMessage(3), userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()

        repeat(3) { server.takeRequest() }
        assertEquals("/api/session/ses_1/message?limit=50", server.takeRequest().path)
        assertEquals(4, server.requestCount)
    }

    @Test
    fun `a session without a cache reads only its newest page`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(page(idleMessage(3), userMessage(2), userMessage(1)))

        chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow()

        assertEquals("/api/session/ses_1/message?limit=50", server.takeRequest().path)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a session that changed fetches the page even when its size did not`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(session(updated = 1))
        server.enqueue(page(userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()

        server.enqueue(session(updated = 5))
        server.enqueue(page(userMessage(3), userMessage(2), userMessage(1)))
        val synced = chat.messages("ses_1").getOrThrow()

        assertEquals(listOf("msg_1", "msg_2", "msg_3"), synced.map { it.id })
    }

    @Test
    fun `a running step is fetched again until it completes`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        server.enqueue(session(updated = 1))
        server.enqueue(page(assistant("msg_2", 2, completed = null), userMessage(1)))
        chat.messages("ses_1").getOrThrow()

        server.enqueue(session(updated = 2))
        server.enqueue(page(assistant("msg_2", 2, completed = 9), userMessage(1)))
        val synced = chat.messages("ses_1").getOrThrow()

        assertEquals(9L, (synced.last() as Message.Assistant).completedAt)
        assertEquals(9L, (chat.cachedMessages("ses_1").last() as Message.Assistant).completedAt)
    }

    @Test
    fun `history is fetched again when the cached anchor is gone or unreadable`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        server.enqueue(session(updated = 1))
        server.enqueue(page(userMessage(2), userMessage(1)))
        chat.messages("ses_1").getOrThrow()

        // The server no longer returns msg_2 (e.g. reverted): the cache is replaced.
        server.enqueue(session(updated = 2))
        server.enqueue(page(userMessage(5), userMessage(1)))
        assertEquals(listOf("msg_1", "msg_5"), chat.messages("ses_1").getOrThrow().map { it.id })

        cache.sessions["s1" to "ses_1"] = CachedTranscript(listOf(CachedEntry("msg_1", "{not json")))
        assertTrue(chat.cachedMessages("ses_1").isEmpty())
        server.enqueue(session(updated = 3))
        server.enqueue(page(userMessage(6)))
        assertEquals(listOf("msg_6"), chat.messages("ses_1").getOrThrow().map { it.id })
    }

    @Test
    fun `after a revert paging stops at an older cached message`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        cache.sessions["s1" to "ses_1"] = CachedTranscript((1..60).map { CachedEntry("msg_$it", userMessage(it)) }, olderCursor = "c0")
        // msg_59 and msg_60 were reverted and a new prompt sent: the newest page is full and its
        // next page would walk the whole history again.
        server.enqueue(session())
        server.enqueue(page(*(listOf(61) + (58 downTo 10)).map(::userMessage).toTypedArray(), next = "c1"))
        server.enqueue(page(*(9 downTo 1).map(::userMessage).toTypedArray()))

        val synced = chat.messages("ses_1").getOrThrow()

        assertEquals(((1..58) + 61).map { "msg_$it" }, synced.map { it.id })
        assertEquals(2, server.requestCount)
        assertEquals(synced, chat.cachedMessages("ses_1"))
        assertEquals("c0", cache.sessions["s1" to "ses_1"]?.olderCursor)
    }

    /** Pages by cursor; the page of [held] waits for [release] once [reached] counted its request. */
    private fun pagesByCursor(
        pages: Map<String?, MockResponse>,
        held: String,
        reached: CountDownLatch,
        release: CountDownLatch,
    ) = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse {
            val cursor = request.requestUrl!!.queryParameter("cursor")
            if (cursor == held) {
                reached.countDown()
                release.await(5, TimeUnit.SECONDS)
            }
            return pages[cursor] ?: MockResponse().setResponseCode(404)
        }
    }

    @Test
    fun `an older page is fetched and stored while a long sync catches up`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        cache.sessions["s1" to "ses_1"] = CachedTranscript((300..301).map { CachedEntry("msg_$it", userMessage(it)) }, olderCursor = "c_old")
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        server.dispatcher = pagesByCursor(
            mapOf(
                null to page(*(500 downTo 451).map(::userMessage).toTypedArray(), next = "n1"),
                "n1" to page(*(450 downTo 290).map(::userMessage).toTypedArray(), next = "n2"),
                "c_old" to page(*(299 downTo 100).map(::userMessage).toTypedArray(), next = "c_older"),
            ),
            held = "n1",
            reached = reached,
            release = release,
        )

        val sync = async(Dispatchers.IO) { chat.messages("ses_1").getOrThrow() }
        assertTrue(withContext(Dispatchers.IO) { reached.await(5, TimeUnit.SECONDS) })
        // The sync waits for its second page; the older page does not wait for the sync.
        val older = withTimeout(5_000) { chat.olderMessages("ses_1").getOrThrow()!! }
        assertEquals((100..299).map { "msg_$it" }, older.map { it.id })
        release.countDown()

        val synced = sync.await()
        assertEquals((100..500).map { "msg_$it" }, synced.map { it.id })
        assertEquals(synced.map { it.id }, chat.cachedMessages("ses_1").map { it.id })
        // The sync kept the cursor the older page stored, not the one it read first.
        assertEquals("c_older", cache.sessions["s1" to "ses_1"]?.olderCursor)
    }

    @Test
    fun `an older page that a restarting sync overtook is shown but not stored`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache(), maxMessages = 60)
        cache.sessions["s1" to "ses_1"] = CachedTranscript((30..31).map { CachedEntry("msg_$it", userMessage(it)) }, olderCursor = "c_old")
        val reached = CountDownLatch(1)
        val release = CountDownLatch(1)
        server.dispatcher = pagesByCursor(
            mapOf(
                null to page(*(500 downTo 451).map(::userMessage).toTypedArray(), next = "n1"),
                "n1" to page(*(450 downTo 251).map(::userMessage).toTypedArray(), next = "n2"),
                "c_old" to page(*(29 downTo 0).map(::userMessage).toTypedArray(), next = "c_older"),
            ),
            held = "c_old",
            reached = reached,
            release = release,
        )

        val older = async(Dispatchers.IO) { chat.olderMessages("ses_1").getOrThrow()!! }
        assertTrue(withContext(Dispatchers.IO) { reached.await(5, TimeUnit.SECONDS) })
        // No cached message within the cap: the cache starts over from the newest pages.
        val synced = withTimeout(5_000) { chat.messages("ses_1").getOrThrow() }
        assertEquals((251..500).map { "msg_$it" }, synced.map { it.id })
        release.countDown()

        assertEquals((0..29).map { "msg_$it" }, older.await().map { it.id })
        assertEquals(synced.map { it.id }, chat.cachedMessages("ses_1").map { it.id })
        assertEquals("n2", cache.sessions["s1" to "ses_1"]?.olderCursor)
    }

    @Test
    fun `removing a server forgets its cached transcripts`() = runBlocking {
        val cache = InMemoryMessageCache()
        cache.sessions["s1" to "ses_1"] = CachedTranscript(listOf(CachedEntry("msg_1", userMessage(1))))
        val servers = StoredServerRepository(
            FakeServerStore(StoredServers(listOf(profile("s1", server.baseUrl())), activeId = "s1")),
            graph.factory,
            onRemoved = cache::clearServer,
        )

        servers.remove("s1")

        assertTrue(cache.sessions.isEmpty())
    }

    @Test
    fun `prompt, switches and permission replies send the documented bodies`() = runBlocking {
        repeat(4) { server.enqueue(MockResponse().setResponseCode(204)) }
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())

        chat.prompt("ses_1", "hi", PromptDelivery.Queue).getOrThrow()
        chat.switchAgent("ses_1", "plan").getOrThrow()
        chat.switchModel("ses_1", ModelRef("m", "p", "high")).getOrThrow()
        chat.replyPermission("ses_1", "per_1", PermissionDecision.Always).getOrThrow()

        val prompt = server.takeRequest()
        assertEquals("/api/session/ses_1/prompt", prompt.path)
        assertEquals("""{"text":"hi","delivery":"queue"}""", prompt.body.readUtf8())
        assertEquals("""{"agent":"plan"}""", server.takeRequest().body.readUtf8())
        assertEquals("""{"model":{"id":"m","providerID":"p","variant":"high"}}""", server.takeRequest().body.readUtf8())
        val reply = server.takeRequest()
        assertEquals("/api/session/ses_1/permission/per_1/reply", reply.path)
        assertEquals("""{"decision":"always"}""", reply.body.readUtf8())
    }

    @Test
    fun `sessions list asks for root sessions newest first`() = runBlocking {
        server.enqueue(json(fixture("session_list.json")))
        server.enqueue(json("""{"data":{"ses_a":{"type":"running"}}}"""))

        val repository = RemoteSessionRepository(graph.clients)
        val sessions = repository.list(search = " probe ").getOrThrow()

        assertEquals("event probe", sessions.single().title)
        assertEquals("/api/session?limit=100&order=desc&search=probe&parentID=null", server.takeRequest().path)
        assertEquals(setOf("ses_a"), repository.active().getOrThrow())
    }

    @Test
    fun `shell output is read from the cursor in the session directory`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"location":{"directory":"/repo"},"data":{"output":"line 2\n","cursor":14,"size":14,"truncated":false}}""",
            ),
        )

        val page = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache()).shellOutput("/repo", "sh_1", 7).getOrThrow()

        assertEquals(ShellOutput("line 2\n", 14), page)
        assertEquals("/api/shell/sh_1/output?location%5Bdirectory%5D=%2Frepo&cursor=7", server.takeRequest().path)
    }

    @Test
    fun `message images keep their position when an image has no payload`() = runBlocking {
        server.enqueue(
            json(
                """
                {"data":{"id":"msg_i","time":{"created":1},"type":"user","text":"look","files":[
                  {"name":"a.png","mime":"image/png","data":"","source":{"type":"uri","uri":"file:///tmp/a.png"}},
                  {"name":"b.png","mime":"image/png","data":"QUJD","source":{"type":"inline"}}
                ]}}
                """.trimIndent(),
            ),
        )

        val images = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache()).messageImages("ses_1", "msg_i").getOrThrow()

        assertEquals(listOf(null, "data:image/png;base64,QUJD"), images)
    }

    @Test
    fun `tool files come back inline, read by path or as null`() = runBlocking {
        server.enqueue(
            json(
                """
                {"data":{"id":"msg_a","time":{"created":1,"completed":3},"type":"assistant","agent":"build",
                  "model":{"id":"m","providerID":"p"},
                  "content":[{"type":"tool","id":"call_1","name":"read","time":{"created":1,"completed":2},
                    "state":{"status":"completed","input":{},"content":[
                      {"type":"text","text":"Image read successfully"},
                      {"type":"file","uri":"data:image/png;base64,QUJD","mime":"image/png","name":"a.png"},
                      {"type":"file","uri":"file:///repo/shots/b.png","mime":"image/png"},
                      {"type":"file","uri":"data:application/pdf;base64,QUJD","mime":"application/pdf","name":"c.pdf"},
                      {"type":"file","uri":"https://example.com/d.png","mime":"image/png"}
                    ]}}]}}
                """.trimIndent(),
            ),
        )
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody("XYZ"))

        val files = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache()).toolFileData("ses_1", "/repo", "msg_a", "call_1").getOrThrow()

        // Inline content is returned whatever its type; a web URL is not ours to load.
        assertEquals(listOf("data:image/png;base64,QUJD", "data:image/png;base64,WFla", "data:application/pdf;base64,QUJD", null), files)
        server.takeRequest()
        assertEquals("/api/fs/read/shots/b.png?location%5Bdirectory%5D=%2Frepo", server.takeRequest().path)
    }

    @Test
    fun `rename and delete keep the session cache in sync`() = runBlocking {
        server.enqueue(json(fixture("session_get.json")))
        val repository = RemoteSessionRepository(graph.clients)
        val session = repository.get("ses_ec9cb5c70ffe3M22jWcPWdSAIF").getOrThrow()
        assertEquals(session.title, repository.cached(session.id)?.title)

        server.enqueue(MockResponse().setResponseCode(200))
        repository.rename(session.id, "Renamed").getOrThrow()
        assertEquals("Renamed", repository.cached(session.id)?.title)

        server.enqueue(MockResponse().setResponseCode(204))
        repository.delete(session.id).getOrThrow()
        assertNull(repository.cached(session.id))
    }

    @Test
    fun `create sends location, agent and model`() = runBlocking {
        server.enqueue(json(fixture("session_get.json")))

        val session = RemoteSessionRepository(graph.clients)
            .create("/tmp/x", agent = "build", model = ModelRef("claude-haiku-5-5", "anthropic"))
            .getOrThrow()

        assertEquals("ses_ec9cb5c70ffe3M22jWcPWdSAIF", session.id)
        assertEquals(
            """{"agent":"build","model":{"id":"claude-haiku-5-5","providerID":"anthropic"},"location":{"directory":"/tmp/x"}}""",
            server.takeRequest().body.readUtf8(),
        )
    }

    /** Answers catalog requests by path because models and providers load concurrently. */
    private fun catalogDispatcher(providers: MockResponse) = object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse = when (request.requestUrl?.encodedPath) {
            "/api/model" -> json(fixture("model_list.json"))
            "/api/provider" -> providers
            "/api/agent" -> json(fixture("agent_list.json"))
            else -> MockResponse().setResponseCode(404)
        }
    }

    @Test
    fun `catalog keeps enabled models newest first and scopes by directory`() = runBlocking {
        server.dispatcher = catalogDispatcher(
            json(
                """{"location":{"directory":"/tmp/x"},"data":[{"id":"anthropic","integrationID":"anthropic","name":"Anthropic",""" +
                    """"activation":"enabled","package":"@opencode/ai/providers/anthropic","settings":{"apiKey":"not-a-real-key"}}]}""",
            ),
        )
        val catalog = RemoteCatalogRepository(graph.clients)

        val models = catalog.models("/tmp/x").getOrThrow()
        val agents = catalog.agents(null).getOrThrow()

        assertEquals("claude-haiku-5-5", models.first().ref.id)
        assertEquals("Anthropic", models.first().providerName)
        assertEquals(models.sortedByDescending { it.releasedAt }, models)
        val paths = List(server.requestCount) { server.takeRequest().path }
        assertTrue("/api/model?location%5Bdirectory%5D=%2Ftmp%2Fx" in paths)
        assertTrue("/api/provider?location%5Bdirectory%5D=%2Ftmp%2Fx" in paths)
        assertEquals("build", agents.first().id)
    }

    @Test
    fun `models keep provider ids when provider names cannot be loaded`() = runBlocking {
        server.dispatcher = catalogDispatcher(MockResponse().setResponseCode(500))

        val models = RemoteCatalogRepository(graph.clients).models(null).getOrThrow()

        assertEquals("anthropic", models.first().providerName)
    }

    @Test
    fun `connecting a provider invalidates model caches in all folders of that server`() = runBlocking {
        server.dispatcher = catalogDispatcher(json("""{"location":{"directory":"/tmp/x"},"data":[]}"""))
        val catalog = RemoteCatalogRepository(graph.clients)
        catalog.models("/tmp/x").getOrThrow()
        catalog.models("/tmp/y").getOrThrow()
        assertEquals(4, server.requestCount)
        catalog.models("/tmp/x").getOrThrow()
        assertEquals(4, server.requestCount)
        catalog.invalidateModels("other-server")
        catalog.models("/tmp/x").getOrThrow()
        assertEquals(4, server.requestCount)
        catalog.invalidateModels("s1")
        catalog.models("/tmp/x").getOrThrow()
        catalog.models("/tmp/y").getOrThrow()
        assertEquals(8, server.requestCount)
    }

    @Test
    fun `no active server fails with Unauthorized`() = runBlocking {
        val empty = TestGraph(FakeServerStore(StoredServers()))

        assertTrue(RemoteSessionRepository(empty.clients).list().exceptionOrNull() is OpenCodeError.Unauthorized)
    }

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)
}
