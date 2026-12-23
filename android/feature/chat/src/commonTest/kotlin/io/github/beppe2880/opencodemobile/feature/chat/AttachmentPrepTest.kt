package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.ImageQuality
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AttachmentPrepTest {
    private fun variant(size: Int, mime: String = "image/jpeg") = ImageVariant(ByteArray(size), mime, "shot.jpg", 10, 10)

    private val shot = PromptAttachment("data:image/png;base64,AA==", "shot.png", "image/png")
    private val log = PromptAttachment("data:text/plain;base64,QQ==", "log.txt", "text/plain")
    private val mention = PromptAttachment("file:///p/A.kt", "A.kt", mention = "@A.kt")

    @Test
    fun captionsFollowTheTextNumberedInSendingOrder() {
        val attachments = listOf(mention, shot, log.copy(caption = "Build output"), shot.copy(uri = "data:b", name = "b.png", caption = " Zoomed "))

        assertEquals(
            "Check @A.kt\n\n[File 2: log.txt] Build output\n[Image 3: b.png] Zoomed",
            promptWithCaptions("Check @A.kt", attachments),
        )
        assertEquals("[Image 1: shot.png] Only this", promptWithCaptions("", listOf(shot.copy(caption = "Only this"))))
        assertEquals("Plain", promptWithCaptions("Plain", listOf(shot, shot.copy(caption = "  "))))
    }

    @Test
    fun movingAnUploadKeepsMentionsInPlace() {
        val second = shot.copy(uri = "data:second", name = "second.png")
        val list = listOf(shot, mention, second)

        assertEquals(listOf(second, mention, shot), list.moveUpload(second.uri, -1))
        assertSame(list, list.moveUpload(shot.uri, -1))
        assertSame(list, list.moveUpload("missing", 1))
    }

    @Test
    fun qualitiesOverTheLimitAreLeftOutAndCompressionNeverGrows() {
        val huge = variant(AttachmentLimits.MAX_BYTES + 1)
        val picked = pickedImageOf(huge, variant(100), variant(150))!!

        assertFalse(ImageQuality.Original in picked.variants)
        assertSame(picked.variant(ImageQuality.Optimized), picked.variant(ImageQuality.Compressed))
        assertSame(picked.variant(ImageQuality.Optimized), picked.variant(ImageQuality.Original))
        assertNull(pickedImageOf(variant(10), null, variant(5)))
        assertNull(pickedImageOf(null, huge, null))
    }

    @Test
    fun onlyImagesOfSafePixelCountsAreDecodedWhole() {
        assertTrue(AttachmentLimits.originalDecodable(4000, 3000))
        assertFalse(AttachmentLimits.originalDecodable(4000, 3001))
        // Overflows as an Int product; unknown sizes are never decoded whole.
        assertFalse(AttachmentLimits.originalDecodable(100_000, 100_000))
        assertFalse(AttachmentLimits.originalDecodable(0, 10))
        assertFalse(AttachmentLimits.originalDecodable(-1, -1))
    }

    @Test
    fun theAttachmentCarriesOnlyTheChosenBytes() {
        val picked = PickedImage(
            mapOf(
                ImageQuality.Original to ImageVariant(byteArrayOf(1, 2, 3), "image/png", "a.png", 3, 1),
                ImageQuality.Optimized to ImageVariant(byteArrayOf(4), "image/jpeg", "a.jpg", 1, 1),
            ),
        )

        assertEquals(PromptAttachment("data:image/png;base64,AQID", "a.png", "image/png"), picked.attachment(ImageQuality.Original))
        assertEquals("Hi", picked.attachment(ImageQuality.Optimized, "Hi").caption)
        assertEquals("data:image/jpeg;base64,BA==", picked.attachment(ImageQuality.Compressed).uri)
        assertTrue(ComposerImage(picked).available(ImageQuality.Original))
        assertFalse(ComposerImage(pickedImageOf(null, variant(20), variant(10))!!).available(ImageQuality.Original))
    }

    @Test
    fun theSizeOfADataUriIsItsDecodedLength() {
        assertEquals(3L, dataUriSize("data:image/png;base64,AQID"))
        assertEquals(1L, dataUriSize("data:image/jpeg;base64,BA=="))
        assertNull(dataUriSize("file:///p/a.png"))
    }

    @Test
    fun aModelWithoutImageInputIsFlaggedOnlyWithImages() {
        val ref = ModelRef("text", "local")
        val textOnly = ModelInfo(ref, "Text", "local", null, 8_000, false, emptyList(), 0, true, "active")
        val state = ChatState(model = ref, models = listOf(textOnly))

        assertFalse(state.imagesUnsupported)
        assertFalse(state.copy(attachments = listOf(log)).imagesUnsupported)
        assertTrue(state.copy(attachments = listOf(shot)).imagesUnsupported)
        assertTrue(state.copy(pickedImages = listOf(shot)).imagesUnsupported)
        assertFalse(state.copy(attachments = listOf(shot), models = listOf(textOnly.copy(supportsImages = true))).imagesUnsupported)
        // An unknown model is not flagged.
        assertFalse(state.copy(attachments = listOf(shot), models = emptyList()).imagesUnsupported)
    }
}
