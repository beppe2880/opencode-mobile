package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.cache.CachedEntry
import io.github.beppe2880.opencodemobile.core.data.cache.CachedTranscript
import io.github.beppe2880.opencodemobile.core.data.cache.FolderListingCache
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryMessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.MessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.testMediaCache
import io.github.beppe2880.opencodemobile.core.data.catalog.RemoteCatalogRepository
import io.github.beppe2880.opencodemobile.core.data.chat.OpenTranscript
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.data.files.RemoteFileRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServerRepository
import io.github.beppe2880.opencodemobile.core.data.server.StoredServers
import io.github.beppe2880.opencodemobile.core.data.session.RemoteSessionRepository
import io.github.beppe2880.opencodemobile.core.domain.FileMatches
import io.github.beppe2880.opencodemobile.core.domain.FolderListing
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PermissionDecision
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.SavedListing
import io.github.beppe2880.opencodemobile.core.domain.ShellOutput
import io.github.beppe2880.opencodemobile.core.domain.WorkspaceEntry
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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RemoteRepositoriesTest {

    /** Real sockets: without it a lost request waits for ever. */
    @get:Rule
    val timeout: Timeout = Timeout.seconds(20)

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
    fun `the prompt index reads only prompts, newest page first, without storing them`() = runBlocking {
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), testMediaCache())
        server.enqueue(page(*(250 downTo 51).map(::userMessage).toTypedArray(), next = "c1"))
        server.enqueue(page(userMessage(50), userMessage(10), next = "c2"))

        val newest = chat.promptPage("ses_1", null).getOrThrow()
        assertEquals(listOf("msg_51", "msg_250"), listOf(newest.prompts.first().id, newest.prompts.last().id))
        assertEquals("prompt 250", newest.prompts.last().text)
        assertEquals("c1", newest.next)
        val first = server.takeRequest().requestUrl!!
        assertEquals("user", first.queryParameter("type"))
        assertEquals("200", first.queryParameter("limit"))
        assertEquals(null, first.queryParameter("cursor"))

        val oldest = chat.promptPage("ses_1", "c1").getOrThrow()
        assertEquals(listOf("msg_10", "msg_50"), oldest.prompts.map { it.id })
        // A short page starts the session.
        assertEquals(null, oldest.next)
        val second = server.takeRequest().requestUrl!!
        assertEquals("c1", second.queryParameter("cursor"))
        assertEquals("user", second.queryParameter("type"))
        assertTrue(chat.cachedMessages("ses_1").isEmpty())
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
    fun `a chat read ahead opens with its newest messages and asks for none`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        cache.sessions["s1" to "ses_1"] = CachedTranscript(
            listOf(CachedEntry("msg_1", userMessage(1)), CachedEntry("msg_2", idleMessage(2))),
            olderCursor = "c0",
            updatedAt = 5.0,
        )
        server.enqueue(page(idleMessage(4), userMessage(3), idleMessage(2), userMessage(1), next = "c1"))

        chat.readAhead("ses_1", updatedAt = 9).getOrThrow()
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/api/session/ses_1/message?limit=20", request.path)

        // What was stored before stays, with the way to the history before it.
        assertEquals("c0", cache.sessions["s1" to "ses_1"]?.olderCursor)
        val opened = chat.messages("ses_1", updatedAt = 9, running = false).getOrThrow()
        assertEquals(listOf("msg_1", "msg_2", "msg_3", "msg_4"), opened.map { it.id })
        // Read ahead again, unchanged: nothing is asked, and nothing ever marked the chat as viewed.
        chat.readAhead("ses_1", updatedAt = 9).getOrThrow()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a chat too far behind keeps its stored history when read ahead`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        val stored = CachedTranscript(listOf(CachedEntry("msg_1", userMessage(1)), CachedEntry("msg_2", idleMessage(2))), updatedAt = 5.0)
        cache.sessions["s1" to "ses_1"] = stored
        server.enqueue(page(*(400 downTo 381).map(::userMessage).toTypedArray(), next = "c1"))
        server.enqueue(page(*(380 downTo 181).map(::userMessage).toTypedArray(), next = "c2"))

        chat.readAhead("ses_1", updatedAt = 9).getOrThrow()

        assertEquals(2, server.requestCount)
        assertEquals(stored, cache.sessions["s1" to "ses_1"])
    }

    @Test
    fun `a chat never read is read ahead with one short page`() = runBlocking {
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache())
        server.enqueue(page(*(40 downTo 21).map(::userMessage).toTypedArray(), next = "c1"))

        chat.readAhead("ses_1", updatedAt = 9).getOrThrow()

        assertEquals(1, server.requestCount)
        assertEquals(20, cache.sessions["s1" to "ses_1"]?.entries?.size)
        assertEquals("c1", cache.sessions["s1" to "ses_1"]?.olderCursor)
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
    fun `a workspace folder read from the server is saved for its server`() = runBlocking {
        val saved = object : FolderListingCache {
            val listings = mutableMapOf<Triple<String, String, String>, SavedListing>()
            override suspend fun read(serverId: String, directory: String, folder: String) = listings[Triple(serverId, directory, folder)]
            override suspend fun write(serverId: String, directory: String, folder: String, entries: List<WorkspaceEntry>) {
                listings[Triple(serverId, directory, folder)] = SavedListing(entries, 1)
            }
            override suspend fun clearServer(serverId: String) = Unit
        }
        val files = RemoteFileRepository(graph.clients, testMediaCache(), saved)
        server.enqueue(json("""{"location":{"directory":"/repo"},"data":[{"path":"src/a.kt","type":"file"},{"path":"src/b/","type":"directory"}]}"""))

        val entries = files.list("/repo", "src").getOrThrow()

        assertEquals(listOf(WorkspaceEntry("src/b", true), WorkspaceEntry("src/a.kt", false)), entries)
        assertEquals(SavedListing(entries, 1), files.savedList("/repo", "src"))
        assertEquals(setOf(Triple("s1", "/repo", "src")), saved.listings.keys)
        assertNull(files.savedList("/repo", ""))
    }

    @Test
    fun `the server folder is its default location, asked without one`() = runBlocking {
        server.enqueue(
            MockResponse().setHeader("Content-Type", "application/json").setBody(
                """{"directory":"/srv/workspace","project":{"id":"global","directory":"/srv/workspace","canonical":"/srv/workspace"}}""",
            ),
        )

        assertEquals("/srv/workspace", RemoteCatalogRepository(graph.clients).serverDirectory().getOrThrow())
        val request = server.takeRequest().requestUrl!!
        assertEquals("/api/location", request.encodedPath)
        assertEquals(emptySet<String>(), request.queryParameterNames)
    }

    @Test
    fun `mention search accepts equivalent server directories and returns relative paths`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        for ((requested, returned) in listOf("/repo/" to "/repo", "C:\\Repo\\" to "C:/Repo", "c:/Repo" to "C:/Repo")) {
            server.enqueue(json("""{"location":{"directory":"$returned"},"data":[{"path":"./src/File.kt","type":"file"}]}"""))
            assertEquals(FileMatches(listOf("src/File.kt")), catalog.findFiles(requested, "File").getOrThrow())
        }
    }

    @Test
    fun `file search rejects results from another worktree even when only a folder differs in case`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        for ((requested, returned) in listOf("/repo" to "/Repo", "C:/Repo" to "D:/Repo", "C:/Repo" to "C:/repo")) {
            server.enqueue(json("""{"location":{"directory":"$returned"},"data":[{"path":"File.kt","type":"file"}]}"""))
            assertTrue(catalog.findFiles(requested, "File").exceptionOrNull() is OpenCodeError.NotFound)
        }
    }

    @Test
    fun `mention search drops absolute and escaping paths but keeps valid files in server order`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        val files = listOf("/File.kt", "D:/File.kt", "../File.kt", "src/../File.kt", "src\\\\File.kt", "./src/File.kt", "File.kt")
            .joinToString(",") { """{"path":"$it","type":"file"}""" }
        server.enqueue(json("""{"location":{"directory":"C:/Repo"},"data":[$files]}"""))
        assertEquals(FileMatches(listOf("src/File.kt", "File.kt")), catalog.findFiles("C:/Repo", "File").getOrThrow())
    }

    @Test
    fun `file search reports the cap before dropping invalid and duplicate paths`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        val files = listOf("../File.kt", "File.kt", "./File.kt").joinToString(",") { """{"path":"$it","type":"file"}""" }
        server.enqueue(json("""{"location":{"directory":"/repo"},"data":[$files]}"""))
        assertEquals(FileMatches(listOf("File.kt"), reachedLimit = 3), catalog.findFiles("/repo", "File", limit = 3).getOrThrow())
    }

    @Test
    fun `file search sends the requested limit and bounds oversized responses after deduplication`() = runBlocking {
        val catalog = RemoteCatalogRepository(graph.clients)
        val files = (1..60).joinToString(",") { """{"path":"src/File$it.kt","type":"file"}""" }
        for (limit in listOf(20, 50)) {
            server.enqueue(json("""{"location":{"directory":"/repo"},"data":[{"path":"src/File1.kt","type":"file"},$files]}"""))
            val paths = if (limit == 20) catalog.findFiles("/repo", "File") else catalog.findFiles("/repo", "File", limit)
            assertEquals(FileMatches((1..limit).map { "src/File$it.kt" }, reachedLimit = limit), paths.getOrThrow())
            val url = server.takeRequest().requestUrl!!
            assertEquals("/api/fs/find", url.encodedPath)
            assertEquals(limit.toString(), url.queryParameter("limit"))
        }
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

    /** A chat whose transcript is kept decoded, on [cache]; [chat] is its repository. */
    private inner class OpenChat(
        val cache: InMemoryMessageCache = InMemoryMessageCache(),
        private val maxMessages: Int = 1_000,
        maxWeight: Long = OpenTranscript.DEFAULT_MAX_WEIGHT,
        store: MessageCache = cache,
    ) {
        val open = OpenTranscript(maxWeight)
        val chat = RemoteChatRepository(graph.clients, store, testMediaCache(), maxMessages, open)

        /** What a repository that kept nothing decodes from the store right now. */
        suspend fun stored(session: String = "ses_1"): List<Message> =
            RemoteChatRepository(graph.clients, cache, testMediaCache(), maxMessages).cachedMessages(session)

        /** The transcript the chat shows must be the stored one, whatever it kept in memory. */
        suspend fun assertShowsTheStore(session: String = "ses_1") = assertEquals(stored(session), chat.cachedMessages(session))
    }

    /** A stored transcript of [count] prompts ending with the idle marker of its last turn. */
    private fun settledTranscript(count: Int, updatedAt: Double? = 1.0, olderCursor: String? = null) = CachedTranscript(
        (1 until count).map { CachedEntry("msg_$it", userMessage(it)) } + CachedEntry("msg_$count", idleMessage(count)),
        olderCursor = olderCursor,
        updatedAt = updatedAt,
    )

    private fun bytes(vararg responses: MockResponse): Long = responses.sumOf { it.getBody()?.size ?: 0L }

    @Test
    fun `the open chat decodes its stored transcript once and then only what it fetches`() = runBlocking {
        val opened = OpenChat()
        opened.cache.sessions["s1" to "ses_1"] = settledTranscript(200)
        val chat = opened.chat
        fun work() = opened.open.stats().let { listOf(it.reads, it.decoded, it.mapped) }

        // Cold open: the cached transcript is shown, then an unchanged idle session needs nothing more.
        assertEquals(200, chat.cachedMessages("ses_1").size)
        assertEquals(200, chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow().size)
        assertEquals(listOf(1L, 200L, 200L), work())
        assertEquals(0, server.requestCount)

        // Warm reopen, still unchanged: no read, no decode, no request.
        val reopened = chat.cachedMessages("ses_1")
        assertEquals(reopened, chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow())
        assertEquals(listOf(1L, 200L, 200L), work())
        assertEquals(0, server.requestCount)

        // One more turn on the server: the page is read up to the newest stored message.
        val changed = page(idleMessage(203), assistant("msg_202", 202, completed = 203), userMessage(201), idleMessage(200), userMessage(199))
        server.enqueue(changed)
        val synced = chat.messages("ses_1", updatedAt = 2, running = false).getOrThrow()
        assertEquals((1..203).map { "msg_$it" }, synced.map { it.id })
        assertEquals(listOf(1L, 200L, 203L), work())
        assertEquals(1, server.requestCount)
        // The messages that did not change are the same objects as before.
        assertTrue(reopened.indices.all { reopened[it] === synced[it] })
        opened.assertShowsTheStore()

        // Reconnect: the session and its newest page are read again, nothing is new.
        val session = session(updated = 2)
        val same = page(idleMessage(203), assistant("msg_202", 202, completed = 203))
        server.enqueue(session)
        server.enqueue(same)
        assertEquals(synced, chat.messages("ses_1").getOrThrow())
        assertEquals(listOf(1L, 200L, 203L), work())
        assertEquals(3, server.requestCount)
        assertEquals(203, opened.open.stats().keptEntries)
        opened.assertShowsTheStore()
        println(
            "open-chat sync work [reads, decoded, mapped] after cold open, warm reopen, changed step, reconnect: ${work()}; " +
                "network bytes changed=${bytes(changed)} reconnect=${bytes(session, same)}",
        )
    }

    @Test
    fun `without a kept transcript every sync decodes the whole store`() = runBlocking {
        // The work the open chat saves: the same steps with nothing kept in memory.
        val opened = OpenChat(maxWeight = 0)
        opened.cache.sessions["s1" to "ses_1"] = settledTranscript(200)
        val chat = opened.chat

        chat.cachedMessages("ses_1")
        chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow()
        chat.cachedMessages("ses_1")
        chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow()
        server.enqueue(page(idleMessage(203), assistant("msg_202", 202, completed = 203), userMessage(201), idleMessage(200)))
        chat.messages("ses_1", updatedAt = 2, running = false).getOrThrow()
        server.enqueue(session(updated = 2))
        server.enqueue(page(idleMessage(203), assistant("msg_202", 202, completed = 203)))
        chat.messages("ses_1").getOrThrow()

        val stats = opened.open.stats()
        assertEquals(0, stats.keptEntries)
        assertEquals(listOf(6L, 200L * 5 + 203), listOf(stats.reads, stats.decoded))
        opened.assertShowsTheStore()
    }

    @Test
    fun `a kept transcript follows a revert, a restart and an unreadable store`() = runBlocking {
        val opened = OpenChat()
        opened.cache.sessions["s1" to "ses_1"] = CachedTranscript((1..60).map { CachedEntry("msg_$it", userMessage(it)) }, olderCursor = "c0")
        val chat = opened.chat
        chat.cachedMessages("ses_1")

        // msg_59 and msg_60 were reverted and a new prompt sent.
        server.enqueue(session())
        server.enqueue(page(*(listOf(61) + (58 downTo 10)).map(::userMessage).toTypedArray(), next = "c1"))
        assertEquals(((1..58) + 61).map { "msg_$it" }, chat.messages("ses_1").getOrThrow().map { it.id })
        opened.assertShowsTheStore()
        assertEquals(59, opened.open.stats().keptEntries)
        assertEquals(60L, opened.open.stats().decoded)

        // None of the stored messages is on the server anymore: the transcript starts over.
        server.enqueue(session(updated = 2))
        server.enqueue(page(userMessage(71), userMessage(70)))
        assertEquals(listOf("msg_70", "msg_71"), chat.messages("ses_1").getOrThrow().map { it.id })
        opened.assertShowsTheStore()
        assertEquals(2, opened.open.stats().keptEntries)

        // The store no longer decodes: nothing kept is shown in its place.
        opened.cache.sessions["s1" to "ses_1"] = CachedTranscript(listOf(CachedEntry("msg_70", "{not json")))
        assertTrue(chat.cachedMessages("ses_1").isEmpty())
        assertEquals(0, opened.open.stats().keptEntries)
        server.enqueue(session(updated = 3))
        server.enqueue(page(userMessage(72)))
        assertEquals(listOf("msg_72"), chat.messages("ses_1").getOrThrow().map { it.id })
        opened.assertShowsTheStore()
    }

    @Test
    fun `a transcript evicted or replaced in the store is not shown from memory`() = runBlocking {
        val opened = OpenChat()
        opened.cache.sessions["s1" to "ses_1"] = settledTranscript(40)
        val chat = opened.chat
        assertEquals(40, chat.cachedMessages("ses_1").size)

        // Evicted by the writes of other sessions.
        opened.cache.sessions.remove("s1" to "ses_1")
        assertTrue(chat.cachedMessages("ses_1").isEmpty())
        server.enqueue(page(idleMessage(40), userMessage(39)))
        assertEquals(listOf("msg_39", "msg_40"), chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow().map { it.id })
        opened.assertShowsTheStore()

        // Replaced with other content under the same `time.updated`: the store decides, not the time.
        opened.cache.sessions["s1" to "ses_1"] = CachedTranscript(
            listOf(CachedEntry("msg_38", userMessage(38)), CachedEntry("msg_39", userMessage(39)), CachedEntry("msg_40", idleMessage(40))),
            updatedAt = 1.0,
        )
        assertEquals(listOf("msg_38", "msg_39", "msg_40"), chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow().map { it.id })
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a store emptied between a sync's read and its write leaves nothing kept`() = runBlocking {
        val cache = InMemoryMessageCache()
        // As when other sessions evict this one right before its write: the anchor is gone.
        val evicting = object : MessageCache by cache {
            var evict = false
            override suspend fun write(
                serverId: String,
                sessionId: String,
                keepThrough: String?,
                newer: List<CachedEntry>,
                olderCursor: String?,
                max: Int,
                updatedAt: Double?,
            ): Long? {
                if (evict) cache.sessions.remove(serverId to sessionId)
                return cache.write(serverId, sessionId, keepThrough, newer, olderCursor, max, updatedAt)
            }
        }
        val opened = OpenChat(cache, store = evicting)
        cache.sessions["s1" to "ses_1"] = settledTranscript(10)
        opened.chat.cachedMessages("ses_1")
        assertEquals(10, opened.open.stats().keptEntries)

        evicting.evict = true
        server.enqueue(page(userMessage(11), idleMessage(10)))
        opened.chat.messages("ses_1", updatedAt = 2, running = false).getOrThrow()

        // The store only holds what was written; the next sync reads it instead of trusting memory.
        assertEquals(0, opened.open.stats().keptEntries)
        assertEquals(listOf("msg_11"), opened.chat.cachedMessages("ses_1").map { it.id })
        opened.assertShowsTheStore()
    }

    @Test
    fun `a failed write drops the kept transcript and the next sync starts over`() = runBlocking {
        val cache = InMemoryMessageCache()
        // Like the Room cache: a write that fails drops the session and vouches for nothing.
        val failing = object : MessageCache by cache {
            var fail = false
            override suspend fun write(
                serverId: String,
                sessionId: String,
                keepThrough: String?,
                newer: List<CachedEntry>,
                olderCursor: String?,
                max: Int,
                updatedAt: Double?,
            ): Long? {
                if (!fail) return cache.write(serverId, sessionId, keepThrough, newer, olderCursor, max, updatedAt)
                cache.sessions.remove(serverId to sessionId)
                return null
            }
        }
        val opened = OpenChat(cache, store = failing)
        cache.sessions["s1" to "ses_1"] = settledTranscript(10)
        opened.chat.cachedMessages("ses_1")

        failing.fail = true
        server.enqueue(page(userMessage(11), idleMessage(10)))
        val shown = opened.chat.messages("ses_1", updatedAt = 2, running = false).getOrThrow()
        // The sync still shows what it read.
        assertEquals((1..11).map { "msg_$it" }, shown.map { it.id })
        assertEquals(0, opened.open.stats().keptEntries)

        failing.fail = false
        server.enqueue(page(userMessage(11), idleMessage(10), userMessage(9)))
        assertEquals(listOf("msg_9", "msg_10", "msg_11"), opened.chat.messages("ses_1", updatedAt = 2, running = false).getOrThrow().map { it.id })
        opened.assertShowsTheStore()
    }

    @Test
    fun `the same session id on another server has its own transcript`() = runBlocking {
        val store = FakeServerStore(StoredServers(listOf(profile("s1", server.baseUrl()), profile("s2", server.baseUrl())), activeId = "s1"))
        graph = TestGraph(store)
        val opened = OpenChat()
        opened.cache.sessions["s1" to "ses_1"] = settledTranscript(5)
        val other = listOf(CachedEntry("msg_90", userMessage(90)), CachedEntry("msg_91", idleMessage(91)))
        opened.cache.sessions["s2" to "ses_1"] = CachedTranscript(other, updatedAt = 7.0)
        val chat = opened.chat
        assertEquals((1..5).map { "msg_$it" }, chat.cachedMessages("ses_1").map { it.id })
        assertEquals(5, opened.open.stats().keptEntries)

        graph.servers.activate("s2")
        assertEquals(listOf("msg_90", "msg_91"), chat.messages("ses_1", updatedAt = 7, running = false).getOrThrow().map { it.id })
        // The first server's transcript left the memory with the switch.
        assertEquals(0, opened.open.stats().keptEntries)
        assertEquals(listOf("msg_90", "msg_91"), chat.cachedMessages("ses_1").map { it.id })
        assertEquals(2, opened.open.stats().keptEntries)

        graph.servers.activate("s1")
        assertEquals((1..5).map { "msg_$it" }, chat.cachedMessages("ses_1").map { it.id })
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `only the chat opened last is kept and switching long chats does not add up`() = runBlocking {
        val opened = OpenChat()
        opened.cache.sessions["s1" to "ses_a"] = settledTranscript(300)
        opened.cache.sessions["s1" to "ses_b"] = settledTranscript(120)
        val chat = opened.chat
        repeat(5) {
            chat.cachedMessages("ses_a")
            assertEquals(300, opened.open.stats().keptEntries)
            chat.cachedMessages("ses_b")
            assertEquals(120, opened.open.stats().keptEntries)
        }
        // A sync of another session (a subagent's, a session behind this one) does not take its place.
        assertEquals(300, chat.messages("ses_a", updatedAt = 1, running = false).getOrThrow().size)
        assertEquals(120, opened.open.stats().keptEntries)
        assertEquals(120, chat.messages("ses_b", updatedAt = 1, running = false).getOrThrow().size)
        assertTrue(opened.open.stats().keptWeight in 1..OpenTranscript.DEFAULT_MAX_WEIGHT)

        // Above the bound nothing is kept, and the transcript is still right.
        val bounded = OpenChat(opened.cache, maxWeight = 1_000)
        assertEquals(300, bounded.chat.cachedMessages("ses_a").size)
        assertEquals(0, bounded.open.stats().keptEntries)
        bounded.assertShowsTheStore("ses_a")
    }

    @Test
    fun `older pages and prefetches keep what the open chat holds true to the store`() = runBlocking {
        val opened = OpenChat(maxMessages = 8)
        opened.cache.sessions["s1" to "ses_1"] = CachedTranscript((10..13).map { CachedEntry("msg_$it", userMessage(it)) }, olderCursor = "c_old")
        val chat = opened.chat
        chat.cachedMessages("ses_1")

        // An older page goes before the kept transcript without decoding it again.
        server.enqueue(page(*(9 downTo 8).map(::userMessage).toTypedArray(), next = "c_older"))
        // limit=200 with two entries: the history ends here.
        assertEquals(listOf("msg_8", "msg_9"), chat.olderMessages("ses_1").getOrThrow()!!.map { it.id })
        assertEquals(6, opened.open.stats().keptEntries)
        assertEquals(1L, opened.open.stats().reads)
        opened.assertShowsTheStore()

        // A page that does not fit below the cap: the store keeps its newest part and so does the memory.
        opened.cache.sessions["s1" to "ses_1"] = opened.cache.sessions.getValue("s1" to "ses_1").copy(olderCursor = "c_more")
        chat.cachedMessages("ses_1")
        server.enqueue(page(*(7 downTo 3).map(::userMessage).toTypedArray()))
        assertEquals((3..7).map { "msg_$it" }, chat.olderMessages("ses_1").getOrThrow()!!.map { it.id })
        assertEquals(8, opened.open.stats().keptEntries)
        opened.assertShowsTheStore()
        assertEquals((6..13).map { "msg_$it" }, chat.cachedMessages("ses_1").map { it.id })

        // A prefetch that replaces the stored transcript of the open chat.
        opened.cache.sessions["s1" to "ses_1"] = CachedTranscript(listOf(CachedEntry("msg_13", userMessage(13))), olderCursor = "c0")
        chat.cachedMessages("ses_1")
        server.enqueue(page(userMessage(14), userMessage(13), userMessage(12), next = "c1"))
        chat.prefetch(listOf("ses_1"), lastMessages = 3)
        assertEquals(listOf("msg_12", "msg_13", "msg_14"), chat.cachedMessages("ses_1").map { it.id })
        opened.assertShowsTheStore()
    }

    @Test
    fun `an older page stored during a sync of the open chat is kept without decoding the store again`() = runBlocking {
        val opened = OpenChat()
        opened.cache.sessions["s1" to "ses_1"] = CachedTranscript((300..301).map { CachedEntry("msg_$it", userMessage(it)) }, olderCursor = "c_old")
        val chat = opened.chat
        chat.cachedMessages("ses_1")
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

        val sync = async(Dispatchers.IO) { chat.messages("ses_1", updatedAt = 9, running = true).getOrThrow() }
        assertTrue(withContext(Dispatchers.IO) { reached.await(5, TimeUnit.SECONDS) })
        val older = withTimeout(5_000) { chat.olderMessages("ses_1").getOrThrow()!! }
        assertEquals((100..299).map { "msg_$it" }, older.map { it.id })
        release.countDown()

        assertEquals((100..500).map { "msg_$it" }, sync.await().map { it.id })
        assertEquals("c_older", opened.cache.sessions["s1" to "ses_1"]?.olderCursor)
        // Only the two entries of the first open were ever decoded from the store.
        assertEquals(listOf(1L, 2L), opened.open.stats().let { listOf(it.reads, it.decoded) })
        assertEquals(401, opened.open.stats().keptEntries)
        opened.assertShowsTheStore()
    }

    @Test
    fun `a prompt that lands while the chat opens is read by the next sync`() = runBlocking {
        val opened = OpenChat()
        opened.cache.sessions["s1" to "ses_1"] = settledTranscript(6)
        val chat = opened.chat
        chat.cachedMessages("ses_1")
        // The open read the session before the prompt was sent: nothing is fetched yet.
        assertEquals(6, chat.messages("ses_1", updatedAt = 1, running = false).getOrThrow().size)

        // The reload after the step: the kept transcript is the anchor, the new turn is added.
        server.enqueue(session(updated = 4))
        server.enqueue(page(assistant("msg_8", 8, completed = null), userMessage(7), idleMessage(6)))
        assertEquals((1..8).map { "msg_$it" }, chat.messages("ses_1").getOrThrow().map { it.id })
        opened.assertShowsTheStore()

        // The running step is read again until it completes; settled entries stay as they are.
        server.enqueue(page(idleMessage(9), assistant("msg_8", 8, completed = 9), userMessage(7)))
        val done = chat.messages("ses_1", updatedAt = 4, running = false).getOrThrow()
        assertEquals(9L, (done[7] as Message.Assistant).completedAt)
        assertTrue(done.last() is Message.Idle)
        assertEquals(6L, opened.open.stats().decoded)
        opened.assertShowsTheStore()
    }

    @Test
    fun `removing a server forgets its cached transcripts`() = runBlocking {
        val cache = InMemoryMessageCache()
        cache.sessions["s1" to "ses_1"] = CachedTranscript(listOf(CachedEntry("msg_1", userMessage(1))))
        val open = OpenTranscript()
        val chat = RemoteChatRepository(graph.clients, cache, testMediaCache(), open = open)
        assertEquals(1, chat.cachedMessages("ses_1").size)
        assertEquals(1, open.stats().keptEntries)
        val servers = StoredServerRepository(
            FakeServerStore(StoredServers(listOf(profile("s1", server.baseUrl())), activeId = "s1")),
            graph.factory,
            // As the data module wires it.
            onRemoved = { serverId ->
                cache.clearServer(serverId)
                open.forgetServer(serverId)
            },
        )

        servers.remove("s1")

        assertTrue(cache.sessions.isEmpty())
        assertEquals(0, open.stats().keptEntries)
        assertTrue(chat.cachedMessages("ses_1").isEmpty())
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
    fun `an empty model list is asked again`() = runBlocking {
        val providers = json("""{"location":{"directory":"/tmp/x"},"data":[]}""")
        val loaded = catalogDispatcher(providers)
        var ready = false
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse =
                if (!ready && request.requestUrl?.encodedPath == "/api/model") providers else loaded.dispatch(request)
        }
        val catalog = RemoteCatalogRepository(graph.clients)
        assertTrue(catalog.models("/tmp/x").getOrThrow().isEmpty())

        ready = true

        assertTrue(catalog.models("/tmp/x").getOrThrow().isNotEmpty())
    }

    @Test
    fun `no active server fails with Unauthorized`() = runBlocking {
        val empty = TestGraph(FakeServerStore(StoredServers()))

        assertTrue(RemoteSessionRepository(empty.clients).list().exceptionOrNull() is OpenCodeError.Unauthorized)
    }

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)
}
