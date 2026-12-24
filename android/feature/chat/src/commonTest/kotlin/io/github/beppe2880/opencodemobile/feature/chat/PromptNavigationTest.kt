package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.Message
import io.github.beppe2880.opencodemobile.core.domain.PromptSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptNavigationTest {

    private fun user(key: String) = ChatItem.User(key, "prompt $key", pending = false, attachments = 0)

    private fun text(key: String) = ChatItem.Text(key, "reply $key", streaming = false)

    /** p1, its reply in two rows, p2, its reply, p3, its reply. */
    private val items = listOf(user("p1"), text("a1"), text("b1"), user("p2"), text("a2"), user("p3"), text("a3"))
    private val rows = promptRows(items)

    @Test
    fun promptRowsAreTheIndicesOfThePrompts() {
        assertEquals(listOf(0, 3, 5), rows.toList())
        assertTrue(promptRows(listOf(text("a"))).isEmpty())
    }

    @Test
    fun previousSkipsTheRepliesInBetween() {
        // Reading the reply of p2: the previous prompt is p2 itself, the start of what is read.
        assertEquals(3, previousPromptRow(rows, promptBoundary(items, 4, 0, 10)))
        // With p2 at the top, the previous one is p1.
        assertEquals(0, previousPromptRow(rows, promptBoundary(items, 3, 0, 10)))
        // Above the first loaded prompt there is none: older pages are needed.
        assertNull(previousPromptRow(rows, promptBoundary(items, 0, 0, 10)))
    }

    @Test
    fun aPromptScrolledPastItsStartIsItsOwnPrevious() {
        assertEquals(3, previousPromptRow(rows, promptBoundary(items, 3, 50, 10)))
        // Within the slack it counts as at the top.
        assertEquals(0, previousPromptRow(rows, promptBoundary(items, 3, 5, 10)))
    }

    @Test
    fun nextIsThePromptAfterTheFirstVisibleRow() {
        assertEquals(3, nextPromptRow(rows, 0))
        assertEquals(3, nextPromptRow(rows, 2))
        assertEquals(5, nextPromptRow(rows, 3))
        // After the last prompt the button goes to the latest content.
        assertNull(nextPromptRow(rows, 5))
        assertNull(nextPromptRow(rows, 6))
    }

    @Test
    fun theRowsOfAReplyBelongToTheirPrompt() {
        assertEquals(0, promptRowAt(rows, 2))
        assertEquals(3, promptRowAt(rows, 4))
        assertEquals(5, promptRowAt(rows, 6))
        assertNull(promptRowAt(intArrayOf(2), 1))
    }

    @Test
    fun theToolbarAndSoTheChipsInItShowOnlyWhileReadingAboveTheBottom() {
        assertFalse(toolbarShown(following = true, searching = false, belowMatch = true))
        assertTrue(toolbarShown(following = false, searching = false, belowMatch = false))
        // With a search match shown, only while there is more below it.
        assertTrue(toolbarShown(following = false, searching = true, belowMatch = true))
        assertFalse(toolbarShown(following = false, searching = true, belowMatch = false))
    }

    @Test
    fun atTheLatestContentNoButtonShowsUnlessTheArrowsStayThere() {
        val away = ChatState().toolbarLook(idle = false, atLatest = true)
        assertFalse(railButtons(away, toolbar = true, reading = false, searching = false, hasNew = false).any)
        val kept = ChatState(promptArrowsAtBottom = true).toolbarLook(idle = false, atLatest = true)
        assertEquals(
            RailButtons(index = true, arrows = true, jump = false),
            railButtons(kept, toolbar = true, reading = false, searching = false, hasNew = false),
        )
    }

    @Test
    fun restingButtonsStillPointOutNewMessages() {
        val resting = ToolbarLook(idle = true)
        assertFalse(railButtons(resting, toolbar = true, reading = true, searching = false, hasNew = false).any)
        assertEquals(
            RailButtons(index = false, arrows = false, jump = true),
            railButtons(resting, toolbar = true, reading = true, searching = false, hasNew = true),
        )
    }

    @Test
    fun aSearchOrTheToolbarTurnedOffKeepOnlyTheWayBackDown() {
        val jump = RailButtons(index = false, arrows = false, jump = true)
        assertEquals(jump, railButtons(ToolbarLook(), toolbar = true, reading = true, searching = true, hasNew = false))
        assertEquals(jump, railButtons(ToolbarLook(), toolbar = false, reading = true, searching = false, hasNew = false))
        assertFalse(railButtons(ToolbarLook(), toolbar = false, reading = false, searching = false, hasNew = false).any)
    }

    @Test
    fun theToolbarNumbersThePromptBeingRead() {
        // Rows of the reply of p2 are read as prompt 2 of 3.
        assertEquals(2, promptsUpTo(rows, 4))
        assertEquals(1, promptsUpTo(rows, 0))
        assertEquals(3, promptsUpTo(rows, 6))
        // Above the first prompt there is no number.
        assertEquals(0, promptsUpTo(intArrayOf(2), 1))
    }

    @Test
    fun atTheLatestContentTheLastPromptIsTheOneBeingRead() {
        // The reply of p2 still shows above p3.
        val reading = promptAnchor(rows, first = 4, atLatest = true)
        assertEquals(3, promptsUpTo(rows, reading))
        assertNull(nextPromptRow(rows, reading))
        assertEquals(4, promptAnchor(rows, first = 4, atLatest = false))
        assertEquals(6, promptAnchor(rows, first = 6, atLatest = true))
        assertEquals(1, promptAnchor(intArrayOf(), first = 1, atLatest = true))
    }

    @Test
    fun theIndexMergesServerAndLoadedPromptsInSendingOrder() {
        val server = listOf(PromptSummary("m1", "first", 1), PromptSummary("m2", "second", 2))
        val local = listOf(Message.User("m2", 2, "second, as shown"), Message.User("m3", 3, "sent since"))
        val merged = mergePrompts(server, local, revertedFrom = null)
        assertEquals(listOf("m1", "m2", "m3"), merged.map { it.id })
        assertEquals("second, as shown", merged[1].text)
    }

    @Test
    fun undonePromptsAreNotListed() {
        val server = listOf(PromptSummary("m1", "first", 1), PromptSummary("m2", "second", 2), PromptSummary("m3", "third", 3))
        assertEquals(listOf("m1"), mergePrompts(server, emptyList(), revertedFrom = "m2").map { it.id })
    }

    @Test
    fun previewsAreOneShortLine() {
        assertEquals("fix the build and run tests", promptPreview("  fix the build\n\nand   run tests "))
        val long = "x".repeat(PROMPT_PREVIEW_CHARS + 20)
        assertEquals(PROMPT_PREVIEW_CHARS + 1, promptPreview(long).length)
        assertEquals("", promptPreview("  \n "))
    }

    @Test
    fun theHandleCountsRowsFromTopToBottom() {
        assertEquals(0f, scrollFraction(0, 0, 100, visible = 5, total = 105))
        assertEquals(0.5f, scrollFraction(50, 0, 100, visible = 5, total = 105))
        assertEquals(0.505f, scrollFraction(50, 50, 100, visible = 5, total = 105), 0.0001f)
        assertEquals(1f, scrollFraction(100, 0, 100, visible = 5, total = 105))
        // Fewer rows than fit on screen.
        assertEquals(1f, scrollFraction(3, 0, 100, visible = 5, total = 4))
    }

    @Test
    fun draggingTheHandleGoesBackToTheSameRow() {
        assertEquals(0 to 0f, scrollTarget(0f, visible = 5, total = 105))
        assertEquals(50, scrollTarget(0.5f, visible = 5, total = 105).first)
        val (index, part) = scrollTarget(scrollFraction(50, 50, 100, 5, 105), visible = 5, total = 105)
        assertEquals(50, index)
        assertEquals(0.5f, part, 0.01f)
        assertEquals(100, scrollTarget(1f, visible = 5, total = 105).first)
        assertEquals(0 to 0f, scrollTarget(0.7f, visible = 5, total = 0))
    }
}
