package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The viewer turns pages with one finger, except while the image on screen is zoomed in; its ⋮
 * copies or shares the image on screen. Images are selected in the transcript, not here.
 */
class ImagePreviewDialogTest {
    @get:Rule val compose = createComposeRule()

    private val pages = mutableListOf<Int>()

    private fun showViewer(index: Int = 0) {
        val images = listOf(RED, GREEN, BLUE).mapIndexed { i, png ->
            PreviewImage("image$i.png", "data:image/png;base64,$png", messageId = "sample")
        }
        compose.setContent {
            OcTheme {
                ImagePreviewDialog(ImagePreview(images, index), onPage = { pages += it }, onDismiss = {})
            }
        }
    }

    @Test
    fun swipingTurnsThePagesAndReportsThem() {
        showViewer(index = 1)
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
        showViewer()
        // Images decode off the main thread; zoom acts on the decoded image.
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("image0.png").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_image_preview_page_0").performTouchInput { doubleClick() }
        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("1 / 3")

        // Back at full size, the swipe turns the page again.
        compose.onNodeWithTag("chat_image_preview_page_0").performTouchInput { doubleClick() }
        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("2 / 3")
    }

    @Test
    fun aLongPressInTheViewerDoesNotSelectOrOpenTheActions() {
        showChatViewer()
        compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription("first.png").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_image_preview_page_0").performTouchInput { longClick() }
        compose.onNodeWithTag("chat_image_actions_sheet").assertDoesNotExist()
        compose.onNodeWithTag("chat_image_preview_position").assertTextEquals("1 / 2")
    }

    @Test
    fun sharingFromTheActionsPassesTheOriginalAndClosesTheSheet() {
        val exports = mutableListOf<Pair<ImageExportMode, List<PreviewImage>>>()
        showChatViewer { images, mode -> exports += mode to images }
        compose.onNodeWithTag("chat_image_preview_pager").performTouchInput { swipeLeft() }
        compose.onNodeWithTag("chat_image_actions_button").performClick()
        compose.onNodeWithTag("chat_image_share").performClick()
        compose.runOnIdle {
            val (mode, images) = exports.single()
            assertEquals(ImageExportMode.Share, mode)
            assertEquals("data:image/png;base64,$GREEN", images.single().dataUri)
        }
        compose.onNodeWithTag("chat_image_actions_sheet").assertDoesNotExist()
    }

    @Test
    fun copyingFromTheActionsPassesTheImageOnScreen() {
        val exports = mutableListOf<Pair<ImageExportMode, List<PreviewImage>>>()
        showChatViewer { images, mode -> exports += mode to images }
        compose.onNodeWithTag("chat_image_actions_button").performClick()
        compose.onNodeWithTag("chat_image_copy").performClick()
        compose.runOnIdle {
            val (mode, images) = exports.single()
            assertEquals(ImageExportMode.Copy, mode)
            assertEquals("data:image/png;base64,$RED", images.single().dataUri)
        }
    }

    @Test
    fun composerImagesHaveNoActions() {
        val preview = ImagePreview(listOf(PreviewImage("draft.png", "data:image/png;base64,$RED")))
        compose.setContent { OcTheme { ChatImagePreview(preview, onEvent = {}, onExportImages = { _, _ -> }) } }
        compose.onNodeWithTag("chat_image_preview_close").assertExists()
        compose.onNodeWithTag("chat_image_actions_button").assertDoesNotExist()
    }

    @Test
    fun selectingInTheTranscriptTogglesImagesForAccessibility() {
        var selected by mutableStateOf(setOf(0))
        val item = ChatItem.User(
            "msg_1", "", pending = false, attachments = 2,
            images = listOf(ImageAttachment("first.png", "image/png", "data:image/png;base64,$RED"), ImageAttachment(null, "image/png", null)),
        )
        compose.setContent {
            OcTheme {
                UserBubble(item, onOpenImage = { selected = if (it in selected) selected - it else selected + it }, selectedImages = selected)
            }
        }
        compose.onNodeWithTag("chat_user_image_msg_1_0").assertIsToggleable().assertIsOn().assertContentDescriptionEquals("first.png")
        compose.onNodeWithTag("chat_user_image_msg_1_1").assertIsToggleable().assertIsOff()
        // An image without a name is not announced as an action.
        compose.onNodeWithTag("chat_user_image_msg_1_1").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        compose.onNodeWithTag("chat_user_image_msg_1_1").performClick()
        compose.runOnIdle { assertEquals(setOf(0, 1), selected) }
        compose.onNodeWithTag("chat_user_image_msg_1_1").assertIsOn()
    }

    @Test
    fun groupButtonTargetsOnlyTheMessageItBelongsTo() {
        val first = ChatImageRef.Prompt("first", 0)
        val second = ChatImageRef.Prompt("first", 1)
        val older = ChatImageRef.Prompt("older", 0)
        val image = ImageAttachment("sample.png", "image/png", "data:image/png;base64,$RED")
        val item = ChatItem.User("first", "", pending = false, attachments = 2, images = listOf(image, image))
        val events = mutableListOf<ChatEvent>()
        var selection by mutableStateOf<Set<ChatImageRef>>(setOf(first, older))
        compose.setContent {
            OcTheme {
                val state = ChatState(items = listOf(item), imageSelection = selection)
                Column {
                    ImageSelectionTopBar(state, onEvent = {})
                    TranscriptItem(item, state, onEvent = { event ->
                        events += event
                        if (event is ChatEvent.SelectMessageImages && event.messageId == "first") {
                            selection = if (event.all) selection + setOf(first, second) else selection - setOf(first, second)
                        }
                    }, onCopy = {}, cache = rememberMarkdownCache())
                }
            }
        }
        compose.onNodeWithTag("chat_image_select_all").assertDoesNotExist()
        val groupButton = compose.onNodeWithTag("chat_image_group_toggle_first")
        groupButton.assertIsToggleable().assertIsOff().assertContentDescriptionEquals("Select all images in this message").performClick()
        compose.onNodeWithTag("chat_user_image_first_1").assertIsOn()
        groupButton.assertIsOn().assertContentDescriptionEquals("Deselect all images in this message").performClick()
        groupButton.assertIsOff()
        compose.onNodeWithTag("chat_user_image_first_0").assertIsOff()
        compose.runOnIdle {
            assertEquals(setOf(older), selection)
            assertEquals(listOf(ChatEvent.SelectMessageImages("first", true), ChatEvent.SelectMessageImages("first", false)), events)
        }
    }

    @Test
    fun theSelectionViewerTogglesAThumbnailAndShowsIt() {
        val events = mutableListOf<ChatEvent>()
        val refs = listOf(ChatImageRef.Prompt("m1", 0), ChatImageRef.Tool("a1", "c1", 0))
        val preview = ImagePreview(
            listOf(
                PreviewImage("first.png", "data:image/png;base64,$RED", messageId = "m1"),
                PreviewImage("second.png", "data:image/png;base64,$GREEN", messageId = "a1"),
            ),
            selectable = refs,
        )
        val outsideViewer = ChatImageRef.Prompt("older", 0)
        compose.setContent {
            OcTheme {
                ChatImagePreview(preview, onEvent = { events += it }, onExportImages = { _, _ -> }, selection = setOf(refs[0], outsideViewer))
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("1 selected").fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Select all (2)").fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("1 / 2").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_image_actions_button").assertDoesNotExist()
        compose.onNodeWithTag("chat_image_select_page_0").assertIsOn()
        compose.onNodeWithTag("chat_image_viewer_copy").assertExists()
        compose.onNodeWithTag("chat_image_select_page_1").assertIsOff().performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(listOf<ChatEvent>(ChatEvent.ToggleImage(refs[1])), events.filterIsInstance<ChatEvent.ToggleImage>()) }
        compose.waitUntil(5_000) { compose.onAllNodesWithText("2 / 2").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("chat_image_viewer_share").performClick()
        compose.onNodeWithTag("chat_image_viewer_close").performClick()
        compose.runOnIdle {
            assertEquals(ChatEvent.ExportSelectedImages(ImageExportMode.Share), events.first { it is ChatEvent.ExportSelectedImages })
            assertEquals(ChatEvent.ClosePreview, events.last())
        }
    }

    private fun showChatViewer(onExportImages: suspend (List<PreviewImage>, ImageExportMode) -> Unit = { _, _ -> }) {
        val preview = ImagePreview(
            listOf(
                PreviewImage("first.png", "data:image/png;base64,$RED", messageId = "sample"),
                PreviewImage("second.png", "data:image/png;base64,$GREEN", messageId = "sample"),
            ),
        )
        compose.setContent { OcTheme { ChatImagePreview(preview, onEvent = {}, onExportImages = onExportImages) } }
    }

    private companion object {
        const val RED = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEklEQVR4nGP4z8CAFWEXpZMEADMoL9HswQX5AAAAAElFTkSuQmCC"
        const val GREEN = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEElEQVR4nGNgaGDAjgZSAgAI/xgBDmQN5QAAAABJRU5ErkJggg=="
        const val BLUE = "iVBORw0KGgoAAAANSUhEUgAAAAgAAAAGCAIAAABxZ0isAAAAEElEQVR4nGNgYPiPAw2gBADTeS/R6fwvzgAAAABJRU5ErkJggg=="
    }
}
