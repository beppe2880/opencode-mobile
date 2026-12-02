package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.ImageAttachment
import io.github.beppe2880.opencodemobile.core.domain.ToolFile
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
    fun everyImageOfTheTranscriptCanBeSelectedInOrder() {
        val image = ImageAttachment("a.png", "image/png", null)
        val items = listOf(
            ChatItem.User("u1", "", pending = false, attachments = 2, images = listOf(image, image)),
            ChatItem.Tools(
                "t1",
                emptyList(),
                media = listOf(
                    ToolMedia("a1", "c1", 0, ToolFile("data:image/png;base64,", "image/png", "shot.png")),
                    ToolMedia("a1", "c1", 1, ToolFile("data:text/plain;base64,QQ==", "text/plain", "notes.txt")),
                ),
            ),
            ChatItem.User("local-0", "", pending = true, attachments = 1, images = listOf(image)),
        )
        assertEquals(
            listOf(ChatImageRef.Prompt("u1", 0), ChatImageRef.Prompt("u1", 1), ChatImageRef.Tool("a1", "c1", 0)),
            selectableImages(items),
        )
    }
}
