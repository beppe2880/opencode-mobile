package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The viewer turns pages with one finger, except while the image on screen is zoomed in. */
class ImagePreviewDialogTest {
    @get:Rule val compose = createComposeRule()

    private val pages = mutableListOf<Int>()

    private fun showViewer(index: Int = 0, onImageLongPress: ((Int) -> Unit)? = null) {
        val images = listOf(RED, GREEN, BLUE).mapIndexed { i, png ->
            PreviewImage("image$i.png", "data:image/png;base64,$png", messageId = "sample")
        }
        compose.setContent {
            OcTheme {
                ImagePreviewDialog(ImagePreview(images, index), onPage = { pages += it }, onDismiss = {}, onImageLongPress = onImageLongPress)
            }
        }
    }

    @Test
    fun swipingTurnsThePagesAndReportsThem() {
        showViewer(index = 1, onImageLongPress = { error("Swiping must not enter selection") })
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("2 / 3")

        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("3 / 3")

        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeRight() }
        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeRight() }
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("1 / 3")
        compose.waitForIdle()
        assertEquals(listOf(1, 2, 1, 0), pages)
    }

    @Test
    fun aZoomedImagePansInsteadOfTurningThePage() {
        showViewer(onImageLongPress = { error("Zooming must not enter selection") })
        // Images decode off the main thread; zoom acts on the decoded image.
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("image0.png").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_image_preview_page_0").performTouchInput { doubleClick() }
        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("1 / 3")

        // Back at full size, the same swipe turns the page.
        compose.onNodeWithTag("chat_image_preview_page_0").performTouchInput { doubleClick() }
        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("2 / 3")
    }

    @Test
    fun longPressTargetsTheCurrentImage() {
        val actions = mutableListOf<Int>()
        showViewer(index = 1, onImageLongPress = { actions += it })
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("image1.png").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_image_preview_page_1").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(listOf(1), actions) }
    }

    @Test
    fun longPressEntersSelectionWithoutOpeningTheActionsMenu() {
        showSelectionViewer(startSelecting = false)
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("first.png").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_image_preview_page_0").performTouchInput { longClick() }
        compose.onNodeWithTag("chat_image_actions_sheet").assertDoesNotExist()
        compose.onNodeWithTag("chat_image_selection_count").assertTextEquals("Selected: 1")
        compose.onNodeWithTag("chat_image_select_page_1").performClick()
        compose.onNodeWithTag("chat_image_selection_count").assertTextEquals("Selected: 2")
        compose.onNodeWithTag("chat_image_copy_selected").assertDoesNotExist()
    }

    @Test
    fun openingFromAChatLongPressStartsInSelection() {
        showSelectionViewer(startSelecting = true)
        compose.onNodeWithTag("chat_image_actions_sheet").assertDoesNotExist()
        compose.onNodeWithTag("chat_image_selection_count").assertTextEquals("Selected: 1")
        compose.onNodeWithTag("chat_image_copy_selected").assertExists()
    }

    @Test
    fun selectingByAccessibilityAndSharingPassesBothOriginalsToTheHost() {
        val exports = mutableListOf<Pair<ImageExportMode, List<PreviewImage>>>()
        showSelectionViewer(startSelecting = false) { images, mode -> exports += mode to images }
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("first.png").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("first.png").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithTag("chat_image_actions_sheet").assertDoesNotExist()
        compose.onNodeWithTag("chat_image_selection_count").assertTextEquals("Selected: 1")
        compose.onNodeWithTag("chat_image_select_page_1").performClick()
        compose.onNodeWithTag("chat_image_share_selected").performClick()
        compose.runOnIdle {
            val (mode, images) = exports.single()
            assertEquals(ImageExportMode.Share, mode)
            assertEquals(listOf("data:image/png;base64,$RED", "data:image/png;base64,$GREEN"), images.map { it.dataUri })
        }
    }

    @Test
    fun copyingInSelectionOnlyPassesTheSelectedOriginalToTheHost() {
        val exports = mutableListOf<Pair<ImageExportMode, List<PreviewImage>>>()
        showSelectionViewer(startSelecting = true) { images, mode -> exports += mode to images }
        compose.onNodeWithTag("chat_image_copy_selected").performClick()
        compose.runOnIdle {
            val (mode, images) = exports.single()
            assertEquals(ImageExportMode.Copy, mode)
            assertEquals("data:image/png;base64,$RED", images.single().dataUri)
        }
    }

    private fun showSelectionViewer(
        startSelecting: Boolean,
        onExportImages: suspend (List<PreviewImage>, ImageExportMode) -> Unit = { _, _ -> },
    ) {
        val preview = ImagePreview(
            listOf(
                PreviewImage("first.png", "data:image/png;base64,$RED", messageId = "sample"),
                PreviewImage("second.png", "data:image/png;base64,$GREEN", messageId = "sample"),
            ),
            startSelecting = startSelecting,
        )
        compose.setContent { OcTheme { ChatImagePreview(preview, onEvent = {}, onExportImages = onExportImages) } }
    }

    private companion object {
        const val RED = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEklEQVR4nGP4z8CAFWEXpZMEADMoL9HswQX5AAAAAElFTkSuQmCC"
        const val GREEN = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEElEQVR4nGNgaGDAjgZSAgAI/xgBDmQN5QAAAABJRU5ErkJggg=="
        const val BLUE = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEElEQVR4nGNgYPiPAw2gBADTeS/R6fwvzgAAAABJRU5ErkJggg=="
    }
}
