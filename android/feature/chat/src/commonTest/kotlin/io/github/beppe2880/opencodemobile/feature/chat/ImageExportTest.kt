package io.github.beppe2880.opencodemobile.feature.chat

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ImageExportTest {
    @Test
    fun exportKeepsTheOriginalBytesAndNormalizesTheMime() {
        val (type, bytes) = PreviewImage("source.png", "data:image/jpg;base64,AQIDBA==").originalImage()
        assertEquals("image/jpeg", type.mime)
        assertContentEquals(byteArrayOf(1, 2, 3, 4), bytes)
        assertEquals("1-source.jpg", imageExportName("source.png", 0, type))
    }

    @Test
    fun wrappedBase64HasTheSameBytesInThePreviewAndExport() {
        val uri = "data:image/png;base64, AQID\r\nBA==\t"
        val expected = byteArrayOf(1, 2, 3, 4)
        assertContentEquals(expected, decodeImageDataUri(uri, maxBytes = 4))
        assertContentEquals(expected, PreviewImage("source.png", uri).originalImage().second)
        assertFailsWith<IllegalArgumentException> { decodeImageDataUri(uri, maxBytes = 3) }
    }

    @Test
    fun exportNamesCannotEscapeTheCacheAndDuplicateNamesStayDistinct() {
        val type = checkNotNull(imageFileType("data:image/png;base64,AA=="))
        assertEquals("1-image.png", imageExportName("../..", 0, type))
        assertEquals("2-photo.png", imageExportName("C:\\secret\\photo.png", 1, type))
        assertEquals("3-photo.png", imageExportName("photo.png", 2, type))
    }

    @Test
    fun rejectsMissingMalformedAndNonImagePayloads() {
        for (uri in listOf(null, "data:text/plain;base64,AA==", "data:image/png;base64,", "data:image/png;base64,????", "image/png,AA==")) {
            assertFailsWith<IllegalArgumentException> { PreviewImage(null, uri).originalImage() }
        }
    }

    @Test
    fun selectionNeverCrossesMessagesEvenWhenTheViewerDoes() {
        val preview = ImagePreview(
            listOf(
                PreviewImage("one.png", null, messageId = "first"),
                PreviewImage("two.png", null, messageId = "second"),
                PreviewImage("three.png", null, messageId = "first"),
                PreviewImage("draft.png", null),
            ),
        )
        assertEquals(listOf(0, 2), preview.selectionPages(2))
        assertEquals(listOf(1), preview.selectionPages(1))
        assertTrue(preview.selectionPages(3).isEmpty())
        assertTrue(preview.selectionPages(-1).isEmpty())
    }
}
