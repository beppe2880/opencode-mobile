package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.measureTime

class ChatSearchTest {

    private val model = ModelRef("p", "m")

    private fun user(id: String, text: String) = Message.User(id, 0, text)

    private fun assistant(id: String, vararg parts: Part) = Message.Assistant(id, 0, "build", model, parts.toList(), completedAt = 1)

    private fun tool(callId: String, name: String, input: String, output: String? = null, error: String? = null, diffs: List<FileDiff> = emptyList()) =
        Part.Tool(callId, name, ToolStatus.Completed, input, output = output, error = error, diffs = diffs)

    private fun thought(ordinal: Int, text: String) = Part.Reasoning(ordinal, text, startedAt = 0, completedAt = 5_000)

    private fun search(messages: List<Message>, query: String, engine: ChatSearchEngine = ChatSearchEngine()) =
        runBlocking { engine.search(messages, searchNeedle(query), showReasoning = true, directory = "/work") }

    private fun found(messages: List<Message>, query: String) = search(messages, query).matches

    @Test
    fun `folding keeps the length and strips accents`() {
        assertEquals("cafe", foldForSearch("Café"))
        assertEquals("Café".length, foldForSearch("Café").length)
        assertEquals("nunez", foldForSearch("NÚÑEZ"))
        assertEquals("uber", foldForSearch("Über"))
        assertEquals("facade", foldForSearch("Façade"))
        assertEquals("smorrebrod", foldForSearch("Smørrebrød"))
        assertEquals("a b", foldForSearch("A B"))
    }

    @Test
    fun `the query ignores case, accents and surrounding spaces`() {
        val messages = listOf(user("u1", "The Café is open"), assistant("a1", Part.Text(0, "cafe au lait")))
        assertEquals(2, found(messages, "  CAFÉ ").size)
    }

    @Test
    fun `matches come newest first, and last in a text first`() {
        val messages = listOf(user("u1", "hit and hit"), assistant("a1", Part.Text(0, "a hit")))
        val matches = found(messages, "hit")
        assertEquals(listOf("a1", "u1", "u1"), matches.map { it.messageId })
        assertEquals(listOf(0, 1, 0), matches.map { it.occurrence })
        assertEquals(SearchTarget("a1/text-0", SearchField.Text), matches.first().target)
    }

    @Test
    fun `a query shorter than two characters finds nothing`() {
        val texts = listOf(SearchTarget("u1", SearchField.UserText) to "abc")
        assertTrue(findMatches("u1", texts, searchNeedle(" a ")).isEmpty())
        assertTrue(findMatches("u1", texts, searchNeedle("   ")).isEmpty())
    }

    @Test
    fun `only texts the rows show are searched`() {
        val texts = searchTexts(
            assistant(
                "a1",
                thought(0, "thinking"),
                tool("c1", "bash", """{"command":"ls /work/src\nsecond line","description":"list"}""", output = "out\n"),
                tool("c2", "edit", """{"filePath":"/work/a.kt"}""", output = "edited", diffs = listOf(FileDiff("a.kt", null, 1, 0, ""))),
                tool("c3", "edit", """{"filePath":"/work/b.kt"}""", error = "failed", diffs = listOf(FileDiff("b.kt", null, 1, 0, ""))),
            ),
            showReasoning = true,
            directory = "/work",
        ).associate { it.first to it.second }

        assertEquals("thinking", texts[SearchTarget("a1/reasoning-0", SearchField.Reasoning)])
        // The header argument as shown: first line, without the session folder; never the raw JSON.
        assertEquals("ls /work/src", texts[toolTarget("a1", "c1", SearchField.ToolArgument)])
        assertEquals("out", texts[toolTarget("a1", "c1", SearchField.ToolOutput)])
        assertEquals("a.kt", texts[toolTarget("a1", "c2", SearchField.ToolArgument)])
        // A tool that changed files shows its diffs, not its output, unless it failed.
        assertFalse(toolTarget("a1", "c2", SearchField.ToolOutput) in texts)
        assertEquals("failed", texts[toolTarget("a1", "c3", SearchField.ToolError)])
        assertTrue(texts.values.none { "filePath" in it || "description" in it })
    }

    @Test
    fun `hidden thoughts are not searched`() {
        val texts = searchTexts(assistant("a1", thought(0, "secret")), showReasoning = false, directory = "")
        assertTrue(texts.isEmpty())
    }

    @Test
    fun `shell output, notices and errors are searched`() {
        val messages = listOf(
            Message.Shell("s1", 0, "make all", "completed", "made\n", "0"),
            Message.Notice("n1", 0, NoticeKind.Compaction, "summary made"),
            Message.Assistant("a1", 0, "build", model, emptyList(), completedAt = 1, error = "made a mess"),
        )
        val targets = found(messages, "made").map { it.target }.toSet()
        assertEquals(
            setOf(
                SearchTarget("s1", SearchField.ShellOutput),
                SearchTarget("n1", SearchField.Notice),
                SearchTarget("a1/error", SearchField.Error),
            ),
            targets,
        )
    }

    @Test
    fun `locations open the folds above a match`() {
        val messages = listOf(
            user("u1", "go"),
            assistant("a1", thought(0, "first"), tool("c1", "bash", """{"command":"ls"}""", output = "x")),
            assistant("a2", thought(1, "second"), Part.Text(2, "done")),
        )
        val items = ChatItemsBuilder.build(messages, running = false, showReasoning = true, modelLabel = { ModelLabel("", "") }, groupActivity = true)
        val activity = items.filterIsInstance<ChatItem.Activity>().single()
        val tools = activity.entries.filterIsInstance<ChatItem.Tools>().single()
        val at = searchLocations(items)

        val output = at.getValue(toolTarget("a1", "c1", SearchField.ToolOutput))
        assertEquals(activity.key, output.rowKey)
        assertEquals(setOf("a:${activity.key}", "g:${tools.key}", "o:${tools.key}#0"), output.reveal)
        assertEquals(setOf("a:${activity.key}", "g:${tools.key}"), at.getValue(toolTarget("a1", "c1", SearchField.ToolArgument)).reveal)
        assertEquals(setOf("a:${activity.key}", "r:a1/reasoning-0"), at.getValue(SearchTarget("a1/reasoning-0", SearchField.Reasoning)).reveal)
        assertEquals(emptySet<String>(), at.getValue(SearchTarget("u1", SearchField.UserText)).reveal)
    }

    @Test
    fun `a tool group spanning steps knows each tool's message`() {
        val messages = listOf(
            assistant("a1", tool("call_0", "bash", """{"command":"one"}""")),
            assistant("a2", tool("call_0", "bash", """{"command":"two"}""")),
        )
        val items = ChatItemsBuilder.build(messages, running = false, showReasoning = true, modelLabel = { ModelLabel("", "") })
        val group = items.filterIsInstance<ChatItem.Tools>().single()
        assertEquals(listOf("a1", "a2"), group.owners)
        val at = searchLocations(items)
        assertEquals(setOf("g:${group.key}", "o:${group.key}#1"), at.getValue(toolTarget("a2", "call_0", SearchField.ToolOutput)).reveal)
    }

    @Test
    fun `more matches than the cap keeps the newest ones`() {
        val messages = (0 until 5).map { user("u$it", "xx ".repeat(MAX_SEARCH_MATCHES / 4 + 1)) }
        val result = search(messages, "xx")
        assertTrue(result.capped)
        assertEquals(MAX_SEARCH_MATCHES, result.matches.size)
        assertEquals("u4", result.matches.first().messageId)
        assertFalse(search(messages.take(1), "xx").capped)
    }

    @Test
    fun `an unchanged message is not searched again`() {
        val engine = ChatSearchEngine()
        val old = user("u1", "find me")
        val first = search(listOf(old), "find", engine)
        val second = search(listOf(old, user("u2", "find too")), "find", engine)
        assertEquals(listOf("u2", "u1"), second.matches.map { it.messageId })
        // The kept match of the message that did not change comes back as it was.
        assertSame(first.matches.single(), second.matches.last())
    }

    @Test
    fun `an extended query only looks at messages that matched`() {
        val engine = ChatSearchEngine()
        val messages = listOf(user("u1", "zebra"), user("u2", "zero"), user("u3", "nothing"))
        assertEquals(2, search(messages, "ze", engine).matches.size)
        assertEquals(listOf("u1"), search(messages, "zeb", engine).matches.map { it.messageId })
        assertEquals(listOf("u1"), search(messages, "zebr", engine).matches.map { it.messageId })
        // A different query searches everything again.
        assertEquals(listOf("u3"), search(messages, "thing", engine).matches.map { it.messageId })
    }

    @Test
    fun `a long chat is searched quickly once folded`() {
        val messages = (0 until 2_048).map { i ->
            if (i % 2 == 0) {
                user("u$i", "Please check the error handler in module $i and tell me what happens")
            } else {
                assistant(
                    "a$i",
                    thought(0, "The user wants me to look at the handler. ".repeat(8)),
                    tool("c$i", "read", """{"filePath":"/work/src/module$i.kt"}""", output = "fun handler() = error(\"boom\")\n".repeat(40)),
                    Part.Text(1, "The handler rethrows every error it receives, so callers see the original exception. ".repeat(4)),
                )
            }
        }
        val engine = ChatSearchEngine()
        val cold = measureTime { search(messages, "er", engine) }
        val extended = measureTime { search(messages, "err", engine) }
        val other = measureTime { search(messages, "module 7", engine) }
        println("Search of 2,048 messages: first $cold, extended $extended, another query $other")
        assertTrue(search(messages, "er", engine).capped)
        assertEquals(listOf("u6"), search(messages, "module 6 and", engine).matches.map { it.messageId })
    }

    private fun entries(history: List<Message>, query: String) =
        history.asReversed().map { ChatSearchHistory.entry(it, searchNeedle(query), showReasoning = true, directory = "/work") }

    @Test
    fun `the history index searches another query in the texts it kept`() = runBlocking {
        val history = ChatSearchHistory()
        history.add(entries(listOf(user("a", "zebra one"), user("b", "zebu two"), user("c", "nothing")), "zeb"))

        assertEquals(listOf("b", "a"), history.search(searchNeedle("zeb")) { true }?.map { it.messageId })
        assertEquals(listOf("a"), history.search(searchNeedle("zebr")) { true }?.map { it.messageId })
        // Messages the transcript shows now are left to its own search.
        assertEquals(listOf("b"), history.search(searchNeedle("zeb")) { it != "a" }?.map { it.messageId })
    }

    @Test
    fun `a page received with a short query is still searched when the query grows`() = runBlocking {
        val history = ChatSearchHistory()
        history.add(entries(listOf(user("a", "zebra one"), user("b", "zebu two")), " z "))

        assertEquals(listOf("b", "a"), history.search("zeb") { true }?.map { it.messageId })
        assertEquals(listOf("a"), history.search("zebr") { true }?.map { it.messageId })
    }

    @Test
    fun `a page received after clearing the query must be reread if its texts did not fit`() = runBlocking {
        val history = ChatSearchHistory(maxChars = 12)
        history.add(entries(listOf(user("a", "old zebra"), user("b", "new zebra")), ""))

        assertTrue(history.truncated)
        assertEquals(null, history.search("zebra") { true })
    }

    @Test
    fun `past its budget the history index keeps only matches, and another query reads it again`() = runBlocking {
        val history = ChatSearchHistory(maxChars = 12)
        history.add(entries(listOf(user("a", "old zebra"), user("b", "new zebra")), "zebra"))

        assertTrue(history.truncated)
        // The same query still counts every message.
        assertEquals(listOf("b", "a"), history.search(searchNeedle("zebra")) { true }?.map { it.messageId })
        // Another one cannot: the older message's texts were not kept.
        assertEquals(null, history.search(searchNeedle("old")) { true })
    }

    @Test
    fun `past its budget the rows kept for many matches are the rows of each match`() = runBlocking {
        val texts = listOf("ok ".repeat(300).trim(), "an ok answer, then ok again")
        val message = assistant("a", Part.Text(0, texts[0]), Part.Text(1, texts[1]))
        val history = ChatSearchHistory(maxChars = 12)
        history.add(entries(listOf(message), "ok"))

        val entry = history.snapshot().getValue("a")
        assertTrue(history.truncated)
        assertEquals(302, entry.matches.size)
        val all = searchTexts(message, showReasoning = true, directory = "/work").toMap()
        assertEquals(entry.matches.associateWith { searchListRow(all, it, "ok", message.createdAt) }, entry.rows)
    }

    @Test
    fun `a page that overlaps the history read so far adds nothing twice`() = runBlocking {
        val history = ChatSearchHistory()
        history.add(entries(listOf(user("a", "find"), user("b", "find")), "find"))
        history.add(entries(listOf(user("z", "find"), user("a", "find")), "find"))

        assertEquals(listOf("b", "a", "z"), history.search(searchNeedle("find")) { true }?.map { it.messageId })
    }

    @Test
    fun `a snippet keeps the match on one line with a little context`() {
        val (snippet, range) = searchSnippet("first line\n\n   then the needle here", 24, 6)
        assertEquals("first line then the needle here", snippet)
        assertEquals("needle", snippet.substring(range))

        val long = "word ".repeat(40) + "needle" + " tail".repeat(60)
        val (cut, at) = searchSnippet(long, 200, 6)
        assertTrue(cut.startsWith("…word"))
        assertTrue(cut.endsWith("…"))
        assertEquals("needle", cut.substring(at))
        assertTrue(at.first <= SNIPPET_BEFORE + 1)
    }

    @Test
    fun `list rows label each match and mark it in its snippet`() {
        val messages = listOf(
            user("u1", "find the bug"),
            assistant("a1", thought(0, "maybe find it here"), tool("c1", "bash", """{"command":"grep find"}""", output = "no find\nfind")),
        )
        val matches = found(messages, "find")
        val list = ChatSearchList(messages.associateBy { it.id }, emptyMap(), searchNeedle("find"), showReasoning = true, directory = "/work")
        val rows = matches.map { list.row(it)!! }
        assertEquals(
            listOf(SearchRowKind.Tool, SearchRowKind.Tool, SearchRowKind.Tool, SearchRowKind.Thought, SearchRowKind.User),
            rows.map { it.kind },
        )
        assertEquals("Shell", rows.first().tool)
        rows.forEach { assertEquals("find", it.snippet.substring(it.highlight)) }
        // The second "find" of the output is marked, not the first.
        assertEquals("no find find".lastIndexOf("find"), rows.first().highlight.first)
    }

    @Test
    fun `a snippet of an answer shows its text without the Markdown around the match`() {
        fun plain(text: String, match: String): String {
            val (snippet, range) = searchSnippet(text, text.indexOf(match), match.length, markdown = true)
            assertEquals(match, snippet.substring(range))
            return snippet
        }
        assertEquals("the zebrafish (Danio rerio) grows", plain("the zebrafish (*Danio rerio*) grows", "Danio"))
        assertEquals("rename snake_case to camel", plain("rename `snake_case` to camel", "camel"))
        assertEquals("see the docs for more", plain("see [the docs](https://example.com/a) for more", "docs"))
        assertEquals("Title then a quote", plain("## Title\n> then a quote", "quote"))
        // A match inside markup keeps it: the highlight covers what was found.
        val (kept, range) = searchSnippet("a **bold** word", 2, 8, markdown = true)
        assertEquals("a **bold** word", kept)
        assertEquals("**bold**", kept.substring(range))
    }

    @Test
    fun `list rows of the history come from its index, with or without its texts`() {
        val older = listOf(user("h1", "find me in the history"), user("h2", "and find me too"))
        val history = ChatSearchHistory(maxChars = "find me in the history".length)
        history.add(entries(older, "find"))
        val snapshot = history.snapshot()
        // The newest page is read first: h2 kept its texts, h1 was over the budget and kept rows.
        assertTrue(snapshot.getValue("h2").texts != null)
        assertTrue(snapshot.getValue("h1").texts == null && snapshot.getValue("h1").rows != null)

        val list = ChatSearchList(emptyMap(), snapshot, searchNeedle("find"), showReasoning = true, directory = "/work")
        val rows = found(older, "find").map { list.row(it)!! }
        assertEquals(listOf("and find me too", "find me in the history"), rows.map { it.snippet })
        rows.forEach { assertEquals("find", it.snippet.substring(it.highlight)) }
        assertEquals(null, list.row(ChatSearchMatch("gone", found(older, "find").first().target, 0)))
    }
}
