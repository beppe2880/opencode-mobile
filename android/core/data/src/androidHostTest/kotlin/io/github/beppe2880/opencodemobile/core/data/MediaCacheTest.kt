package io.github.beppe2880.opencodemobile.core.data

import io.github.beppe2880.opencodemobile.core.data.cache.FileMediaCache
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryMediaIndex
import io.github.beppe2880.opencodemobile.core.data.cache.InMemoryMessageCache
import io.github.beppe2880.opencodemobile.core.data.cache.MediaFileEntity
import io.github.beppe2880.opencodemobile.core.data.chat.RemoteChatRepository
import io.github.beppe2880.opencodemobile.core.domain.CachedMedia
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.Part
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.io.encoding.Base64

class MediaCacheTest {

    private val server = MockWebServer()
    private lateinit var graph: TestGraph
    private val directory: File = Files.createTempDirectory("media").toFile()
    private val index = InMemoryMediaIndex()
    private var now = 1L

    @Before
    fun setUp() {
        server.start()
        graph = TestGraph.activeOn(server)
    }

    @After
    fun tearDown() {
        server.shutdown()
        directory.deleteRecursively()
    }

    private fun media(maxBytes: Long = FileMediaCache.DEFAULT_MAX_BYTES) = FileMediaCache(Path(directory.path), index, maxBytes) { now }

    private fun bytes(size: Int, seed: Int = 1) = ByteArray(size) { (it * 31 + seed).toByte() }

    private fun userWithImage(id: String, image: ByteArray) =
        """{"id":"$id","time":{"created":1},"type":"user","text":"look","files":[""" +
            """{"name":"shot.png","mime":"image/png","data":"${Base64.encode(image)}","source":{"type":"inline"}}]}"""

    private fun assistantReading(id: String, image: ByteArray) =
        """{"id":"$id","time":{"created":2,"completed":3},"type":"assistant","agent":"build","model":{"id":"m","providerID":"p"},""" +
            """"content":[{"type":"tool","id":"call_1","name":"read","time":{"created":2,"completed":3},""" +
            """"state":{"status":"completed","input":{},"content":[""" +
            """{"type":"file","uri":"data:image/jpeg;base64,${Base64.encode(image)}","mime":"image/jpeg","name":"a.jpg"}]}}]}"""

    private fun session(id: String = "ses_1") =
        MockResponse().setHeader("Content-Type", "application/json").setBody(
            """{"data":{"id":"$id","projectID":"p","cost":0,""" +
                """"tokens":{"input":0,"output":0,"reasoning":0,"cache":{"read":0,"write":0}},""" +
                """"time":{"created":1,"updated":1},"location":{"directory":"/repo"}}}""",
        )

    private fun page(vararg newestFirst: String) =
        MockResponse().setHeader("Content-Type", "application/json").setBody("""{"data":[${newestFirst.joinToString(",")}],"cursor":{}}""")

    private fun Message.imagePath(): String = CachedMedia.location((this as Message.User).images.single().dataUri!!)
    private fun Message.toolFile() = ((this as Message.Assistant).parts.single() as Part.Tool).files.single()

    @Test
    fun `images of a page are files of the media cache and still show offline`() = runBlocking {
        val pasted = bytes(40_000)
        val read = bytes(30_000, seed = 2)
        val cache = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, cache, media())
        server.enqueue(session())
        server.enqueue(page(assistantReading("msg_2", read), userWithImage("msg_1", pasted)))

        val (user, assistant) = chat.messages("ses_1").getOrThrow()

        val image = (user as Message.User).images.single()
        assertTrue(CachedMedia.isCached(image.dataUri))
        assertEquals("image/png", CachedMedia.mime(image.dataUri!!))
        assertArrayEquals(pasted, File(user.imagePath()).readBytes())
        val file = assistant.toolFile()
        assertTrue(file.isCached)
        assertEquals(30_000L, file.inlineBytes)
        assertArrayEquals(read, File(CachedMedia.location(file.uri)).readBytes())
        // The stored messages refer to the files, not to the payloads.
        assertTrue(cache.sessions.getValue("s1" to "ses_1").entries.all { it.json.length < 2_000 })
        assertEquals(2, index.files.size)

        server.shutdown()
        val offline = chat.cachedMessages("ses_1")
        assertArrayEquals(pasted, File(offline[0].imagePath()).readBytes())
        assertTrue(offline[1].toolFile().isCached)
    }

    @Test
    fun `a page of tens of megabytes is streamed to files`() = runBlocking {
        val images = (1..6).map { bytes(4 * 1024 * 1024, seed = it) }
        val body = Buffer().writeUtf8("""{"data":[""")
        images.forEachIndexed { i, image -> body.writeUtf8((if (i > 0) "," else "") + userWithImage("msg_${9 - i}", image)) }
        body.writeUtf8("""],"cursor":{}}""")
        server.enqueue(session())
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(body))
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), media())

        val messages = chat.messages("ses_1").getOrThrow()

        assertEquals(6, messages.size)
        messages.asReversed().forEachIndexed { i, message -> assertArrayEquals(images[i], File(message.imagePath()).readBytes()) }
    }

    @Test
    fun `the same image synced again is stored once`() = runBlocking {
        val image = bytes(20_000)
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), media())
        server.enqueue(session())
        server.enqueue(page(userWithImage("msg_2", image), userWithImage("msg_1", image)))

        val messages = chat.messages("ses_1").getOrThrow()

        assertEquals(messages[0].imagePath(), messages[1].imagePath())
        assertEquals(1, directory.listFiles()!!.count { it.isFile })
    }

    @Test
    fun `above the cap the media of the chats opened least recently go first`() = runBlocking {
        val cache = media(maxBytes = 50_000)
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), cache)
        server.enqueue(session("ses_a"))
        server.enqueue(page(userWithImage("msg_a", bytes(20_000, seed = 1))))
        chat.messages("ses_a").getOrThrow()
        now = 2
        server.enqueue(session("ses_b"))
        server.enqueue(page(userWithImage("msg_b", bytes(20_000, seed = 2))))
        chat.messages("ses_b").getOrThrow()
        // Opening the first chat again makes the second one the least recently used.
        now = 3
        val a = chat.cachedMessages("ses_a").single().imagePath()
        now = 4
        server.enqueue(session("ses_c"))
        server.enqueue(page(userWithImage("msg_c", bytes(20_000, seed = 3))))
        chat.messages("ses_c").getOrThrow()

        assertTrue(File(a).exists())
        assertEquals(40_000L, index.files.values.sumOf { it.bytes })
        // The evicted image is fetched from the server again, as a stored message without payload.
        assertNull((chat.cachedMessages("ses_b").single() as Message.User).images.single().dataUri)
        assertTrue(CachedMedia.isCached((chat.cachedMessages("ses_c").single() as Message.User).images.single().dataUri))
    }

    @Test
    fun `an evicted tool image falls back to the stored form`() = runBlocking {
        val cache = media()
        val chat = RemoteChatRepository(graph.clients, InMemoryMessageCache(), cache)
        server.enqueue(session())
        server.enqueue(page(assistantReading("msg_1", bytes(30_000))))
        val path = CachedMedia.location(chat.messages("ses_1").getOrThrow().single().toolFile().uri)

        File(path).delete()

        val file = chat.cachedMessages("ses_1").single().toolFile()
        assertEquals("data:image/jpeg;base64,", file.uri)
        assertFalse(file.hasInlinePayload)
    }

    @Test
    fun `the open chat points its kept messages at the media files again on every sync`() = runBlocking {
        val store = InMemoryMessageCache()
        val chat = RemoteChatRepository(graph.clients, store, media())
        assertTrue(chat.cachedMessages("ses_1").isEmpty())
        server.enqueue(session())
        server.enqueue(page(assistantReading("msg_2", bytes(30_000)), """{"id":"msg_1","time":{"created":1},"type":"user","text":"read it"}"""))
        val first = chat.messages("ses_1").getOrThrow()
        val path = CachedMedia.location(first[1].toolFile().uri)
        assertTrue(File(path).exists())
        val reads = store.reads

        // Nothing is read or decoded again; the message without media is the same object.
        val again = chat.cachedMessages("ses_1")
        assertEquals(first, again)
        assertTrue(first[0] === again[0])
        assertEquals(reads, store.reads)

        // The file was evicted meanwhile: the kept message falls back like a stored one.
        File(path).delete()
        val evicted = chat.cachedMessages("ses_1")
        assertEquals("data:image/jpeg;base64,", evicted[1].toolFile().uri)
        assertTrue(first[0] === evicted[0])
        assertEquals(reads, store.reads)
    }

    @Test
    fun `files the index does not know and entries without a file are swept`() = runBlocking {
        File(directory, "orphan-1").writeBytes(ByteArray(1))
        File(directory, "tmp").mkdirs()
        File(directory, "tmp/partial").writeBytes(ByteArray(1))
        File(directory, "kept-2").writeBytes(ByteArray(2))
        index.add(listOf(MediaFileEntity("kept-2", 2, 0), MediaFileEntity("cleared-3", 3, 0)))

        media().settle()

        assertEquals(setOf("kept-2"), directory.listFiles()!!.filter { it.isFile }.map { it.name }.toSet())
        assertTrue(File(directory, "tmp").list()!!.isEmpty())
        assertEquals(setOf("kept-2"), index.files.keys)
    }
}
