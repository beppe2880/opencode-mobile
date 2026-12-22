package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.Part
import io.github.beppe2880.opencodemobile.core.domain.ToolStatus
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TranscriptChangesTest {
    private fun tool(status: ToolStatus, vararg diffs: FileDiff) = Part.Tool("c", "edit", status, "{}", diffs = diffs.toList())

    private fun answer(id: String, vararg parts: Part) = Message.Assistant(id, 0, "build", ModelRef("p", "m"), parts.toList())

    private val written = FileDiff("/w/a.txt", FileDiff.WRITTEN, 2, 0, "@@ -0,0 +1,2 @@\n+one\n+two")
    private val edited = FileDiff("/w/a.txt", "modified", 1, 1, "Index: /w/a.txt\n--- /w/a.txt\n+++ /w/a.txt\n@@ -1,2 +1,2 @@\n-one\n+uno\n two\n")
    private val other = FileDiff("/w/b.txt", "modified", 1, 0, "@@ -1 +1,2 @@\n b\n+c")

    @Test
    fun editsOfOneFileAddUpWithoutRepeatedHeaders() {
        val messages = listOf(
            Message.User("u1", 0, "write"),
            answer("a1", tool(ToolStatus.Completed, written)),
            Message.User("u2", 0, "change"),
            answer("a2", tool(ToolStatus.Completed, edited), tool(ToolStatus.Completed, other)),
        )
        val files = transcriptChanges(messages, lastTurn = false)
        assertEquals(listOf("/w/a.txt", "/w/b.txt"), files.map { it.path })
        val a = files.first()
        assertEquals(3 to 1, a.additions to a.deletions)
        assertEquals(FileDiff.WRITTEN, a.status)
        assertEquals("@@ -0,0 +1,2 @@\n+one\n+two\n@@ -1,2 +1,2 @@\n-one\n+uno\n two", a.patch)
        assertTrue(UnifiedDiff.parse(a.patch).none { it.text.startsWith("--") || it.text.startsWith("++") })
    }

    @Test
    fun lastTurnKeepsOnlyEditsAfterTheLastPromptAndSkipsUnfinishedTools() {
        val messages = listOf(
            Message.User("u1", 0, "write"),
            answer("a1", tool(ToolStatus.Completed, written)),
            Message.User("u2", 0, "change"),
            answer("a2", tool(ToolStatus.Completed, other), tool(ToolStatus.Error, edited), tool(ToolStatus.Running, edited)),
        )
        assertEquals(listOf(other), transcriptChanges(messages, lastTurn = true))
    }
}
