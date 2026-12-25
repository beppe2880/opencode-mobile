package io.github.beppe2880.opencodemobile.core.ui.components

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SafeSvgTest {

    private fun svg(content: String, attributes: String = "viewBox=\"0 0 8 8\"") = safeSvg("<svg $attributes>$content</svg>")

    @Test
    fun scriptsHandlersAndOutsideLinksAreLeftOut() {
        val safe = assertNotNull(
            svg(
                """<script>alert(1)</script><rect onload="x()" width="8" height="8"/><image href="https://example.com/a.png"/>""" +
                    """<use xlink:href="other.svg#a"/><foreignObject><p>hi</p></foreignObject><animate attributeName="x"/>""",
            ),
        )
        listOf("script", "alert", "onload", "example.com", "other.svg", "foreignObject", "animate").forEach { assertFalse(it in safe, it) }
        assertTrue("<rect width=\"8\" height=\"8\">" in safe)
    }

    @Test
    fun styleSheetsBecomeAttributes() {
        val safe = assertNotNull(
            svg(
                "<style>/* c */ .a, #b { fill: red; } @media (prefers-color-scheme: dark) { .a { fill: white } } path{fill:blue}</style>" +
                    "<path class=\"a\" style=\"stroke:none\"/><path id=\"b\"/>",
            ),
        )
        assertTrue("style=\"fill:blue;fill: red;stroke:none\"" in safe, safe)
        assertFalse("white" in safe)
        assertFalse("<style" in safe)
    }

    @Test
    fun theSizeBecomesTheViewBox() {
        assertTrue("viewBox=\"0 0 24.0 12.0\"" in svg("", "width=\"24px\" height=\"12\"")!!.replace("\"0 0 24 12\"", "\"0 0 24.0 12.0\""))
        assertNull(svg("", "width=\"100%\" height=\"100%\""))
    }

    @Test
    fun loopsAndMultiplyingReferencesAreRefused() {
        assertNull(svg("<g id=\"a\"><use href=\"#a\"/></g>"))
        assertNull(svg("<mask id=\"a\"><rect mask=\"url(#b)\"/></mask><mask id=\"b\"><rect mask=\"url('#a')\"/></mask>"))
        val levels = (1..20).joinToString("") { "<g id=\"l$it\"><use href=\"#l${it - 1}\"/><use href=\"#l${it - 1}\"/></g>" }
        assertNull(svg("<g id=\"l0\"><rect/></g>$levels"))
        assertNotNull(svg("<path id=\"p\"/><use href=\"#p\"/><use href=\"#p\"/>"))
        assertNull(svg("<g>".repeat(5_000) + "</g>".repeat(5_000)))
    }

    @Test
    fun malformedDocumentsAreRefused() {
        listOf("", "<svg", "<svg viewBox=\"0 0 1 1\">", "<svg viewBox=\"0 0 1 1\"><g></svg>", "<html></html>", "<svg a=>", "<svg/ >").forEach {
            assertNull(safeSvg(it), it)
        }
    }

    @Test
    fun dataUrlsAreReadInBothEncodings() {
        assertContentEquals("hi".encodeToByteArray(), dataUrl("data:image/png;base64,aGk=")?.second)
        val (type, bytes) = assertNotNull(dataUrl("data:image/SVG+xml;utf8,%3Csvg/>"))
        assertEquals("image/svg+xml", type)
        assertEquals("<svg/>", bytes.decodeToString())
        listOf("https://example.com/a.png", "data:image/png;base64,***", "data:image/png,%4", "data:image/png;base64,").forEach { assertNull(dataUrl(it), it) }
    }
}
