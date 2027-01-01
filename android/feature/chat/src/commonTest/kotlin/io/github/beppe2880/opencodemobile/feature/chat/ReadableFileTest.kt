package io.github.beppe2880.opencodemobile.feature.chat

import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReadableFileTest {
    private val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 13, 0xFF.toByte(), 0xD8.toByte())

    private fun latin1(text: String) = ByteArray(text.length) { text[it].code.toByte() }

    private fun sent(bytes: ByteArray, name: String, mime: String = "application/octet-stream"): ByteArray {
        val ready = readableFile(bytes, mime, name) as PickedFile.Ready
        return Base64.Default.decode(ready.attachment.uri.substringAfter(";base64,"))
    }

    private fun archive(page: ByteArray, headers: String = "Content-Type: text/html\r\nContent-Transfer-Encoding: binary", image: Boolean = true): ByteArray {
        val top = "From: <Saved by Blink>\r\nSnapshot-Content-Location: https://example.com/trip\r\nMIME-Version: 1.0\r\n" +
            "Content-Type: multipart/related;\r\n\ttype=\"text/html\";\r\n\tboundary=\"----Part--x----\"\r\n\r\n\r\n"
        val marker = "------Part--x----"
        val picture = if (image) latin1("$marker\r\nContent-Type: image/png\r\n\r\n") + png + latin1("\r\n") else ByteArray(0)
        return latin1("$top$marker\r\n$headers\r\n\r\n") + page + latin1("\r\n") + picture + latin1("$marker--\r\n")
    }

    @Test
    fun utf8TextAndModelMediaAreSentUnchanged() {
        val text = "Perché no? 日本語 \u001B[31mred".encodeToByteArray()
        assertContentEquals(text, sent(text, "notes.txt"))
        assertContentEquals(png, sent(png, "shot.bin"))
        val pdf = latin1("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\u0000")
        assertContentEquals(pdf, sent(pdf, "a.pdf", "application/pdf"))
        val sound = byteArrayOf(0x49, 0x44, 0x33, 0, 0xFF.toByte())
        assertContentEquals(sound, sent(sound, "a.mp3"))
        assertContentEquals(ByteArray(0), sent(ByteArray(0), "empty.txt"))
    }

    @Test
    fun textInAnotherEncodingBecomesUtf8() {
        val page = "<html><head><meta charset=\"%\"></head><p>Perch\u00E9 \u0093s\u00EC\u0094</p>"
        assertContains(sent(latin1(page.replace("%", "iso-8859-1")), "a.html", "text/html").decodeToString(), "Perché \u201Csì\u201D")
        assertEquals("caffè", sent(latin1("caff\u00E8"), "a.txt").decodeToString())
        // "Привет" in Windows-1251.
        val russian = latin1("<?xml version=\"1.0\" encoding=\"windows-1251\"?><a>\u00CF\u00F0\u00E8\u00E2\u00E5\u00F2</a>")
        assertContains(sent(russian, "a.xml").decodeToString(), "Привет")
        val utf16 = latin1("\u00FF\u00FE") + "città".flatMap { listOf(it.code.toByte(), (it.code shr 8).toByte()) }.toByteArray()
        assertEquals("città", sent(utf16, "a.txt").decodeToString())
    }

    @Test
    fun utf8WithADamagedCharacterStaysUtf8() {
        val bytes = "città perché più così già però".encodeToByteArray() + latin1("\u00E8 end")
        assertEquals("città perché più così già però\uFFFD end", sent(bytes, "a.txt").decodeToString())
    }

    @Test
    fun whatTheModelWouldNotSeeIsUnsupported() {
        assertEquals(PickedFile.Unsupported("a.zip"), readableFile(latin1("PK\u0003\u0004\u0000\u0000\u00FF"), "application/zip", "a.zip"))
        assertEquals(PickedFile.Unsupported("nul.txt"), readableFile(latin1("a\u0000b"), "text/plain", "nul.txt"))
        // Cyrillic with no encoding named: a guess would send the wrong letters.
        assertEquals(PickedFile.Unsupported("ru.txt"), readableFile(latin1("\u00CF\u00F0\u00E8\u00E2\u00E5\u00F2"), "text/plain", "ru.txt"))
    }

    @Test
    fun aWebArchiveBecomesItsPage() {
        val page = "<html><head><title>Trip</title><style>p{}</style></head><body><div class=\"x\"><p>Perché</p></div></body></html>"
        val file = readableFile(archive(page.encodeToByteArray()), "multipart/related", "My trip.mht") as PickedFile.Ready

        assertEquals("My trip.mht", file.pageOnlyOf)
        assertEquals("My trip.html", file.attachment.name)
        val text = Base64.Default.decode(file.attachment.uri.substringAfter(";base64,")).decodeToString()
        assertContains(text, "Source: https://example.com/trip")
        assertContains(text, "<title>Trip</title>")
        assertContains(text, "<p>Perché</p>")
        assertFalse("p{}" in text || "class" in text || "PNG" in text)
    }

    @Test
    fun archivePartsAreDecoded() {
        val quoted = latin1("<p>Perch=E9 a very =\r\nlong line</p>")
        assertContains(
            webArchivePage(archive(quoted, "Content-Type: text/html; charset=\"windows-1252\"\r\nContent-Transfer-Encoding: quoted-printable")).orEmpty(),
            "<p>Perché a very long line</p>",
        )
        val encoded = Base64.Mime.encode("<p>${"città ".repeat(30)}</p>".encodeToByteArray()).encodeToByteArray()
        assertContains(
            webArchivePage(archive(encoded, "content-type: text/html; charset=utf-8\r\ncontent-transfer-encoding: base64", image = false)).orEmpty(),
            "città città",
        )
        val nested = latin1("--in\r\nContent-Type: text/html\r\n\r\n<p>Inside</p>\r\n--in--")
        assertContains(webArchivePage(archive(nested, "Content-Type: multipart/alternative; boundary=in")).orEmpty(), "<p>Inside</p>")
    }

    @Test
    fun brokenOrOtherFilesAreNotArchives() {
        assertNull(webArchivePage("About multipart/related files".encodeToByteArray()))
        assertNull(webArchivePage(archive("<div></div>".encodeToByteArray())))
        val whole = archive("<p>Hi</p>".encodeToByteArray())
        for (size in 0..whole.size) webArchivePage(whole.copyOf(size))
    }

    @Test
    fun lightHtmlLeavesOutDecorationsInsideALine() {
        assertEquals(
            "<p>Sunlight came</p>",
            lightHtml("""<p>Sunlight<span aria-hidden="true" style="font-size:0">f<span>s</span>x</span> came</p>"""),
        )
        assertEquals("<p>Behind a dialog</p>", lightHtml("""<div aria-hidden="true"><p>Behind a dialog</p></div>"""))
        assertEquals("<p>Kept text</p>", lightHtml("""<p>Kept<span aria-hidden="true"> text</p>"""))
    }

    @Test
    fun lightHtmlKeepsWhatIsSaid() {
        val html = """<!DOCTYPE html><!-- x --><div class="a"><svg><path d="M0"/></svg><h1 id="t" title="a > b">One   two</h1>
            <a class="l" href="https://example.com/?a=1">link</a><a href="javascript:x()">no</a><img src="data:image/png;base64,AA"><img src="cid:1" alt="A cat">
            <template shadowrootmode="open"><span>shadow</span></template><script>if (a < b) "</p>"</script></div><pre>  a
              b</pre>1 < 2"""
        val light = lightHtml(html)
        assertContains(light, "<h1 title=\"a > b\">One two</h1>")
        assertContains(light, "<a href=\"https://example.com/?a=1\">link</a><a>no</a><img alt=\"A cat\">")
        assertContains(light, "shadow")
        assertContains(light, "<pre>  a\n              b</pre>1 < 2")
        assertTrue(listOf("svg", "path", "script", "div", "class", "data:", "x -->").none { it in light })
    }
}
