package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.RunningCounts
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Real Compose layout: growing a single row must not move the paragraph being read. */
class TranscriptScrollTest {
    @get:Rule val compose = createComposeRule()

    private var state by mutableStateOf(chat(60))
    private lateinit var list: LazyListState
    private val events = mutableListOf<ChatEvent>()
    private var viewportHeight by mutableStateOf(450.dp)
    private var viewportWidth by mutableStateOf(600.dp)

    @Test
    fun growingResponseKeepsReadingPositionAndShowsNewContent() {
        showTranscript()
        readEarlier()
        assertReadingStaysStill { state = chat(70) }
        compose.onNodeWithTag("chat_new_messages_button").assertExists()
    }

    @Test
    fun atBottomFollowsGrowthWithinTheSameRow() {
        showTranscript()
        assertAtBottom()
        repeat(3) { update { state = chat(65 + it * 5) }; assertAtBottom() }
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
        // The toolbar stays at the latest content (default), where its jump has nothing to do.
        compose.onNodeWithTag("chat_jump_latest_button").assertIsNotEnabled()
    }

    @Test
    fun theToolbarTakesItsOwnSpaceUnderTheTranscript() {
        showTranscript()
        // At the latest content too by default, so nothing moves when reading starts.
        compose.onNodeWithTag("chat_prompt_nav").assertExists()
        compose.onNodeWithTag("chat_previous_prompt_button").assertExists()
        readEarlier()
        compose.waitForIdle()
        val transcript = compose.onNodeWithTag("chat_transcript").fetchSemanticsNode().boundsInRoot
        val toolbar = compose.onNodeWithTag("chat_prompt_nav").fetchSemanticsNode().boundsInRoot
        assertTrue("The toolbar covers the transcript", toolbar.top >= transcript.bottom - 1f)
        compose.onNodeWithTag("chat_jump_latest_button").assertIsEnabled().performClick()
        compose.waitForIdle()
        assertAtBottom()
        compose.onNodeWithTag("chat_jump_latest_button").assertIsNotEnabled()
    }

    @Test
    fun withoutArrowsAtTheBottomTheToolbarShowsOnlyWhileReading() {
        state = chat(60).copy(promptArrowsAtBottom = false)
        showTranscript()
        compose.onNodeWithTag("chat_prompt_nav").assertDoesNotExist()
        readEarlier()
        compose.onNodeWithTag("chat_prompt_nav").assertExists()
        compose.onNodeWithTag("chat_jump_latest_button").performClick()
        compose.waitForIdle()
        assertAtBottom()
        compose.onNodeWithTag("chat_prompt_nav").assertDoesNotExist()
    }

    @Test
    fun theListButtonSitsByTheArrowsOrBeforeTheCounters() {
        state = chat(60).copy(initialCounts = RunningCounts(commands = 10, agents = 2))
        showTranscript()
        fun left(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.left
        // On the end side by default: the counters keep their place on the start side.
        assertTrue(left("chat_prompt_index_button") > left("running_chip_agents"))
        update { state = state.copy(promptIndexEnd = false) }
        assertTrue(left("chat_prompt_index_button") < left("running_chip_shells"))
        update { state = state.copy(promptIndexButton = false, promptJumpLatest = false) }
        compose.onNodeWithTag("chat_prompt_index_button").assertDoesNotExist()
        compose.onNodeWithTag("chat_jump_latest_button").assertDoesNotExist()
        compose.onNodeWithTag("chat_previous_prompt_button").assertExists()
    }

    @Test
    fun wordedCountersShowInTheToolbarWhenThereIsRoomAndTurnCompactTogetherWhenNot() {
        state = chat(60).copy(initialCounts = RunningCounts(commands = 10, agents = 2), compactRunningChips = true)
        showTranscript()
        fun width(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.width
        val compactShells = width("running_chip_shells")
        val compactAgents = width("running_chip_agents")
        update { state = state.copy(compactRunningChips = false) }
        assertTrue("Worded counters stayed compact", width("running_chip_shells") > compactShells)
        // Too narrow for words beside the buttons: both turn compact again, on the same row.
        update { viewportWidth = 300.dp }
        assertEquals(compactShells, width("running_chip_shells"), 1f)
        assertEquals(compactAgents, width("running_chip_agents"), 1f)
        val toolbar = compose.onNodeWithTag("chat_prompt_nav").fetchSemanticsNode().boundsInRoot
        assertTrue(toolbar.height <= 50 * compose.density.density)
    }

    @Test
    fun idleButtonsRestAfterTheDefaultWaitAndComeBackWithTheNextScrollWhileTheCountersStay() {
        state = chat(60).copy(initialCounts = RunningCounts(commands = 10, agents = 2))
        showTranscript()
        readEarlier()
        // The clock moves only when told, so the wait is measured from turning hiding on.
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { state = state.copy(promptHideIdle = true) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("chat_previous_prompt_button").assertExists()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("chat_previous_prompt_button").assertExists()
        // 0.8 s by default.
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("chat_previous_prompt_button").assertDoesNotExist()
        compose.onNodeWithTag("running_chip_shells").assertExists()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("chat_transcript").performTouchInput { swipeDown() }
        compose.waitForIdle()
        compose.onNodeWithTag("chat_previous_prompt_button").assertExists()
    }

    @Test
    fun aLongerWaitKeepsTheButtonsUntilItEnds() {
        state = chat(60)
        showTranscript()
        readEarlier()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { state = state.copy(promptHideIdle = true, promptHideIdleMs = 3_000) }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(2_500)
        compose.onNodeWithTag("chat_previous_prompt_button").assertExists()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("chat_previous_prompt_button").assertDoesNotExist()
        // A shorter wait applies at once: the buttons show and rest after it.
        compose.runOnUiThread { state = state.copy(promptHideIdleMs = 300) }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("chat_previous_prompt_button").assertExists()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("chat_previous_prompt_button").assertDoesNotExist()
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun runningChipsJoinThePromptButtonsInOneToolbarRow() {
        state = chat(60).copy(initialCounts = RunningCounts(commands = 10, agents = 2))
        showTranscript()
        // The toolbar holds the chips at the latest content too (default).
        compose.onNodeWithTag("running_chip_shells").assertExists()
        readEarlier()
        val toolbar = compose.onNodeWithTag("chat_prompt_nav").fetchSemanticsNode().boundsInRoot
        val density = compose.density.density
        assertTrue("The toolbar grew taller than one row", toolbar.height <= 50 * density)
        listOf("running_chip_shells", "running_chip_agents", "chat_prompt_index_button", "chat_previous_prompt_button", "chat_jump_latest_button")
            .forEach { tag ->
                val bounds = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot
                assertTrue("$tag is not in the toolbar row", bounds.top >= toolbar.top - 1f && bounds.bottom <= toolbar.bottom + 1f)
            }
        // No prompt to count in this chat: the index button is its icon alone, no "All prompts" text.
        compose.onNodeWithTag("chat_prompt_position", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("running_chip_shells").performClick()
        compose.runOnIdle { assertTrue(ChatEvent.ShowRunningList(RunningGroup.Commands) in events) }
    }

    @Test
    fun aNarrowToolbarKeepsTheCountsAndDropsTheIndexLabel() {
        viewportWidth = 320.dp
        state = chat(60).copy(initialCounts = RunningCounts(commands = 10, agents = 2))
        showTranscript()
        readEarlier()
        compose.onNodeWithTag("running_chip_shells").assertExists()
        compose.onNodeWithTag("running_chip_agents").assertExists()
        compose.onNodeWithTag("chat_prompt_index_button").assertExists()
        compose.onNodeWithTag("chat_prompt_position", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun withTheToolbarOffOnlyTheSmallJumpToLatestShows() {
        state = chat(60).copy(promptToolbar = false, initialCounts = RunningCounts(commands = 10, agents = 2))
        showTranscript()
        readEarlier()
        compose.onNodeWithTag("chat_prompt_nav").assertDoesNotExist()
        compose.onNodeWithTag("chat_previous_prompt_button").assertDoesNotExist()
        // The chips stay in the bottom area.
        compose.onNodeWithTag("running_chip_shells").assertDoesNotExist()
        compose.onNodeWithTag("chat_jump_latest_button").performClick()
        compose.waitForIdle()
        assertAtBottom()
        compose.onNodeWithTag("chat_jump_latest_button").assertDoesNotExist()
    }

    @Test
    fun restingAtTheLatestOfALongChatMovesNothing() = assertRestingAtTheLatestMovesNothing(chat(60))

    @Test
    fun restingAtTheLatestOfAShortChatMovesNothing() = assertRestingAtTheLatestMovesNothing(chat(1))

    /** Pinned to the latest content with hiding on and no counters: the buttons float and fade, nothing moves. */
    private fun assertRestingAtTheLatestMovesNothing(chat: ChatState) {
        state = chat.copy(promptHideIdle = true)
        showTranscript()
        assertAtBottom()
        // No row is taken from the transcript: the buttons float at the bottom end.
        compose.onNodeWithTag("chat_prompt_nav").assertDoesNotExist()
        compose.onNodeWithTag("chat_prompt_nav_floating").assertExists()
        val height = transcriptHeight()
        val end = lastRowEnd()
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("chat_prompt_nav_floating").assertDoesNotExist()
        compose.onNodeWithTag("chat_prompt_nav").assertDoesNotExist()
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
        assertEquals("The transcript changed height", height, transcriptHeight(), 1f)
        assertEquals("The last row moved", end, lastRowEnd())
        // The list following new content is not the user: the buttons keep resting.
        compose.runOnUiThread { state = state.copy(items = chat(70).items) }
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("chat_prompt_nav_floating").assertDoesNotExist()
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
        assertEquals(height, transcriptHeight(), 1f)
        compose.mainClock.autoAdvance = true
        assertAtBottom()
    }

    @Test
    fun comingBackToTheLatestKeepsTheRowSteadyWhileTheButtonsRest() {
        state = chat(60).copy(promptHideIdle = true)
        showTranscript()
        val fullHeight = transcriptHeight()
        readEarlier()
        compose.onNodeWithTag("chat_prompt_nav").assertExists()
        repeat(4) { compose.onNodeWithTag("chat_transcript").performTouchInput { swipeUp() } }
        compose.waitForIdle()
        assertAtBottom()
        val height = transcriptHeight()
        assertEquals("Returning to the latest left an empty toolbar", fullHeight, height, 1f)
        val end = lastRowEnd()
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("chat_prompt_nav").assertDoesNotExist()
        compose.onNodeWithTag("chat_previous_prompt_button").assertDoesNotExist()
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
        assertEquals("The transcript changed height", height, transcriptHeight(), 1f)
        assertEquals("The last row moved", end, lastRowEnd())
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun withHidingOffTheRowStaysAtTheLatest() {
        state = chat(60)
        showTranscript()
        compose.onNodeWithTag("chat_prompt_nav").assertExists()
        compose.onNodeWithTag("chat_prompt_nav_floating").assertDoesNotExist()
    }

    @Test
    fun atTheBottomTheCounterIsTheLastPromptWhateverTheHeight() {
        // The end of the third reply still shows above the fourth prompt.
        state = prompts(4)
        showTranscript()
        assertAtBottom()
        compose.runOnIdle { assertTrue(list.firstVisibleItemIndex < state.items.lastIndex - 1) }
        assertPosition("4 / 4")
        compose.onNodeWithTag("chat_next_prompt_button").assertIsNotEnabled()
        // As the keyboard does, opening and closing.
        update { viewportHeight = 200.dp }
        assertAtBottom()
        assertPosition("4 / 4")
        update { viewportHeight = 450.dp }
        assertPosition("4 / 4")
        compose.onNodeWithTag("chat_next_prompt_button").assertIsNotEnabled()
        // Previous goes to the prompt above what is on screen, and earlier messages count as before.
        compose.onNodeWithTag("chat_previous_prompt_button").performClick()
        compose.runOnIdle {
            assertEquals(ChatEvent.PreviousPrompt(state.items[list.firstVisibleItemIndex].key), events.last { it is ChatEvent.PreviousPrompt })
        }
        compose.onNodeWithTag("chat_transcript").performTouchInput { swipeDown() }
        compose.waitForIdle()
        compose.runOnIdle { assertTrue(list.canScrollForward) }
        compose.onNodeWithTag("chat_next_prompt_button").assertIsEnabled()
    }

    private fun assertPosition(text: String) =
        compose.onNodeWithTag("chat_prompt_index_button").assertContentDescriptionContains(text, substring = true)

    private fun transcriptHeight() = compose.onNodeWithTag("chat_transcript").fetchSemanticsNode().boundsInRoot.height

    private fun lastRowEnd() = compose.runOnIdle { list.layoutInfo.visibleItemsInfo.last().let { it.offset + it.size } }

    @Test
    fun atBottomFollowsNewRowsAndViewportChanges() {
        showTranscript()
        update { state = state.copy(items = state.items + ChatItem.Text("next", "Another response", true)) }
        assertAtBottom()
        update { viewportHeight = 300.dp }
        assertAtBottom()
        update { viewportHeight = 450.dp }
        assertAtBottom()
    }

    @Test
    fun viewportChangesDoNotResumeFollowingWhileReading() {
        showTranscript()
        readEarlier()
        update { viewportHeight = 300.dp }
        compose.runOnIdle { assertTrue(list.canScrollForward) }
        assertReadingStaysStill { state = chat(70) }
        compose.onNodeWithTag("chat_new_messages_button").assertExists()
    }

    @Test
    fun shellOutputUpdatesBelowReadingPositionAreFlaggedWithoutMovingText() {
        state = chat(60).copy(items = chat(60).items + ChatItem.Shell("shell", "test", "Initial output", "running", null))
        showTranscript()
        readEarlier()
        assertReadingStaysStill {
            state = state.copy(items = chat(60).items + ChatItem.Shell("shell", "test", "More output\n".repeat(20), "running", null))
        }
        compose.onNodeWithTag("chat_new_messages_button").assertExists()
    }

    @Test
    fun jumpToLatestResumesFollowing() {
        showTranscript()
        readEarlier()
        update { state = chat(65) }
        compose.onNodeWithTag("chat_new_messages_button").performClick()
        compose.waitForIdle()
        assertAtBottom()
        update { state = chat(70) }
        assertAtBottom()
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
    }

    @Test
    fun manuallyReturningToBottomResumesFollowing() {
        showTranscript()
        readEarlier()
        update { state = chat(62) }
        repeat(4) { compose.onNodeWithTag("chat_transcript").performTouchInput { swipeUp() } }
        compose.waitForIdle()
        assertAtBottom()
        update { state = chat(70) }
        assertAtBottom()
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
    }

    @Test
    fun appendingAnotherRowDoesNotMoveReadingPosition() {
        showTranscript()
        readEarlier()
        assertReadingStaysStill { state = state.copy(items = state.items + ChatItem.Text("next", "Another response", true)) }
        compose.onNodeWithTag("chat_new_messages_button").assertExists()
    }

    @Test
    fun loadingOlderHistoryKeepsAnchorAndDoesNotCountAsNewContent() {
        showTranscript()
        readEarlier()
        assertReadingStaysStill { state = state.copy(loadingOlder = true) }
        assertReadingStaysStill {
            state = state.copy(loadingOlder = false, items = listOf(ChatItem.Text("older", "Older history", false)) + state.items)
        }
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
    }

    @Test
    fun completionDoesNotJumpToBottomWhileReading() {
        showTranscript()
        readEarlier()
        assertReadingStaysStill {
            state = state.copy(running = false, items = listOf((state.items.single() as ChatItem.Text).copy(streaming = false)))
        }
        compose.runOnIdle { assertTrue(list.canScrollForward) }
    }

    @Test
    fun savedReadingPositionIsRestoredAfterSwitchingSessions() {
        showTranscript()
        readEarlier()
        val saved = events.filterIsInstance<ChatEvent.ScrollMoved>().last().anchor!!
        update { state = chat(5).copy(sessionId = "another-session") }
        assertAtBottom()
        update { state = chat(60).copy(savedScroll = saved) }
        compose.runOnIdle {
            assertEquals(saved.offset, list.firstVisibleItemScrollOffset)
            assertTrue(list.canScrollForward)
        }
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
    }

    @Test
    fun unreadIndicatorDoesNotLeakIntoAnotherSession() {
        showTranscript()
        readEarlier()
        update { state = chat(70) }
        compose.onNodeWithTag("chat_new_messages_button").assertExists()
        update { state = chat(5).copy(sessionId = "another-session") }
        assertAtBottom()
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
    }

    @Test
    fun switchingSessionsWithIdenticalRowsStillStartsAtTheBottom() {
        showTranscript()
        readEarlier()
        update { state = state.copy(sessionId = "identical-content") }
        assertAtBottom()
    }

    @Test
    fun missingSavedAnchorFallsBackToLatest() {
        state = chat(60).copy(savedScroll = ScrollMemory.Anchor("removed", 200))
        showTranscript()
        assertAtBottom()
    }

    @Test
    fun initialServerSyncIsNotReportedAsNewContent() {
        state = chat(60).copy(synced = false, savedScroll = ScrollMemory.Anchor("answer", 100))
        showTranscript()
        update { state = chat(70).copy(savedScroll = state.savedScroll) }
        compose.onNodeWithTag("chat_new_messages_button").assertDoesNotExist()
    }

    @Test
    fun olderHistoryIsRequestedOnlyNearTheTop() {
        state = rows(1..60)
        showTranscript()
        compose.runOnIdle { assertFalse(events.any { it == ChatEvent.LoadOlder }) }
        compose.onNodeWithTag("chat_transcript").performTouchInput { swipeDown() }
        update { state = state.copy(savedScroll = ScrollMemory.Anchor("row-1", 0), sessionId = "top-session") }
        compose.runOnIdle { assertTrue(events.any { it == ChatEvent.LoadOlder }) }
    }

    @Test
    fun olderHistoryIsRequestedAgainWhileTheUserStaysAtTheTop() {
        state = rows(1..60).copy(savedScroll = ScrollMemory.Anchor("row-1", 0))
        showTranscript()
        compose.runOnIdle { assertEquals(1, events.count { it == ChatEvent.LoadOlder }) }
        update { state = state.copy(loadingOlder = true) }
        // A short page leaves the user near the top: the next one is asked for without scrolling.
        update { state = state.copy(loadingOlder = false, items = rows(-2..60).items) }
        compose.runOnIdle { assertEquals(2, events.count { it == ChatEvent.LoadOlder }) }
    }

    @Test
    fun olderPageArrivingAtTheTopKeepsTheRowBeingRead() {
        state = rows(1..60).copy(savedScroll = ScrollMemory.Anchor("row-12", 0))
        showTranscript()
        // Scrolled to the very top by the user, as when reaching the oldest loaded row.
        repeat(6) { compose.onNodeWithTag("chat_transcript").performTouchInput { swipeDown() } }
        compose.waitForIdle()
        compose.runOnIdle { assertFalse(list.canScrollBackward) }
        update { state = state.copy(loadingOlder = true) }
        compose.runOnIdle { assertEquals("row-1", list.layoutInfo.visibleItemsInfo.first().key) }
        val before = compose.onNodeWithText("Reading paragraph 1. A finished message.", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        update { state = state.copy(loadingOlder = false, items = rows(-39..60).items) }
        val after = compose.onNodeWithText("Reading paragraph 1. A finished message.", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        assertEquals("The row being read moved when the older page arrived", before, after, 1f)
    }

    private fun readEarlier() {
        compose.onNodeWithTag("chat_transcript").performTouchInput { swipeDown() }
        compose.waitForIdle()
        compose.runOnIdle { assertTrue("Gesture must move away from the bottom", list.canScrollForward) }
    }

    private fun assertReadingStaysStill(change: () -> Unit) {
        val paragraph = compose.onAllNodes(hasText("Reading paragraph", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes().first { it.boundsInRoot.height > 20 && it.boundsInRoot.top > 40 }
        val text = paragraph.config[SemanticsProperties.Text].single().text
        val before = paragraph.boundsInRoot.top
        update(change)
        val after = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        assertEquals("The paragraph being read moved when content changed", before, after, 1f)
    }

    private fun update(change: () -> Unit) {
        compose.runOnIdle(change)
        compose.waitForIdle()
    }

    private fun assertAtBottom() = compose.runOnIdle { assertFalse("Transcript must follow the latest content", list.canScrollForward) }

    private fun showTranscript() {
        compose.setContent {
            OcTheme {
                list = key(state.sessionId) { rememberLazyListState() }
                Box(Modifier.height(viewportHeight).width(viewportWidth)) {
                    Transcript(state, events::add, {}, list, rememberMarkdownCache())
                }
            }
        }
        compose.waitForIdle()
    }

    private companion object {
        fun rows(range: IntRange) = chat(60).copy(
            hasOlder = true,
            items = range.map { ChatItem.Text("row-$it", "Reading paragraph $it. A finished message.", false) },
        )

        /** [count] prompts, each with a reply taller than half the viewport but the last, which is short. */
        fun prompts(count: Int) = chat(1).copy(
            running = false,
            items = (1..count).flatMap { n ->
                val reply = (1..if (n == count) 2 else 12).joinToString("\n\n") { "Reply $n, paragraph $it." }
                listOf(ChatItem.User("p$n", "Prompt $n", pending = false, attachments = 0), ChatItem.Text("r$n", reply, false))
            },
        )

        fun chat(paragraphs: Int) = ChatState(
            sessionId = "scroll-regression",
            loading = false,
            synced = true,
            running = true,
            hasOlder = false,
            // Hiding when idle is on by default: these tests turn it on when they time it.
            promptHideIdle = false,
            items = listOf(
                ChatItem.Text(
                    "answer",
                    (1..paragraphs).joinToString("\n\n") {
                        "Reading paragraph $it. Stable text for the scrolling regression."
                    },
                    true,
                ),
            ),
        )
    }
}
