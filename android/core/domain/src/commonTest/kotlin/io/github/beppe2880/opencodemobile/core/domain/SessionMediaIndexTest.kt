package io.github.beppe2880.opencodemobile.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionMediaIndexTest {

    private val model = ModelRef("p", "m")

    private fun assistant(id: String, at: Long, vararg parts: Part) = Message.Assistant(id, at, "build", model, parts.toList(), completedAt = at + 1)

    private fun tool(callId: String, name: String = "read", files: List<ToolFile> = emptyList(), diffs: List<FileDiff> = emptyList(), input: String = "{}") =
        Part.Tool(callId, name, ToolStatus.Completed, input, files = files, diffs = diffs)

    @Test
    fun transcriptListsPromptImagesMentionedFilesToolFilesWrittenFilesAndLinks() {
        val messages = listOf(
            Message.User(
                "msg_1", 10, "Look at https://example.com/a, and [the docs](https://docs.example.com/guide).",
                images = listOf(ImageAttachment("shot.png", "image/png", "ocmedia:image/png,/cache/media/abc-120")),
                files = listOf("/srv/app/spec.pdf", "/srv/app/notes.md"),
            ),
            assistant(
                "msg_2", 20,
                tool("call_1", files = listOf(ToolFile("data:image/jpeg;base64,AAAA", "image/jpeg", "out/a.jpg"))),
                tool("call_2", name = "write", diffs = listOf(FileDiff("/srv/app/clip.mp4", FileDiff.WRITTEN, 1, 0, ""))),
                tool("call_3", name = "generate_image", files = listOf(ToolFile("file:///srv/gen/cat.webp", "image/webp", null))),
                tool("call_4", name = "webfetch", input = """{"url":"https://news.example.org/post?id=1","format":"text"}"""),
                Part.Text(0, "Done: see <https://example.com/a>."),
            ),
        )

        val items = SessionMediaIndex.fromTranscript(messages, "/srv/app")

        assertEquals(
            listOf(
                SessionMediaType.Image to SessionMediaOrigin.Prompt,
                SessionMediaType.Document to SessionMediaOrigin.Prompt,
                SessionMediaType.Link to SessionMediaOrigin.Prompt,
                SessionMediaType.Link to SessionMediaOrigin.Prompt,
                SessionMediaType.Image to SessionMediaOrigin.Tool,
                SessionMediaType.Video to SessionMediaOrigin.Written,
                SessionMediaType.Image to SessionMediaOrigin.Generated,
                SessionMediaType.Link to SessionMediaOrigin.Tool,
                SessionMediaType.Link to SessionMediaOrigin.Text,
            ),
            items.map { it.type to it.origin },
        )
        val docs = items.single { it.title != null }
        assertEquals("https://docs.example.com/guide", docs.uri)
        assertEquals("the docs", docs.title)
        // A relative tool path names the same file as an absolute one.
        assertEquals("/srv/app/out/a.jpg", items[4].path)
        assertEquals(SessionMediaRef.Tool("call_1", 0), items[4].ref)
        assertEquals("cat.webp", items[6].name)
        assertEquals("video/mp4", items[5].mime)
        assertEquals("https://news.example.org/post?id=1", items[7].uri)
    }

    @Test
    fun repeatsShowOnceAsTheirNewestAppearanceWithTheirCount() {
        val image = ImageAttachment("a.png", "image/png", "ocmedia:image/png,/cache/media/abc-120")
        val messages = listOf(
            Message.User("msg_1", 10, "https://example.com/", images = listOf(image)),
            Message.User("msg_2", 20, "again https://example.com", images = listOf(image.copy(name = "copy.png"))),
            Message.User("msg_3", 30, "other https://other.example.com"),
        )

        val items = SessionMediaIndex.combine(null, SessionMediaIndex.fromTranscript(messages, ""))

        assertEquals(listOf("msg_3", "msg_2", "msg_2"), items.map { it.messageId })
        val picture = items.single { it.type == SessionMediaType.Image }
        assertEquals(2, picture.occurrences)
        assertEquals("copy.png", picture.name)
        assertEquals(2, items.single { it.uri?.startsWith("https://example.com") == true }.occurrences)
    }

    @Test
    fun theServersIndexReplacesTheTranscriptsFilesButNotItsLinks() {
        val transcript = SessionMediaIndex.fromTranscript(
            listOf(Message.User("msg_1", 10, "see https://example.com/x", images = listOf(ImageAttachment("a.png", "image/png", null)))),
            "",
        )
        val server = listOf(
            SessionMediaItem("msg_1:file:0", "msg_1", SessionMediaType.Image, SessionMediaOrigin.Prompt, "image/png", "a.png", "sha256:1", 10, null),
        )

        val items = SessionMediaIndex.combine(server, transcript)

        assertEquals(listOf("msg_1:file:0", "msg_1:link:0:0"), items.map { it.id }.sorted())
    }

    @Test
    fun linksLeaveSentencePunctuationAndUnopenedBracketsOut() {
        val links = SessionMediaIndex.linksIn(
            "Try (https://a.example.com/path), https://en.wikipedia.org/wiki/Kotlin_(language). Or **https://b.example.com/x**! " +
                "[label](https://c.example.com/q?a=1) and ftp://no.example.com and https://",
        ).map { it.first }

        assertEquals(
            listOf("https://a.example.com/path", "https://en.wikipedia.org/wiki/Kotlin_(language)", "https://b.example.com/x", "https://c.example.com/q?a=1"),
            links,
        )
    }

    @Test
    fun kindsComeFromTheMediaTypeOrTheExtension() {
        assertEquals(SessionMediaType.Image, SessionMediaIndex.typeOf("image/heic", null))
        assertEquals(SessionMediaType.Audio, SessionMediaIndex.typeOf("", "voice.m4a"))
        assertEquals(SessionMediaType.Document, SessionMediaIndex.typeOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document", null))
        assertEquals(SessionMediaType.Document, SessionMediaIndex.typeOf("application/octet-stream", "slides.KEY"))
        assertNull(SessionMediaIndex.typeOf("text/markdown", "README.md"))
        assertNull(SessionMediaIndex.typeOf("", "Main.kt"))
    }
}
