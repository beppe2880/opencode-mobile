package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The row of running chips and prompt buttons above the message box keeps one look while scrolling. */
class BottomRowTest {
    @Test
    fun byDefaultTheChipsAreIconsAndTheArrowsShowOnlyWhileReading() {
        val chat = ChatState()
        assertTrue(chat.compactRunningChips)
        assertFalse(chat.promptArrowsAtBottom || chat.promptHideIdle)
        val settings = AppSettings()
        assertTrue(settings.compactRunningChips)
        assertFalse(settings.chatPromptArrowsAtBottom || settings.chatPromptHideIdle)
        assertFalse(chat.toolbarLook(idle = false, atLatest = true).arrows)
        assertTrue(chat.toolbarLook(idle = false, atLatest = false).arrows)
    }

    @Test
    fun theSettingKeepsTheArrowsAtTheLatestContentToo() {
        assertTrue(ChatState(promptArrowsAtBottom = true).toolbarLook(idle = false, atLatest = true).arrows)
    }

    @Test
    fun compactChipsStayIconsOnPhonesWhateverTheRoom() {
        assertFalse(chipsWorded(compact = true, rowWidth = 411.dp, room = 411.dp, needed = 100.dp))
        assertFalse(chipsWorded(compact = true, rowWidth = 599.dp, room = 500.dp, needed = 100.dp))
    }

    @Test
    fun onWideWindowsCompactChipsAreWordedOnlyIfTheyFitInEveryState() {
        // The room the toolbar's buttons may take in another state is kept for them.
        assertTrue(chipsWorded(compact = true, rowWidth = 760.dp, room = 560.dp, needed = 300.dp, reserve = 144.dp))
        assertFalse(chipsWorded(compact = true, rowWidth = 760.dp, room = 560.dp, needed = 450.dp, reserve = 144.dp))
    }

    @Test
    fun turnedOffTheChipsAreWordedWhereverTheyFitInEveryState() {
        assertTrue(chipsWorded(compact = false, rowWidth = 411.dp, room = 300.dp, needed = 150.dp, reserve = 96.dp))
        assertFalse(chipsWorded(compact = false, rowWidth = 411.dp, room = 300.dp, needed = 250.dp, reserve = 96.dp))
    }
}
