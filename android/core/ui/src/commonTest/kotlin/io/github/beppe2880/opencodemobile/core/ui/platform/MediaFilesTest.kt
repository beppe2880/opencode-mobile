package io.github.beppe2880.opencodemobile.core.ui.platform

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class MediaFilesTest {

    @Test
    fun exportedNamesAreSafeAndKeepOrGainAnExtension() {
        assertEquals("report.pdf", mediaFileName("/srv/docs/report.pdf", "application/pdf"))
        assertEquals("clip.mp4", mediaFileName("clip", "video/mp4"))
        assertEquals("photo.jpg", mediaFileName("photo", "image/jpeg"))
        assertEquals("a_b_c.png", mediaFileName("a:b*c.png", "image/png"))
        assertEquals("file", mediaFileName("///", ""))
    }

    @Test
    fun inlineContentDecodesBase64AndPlainPayloads() {
        assertContentEquals(byteArrayOf(1, 2, 3), inlineMediaBytes("data:application/octet-stream;base64,AQID"))
        assertContentEquals("hi".encodeToByteArray(), inlineMediaBytes("data:text/plain,hi"))
    }
}
