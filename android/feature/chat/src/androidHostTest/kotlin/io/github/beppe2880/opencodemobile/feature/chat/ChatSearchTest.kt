package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.NoticeKind
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSearchTest {

    private fun user(key: String, text: String, files: List<String> = emptyList()) =
        ChatItem.User(key, text, pending = false, attachments = 0, files = files)

    private fun reasoning(key: String, text: String) = ChatItem.Reasoning(key, text, streaming = false, durationMs = 1_000)

    private fun tool(callId: String, name: String, input: String, output: String? = null, error: String? = null) =
        Part.Tool(callId, name, ToolStatus.Completed, input, output = output, error = error)

    private fun ChatSearchMatch.text(text: String) = text.substring(range.first, range.last + 1)

    private fun found(items: List<ChatItem>, query: String) = findMatches(items, query).matches

    @Test
    fun `folding keeps the length and strips accents`() {
        assertEquals("cafe", foldForSearch("Café"))
        assertEquals("Café".length, foldForSearch("Café").length)
        assertEquals("nunez", foldForSearch("NÚÑEZ"))
        assertEquals("uber", foldForSearch("Über"))
        assertEquals("facade", foldForSearch("Façade"))
        assertEquals("smorrebrod", foldForSearch("Smørrebrød"))
        assertEquals("hello", foldForSearch("HELLO"))
        assertEquals("a b", foldForSearch("A B"))
    }

    @Test
    fun `the query ignores case and accents both ways`() {
        val items = listOf(user("u1", "The Café is open"), ChatItem.Text("t1", "cafe au lait", streaming = false))

        assertEquals(2, found(items, "cafe").size)
        assertEquals(2, found(items, "CAFÉ").size)
        assertEquals(2, found(items, "café").size)

        val accented = found(items, "cafe").first { it.rowKey == "u1" }
        assertEquals(SearchField.UserText, accented.field)
        assertEquals("Café", accented.text("The Café is open"))
        assertEquals(4..7, accented.range)
    }

    @Test
    fun `a shorter query finds nothing`() {
        val items = listOf(user("u1", "abc"))

        assertTrue(found(items, "a").isEmpty())
        assertTrue(found(items, "  ").isEmpty())
        assertTrue(found(items, "").isEmpty())
        assertEquals(1, found(items, " ab ").size)
    }

    @Test
    fun `matches come newest first, and last in a text first`() {
        val items = listOf(
            user("u1", "needle one"),
            ChatItem.Text("t1", "needle two, needle three", streaming = false),
        )

        val matches = found(items, "needle")

        assertEquals(listOf("t1", "t1", "u1"), matches.map { it.rowKey })
        assertEquals(listOf(1, 0, 0), matches.map { it.occurrence })
        assertTrue(matches[0].range.first > matches[1].range.first)
    }

    @Test
    fun `occurrences are numbered per text`() {
        val items = listOf(user("u1", "hay hay hay"))

        val matches = found(items, "hay")

        assertEquals(listOf(2, 1, 0), matches.map { it.occurrence })
        assertEquals(listOf(8, 4, 0), matches.map { it.range.first })
    }

    @Test
    fun `prompt files are searched`() {
        val items = listOf(user("u1", "look at this", files = listOf("/repo/main.kt")))

        val match = found(items, "main").single()

        assertEquals(SearchField.File, match.field)
        assertEquals(0, match.fieldIndex)
        assertEquals("main", match.text("/repo/main.kt"))
        assertTrue(match.reveal.isEmpty())
    }

    @Test
    fun `thoughts are found with the keys of the row and of the thought`() {
        val thoughts = ChatItem.Thoughts(
            "thoughts-1",
            listOf(reasoning("a1/reasoning-0", "first plan"), reasoning("a1/reasoning-1", "second plan")),
        )

        val matches = found(listOf(thoughts), "plan")

        assertEquals(2, matches.size)
        assertEquals(1, matches[0].fieldIndex)
        assertEquals(setOf("t:thoughts-1", "r:a1/reasoning-1"), matches[0].reveal)
        assertEquals(setOf("t:thoughts-1", "r:a1/reasoning-0"), matches[1].reveal)
    }

    @Test
    fun `a single thought needs its own row open`() {
        val match = found(listOf(reasoning("a1/reasoning-0", "plan")), "plan").single()

        assertEquals(setOf("r:a1/reasoning-0"), match.reveal)
    }

    @Test
    fun `tool input, output and error need the group and the tool row open`() {
        val tools = ChatItem.Tools(
            "tools-a1/1",
            listOf(
                tool("1", "read", """{"filePath":"/a/notes.md"}""", output = "read the notes"),
                tool("2", "bash", """{"command":"ls"}""", error = "ls failed"),
            ),
        )

        val input = found(listOf(tools), "notes.md").single()
        assertEquals(SearchField.ToolInput, input.field)
        assertEquals(0, input.fieldIndex)
        assertEquals(setOf("g:tools-a1/1", "o:tools-a1/1#0"), input.reveal)
        assertEquals("notes.md", input.text("""{"filePath":"/a/notes.md"}"""))

        val output = found(listOf(tools), "the notes").single()
        assertEquals(SearchField.ToolOutput, output.field)
        assertEquals(setOf("g:tools-a1/1", "o:tools-a1/1#0"), output.reveal)

        val error = found(listOf(tools), "failed").single()
        assertEquals(SearchField.ToolError, error.field)
        assertEquals(1, error.fieldIndex)
        assertEquals(setOf("g:tools-a1/1", "o:tools-a1/1#1"), error.reveal)
    }

    @Test
    fun `a tool title is listed by the folded group`() {
        val tools = ChatItem.Tools("tools-a1/1", listOf(tool("1", "bash", """{"command":"ls"}""")))

        val match = found(listOf(tools), "shell").single()

        assertEquals(SearchField.ToolName, match.field)
        assertTrue(match.reveal.isEmpty())
    }

    @Test
    fun `thinking and tools inside an activity carry the activity key too`() {
        val activity = ChatItem.Activity(
            "activity-1",
            listOf(
                reasoning("a1/reasoning-0", "plan it"),
                ChatItem.Tools("tools-a1/1", listOf(tool("1", "bash", """{"command":"make"}""", output = "built"))),
            ),
        )

        val thought = found(listOf(activity), "plan").single()
        assertEquals(SearchField.Reasoning, thought.field)
        assertEquals(setOf("a:activity-1", "r:a1/reasoning-0"), thought.reveal)

        val output = found(listOf(activity), "built").single()
        assertEquals(SearchField.ToolOutput, output.field)
        assertEquals(0, output.fieldIndex)
        assertEquals(setOf("a:activity-1", "g:tools-a1/1", "o:tools-a1/1#0"), output.reveal)
    }

    @Test
    fun `shell commands and output are searched`() {
        val shell = ChatItem.Shell("s1", "git status", "on branch main", "completed", "0")

        assertEquals(SearchField.ShellCommand, found(listOf(shell), "status").single().field)
        assertEquals(SearchField.ShellOutput, found(listOf(shell), "branch").single().field)
    }

    @Test
    fun `a compaction summary needs the notice open`() {
        val notice = ChatItem.Notice("n1", NoticeKind.Compaction, "the summary")
        val other = ChatItem.Notice("n2", NoticeKind.Error, "the error")

        assertEquals(setOf("n:n1"), found(listOf(notice), "summary").single().reveal)
        assertTrue(found(listOf(other), "error").single().reveal.isEmpty())
    }

    @Test
    fun `more matches than the cap keeps the newest ones`() {
        val items = (0 until MAX_SEARCH_MATCHES + 51).map { i -> ChatItem.Text("t$i", "hit", streaming = false) }

        val result = findMatches(items, "hit")

        assertEquals(MAX_SEARCH_MATCHES, result.matches.size)
        assertTrue(result.capped)
        // The newest rows are listed, oldest first dropped.
        assertEquals("t${MAX_SEARCH_MATCHES + 50}", result.matches.first().rowKey)
        assertEquals("t51", result.matches.last().rowKey)
        assertTrue(result.matches.none { it.rowKey == "t50" })
    }

    @Test
    fun `exactly the cap lists every match`() {
        val items = (0 until MAX_SEARCH_MATCHES).map { i -> ChatItem.Text("t$i", "hit", streaming = false) }

        val result = findMatches(items, "hit")

        assertEquals(MAX_SEARCH_MATCHES, result.matches.size)
        assertFalse(result.capped)
    }

    @Test
    fun `the footer and the working row are not searched`() {
        val footer = ChatItem.Footer(
            key = "footer-1",
            agent = "needle",
            model = "needle",
            provider = "needle",
            durationMs = 1_000,
            tokensPerSecond = null,
            cost = 0.0,
            copyText = "needle needle",
            interrupted = false,
        )

        assertTrue(found(listOf(footer, ChatItem.Working()), "needle").isEmpty())
    }
}
