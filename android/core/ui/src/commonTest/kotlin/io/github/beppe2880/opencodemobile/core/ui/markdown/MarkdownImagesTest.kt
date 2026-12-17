package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.model.markdownAnnotator
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarkdownImagesTest {
    private val image = "https://raw.githubusercontent.com/o/r/0123abc/450-light.png"

    private fun ASTNode.all(): List<ASTNode> = listOf(this) + children.flatMap { it.all() }

    private fun paragraphs(content: String): List<ASTNode> =
        MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(content).all().filter { it.type == MarkdownElementTypes.PARAGRAPH }

    private fun render(content: String, nodes: List<ASTNode>): AnnotatedString {
        val annotator = imageAnnotator(markdownAnnotator(), TextLinkStyles(), "Image")
        val settings = DefaultAnnotatorSettings(TextLinkStyles(), SpanStyle(), annotator, highlightSpanStyle = SpanStyle())
        return buildAnnotatedString { buildMarkdownAnnotatedString(content, nodes, settings) }
    }

    private fun describe(content: String, parts: List<ParagraphPart>?): List<String>? = parts?.map { part ->
        when (part) {
            is ParagraphPart.Text -> "text:" + render(content, part.nodes).text
            is ParagraphPart.Image -> "image:" + content.substring(part.node.startOffset, part.node.endOffset)
        }
    }

    @Test
    fun publicGitHubFilesLoadByThemselves() {
        assertEquals(ImageAccess.Automatic, imageAccessOf(image, canDownload = true))
        assertEquals(ImageAccess.Automatic, imageAccessOf("HTTPS://RAW.GITHUBUSERCONTENT.COM/o/r/main/a.png", canDownload = true))
        // A fragment is never sent.
        assertEquals(ImageAccess.Automatic, imageAccessOf("$image#light?mode", canDownload = true))
    }

    @Test
    fun otherHostsLoadOnlyOnTap() {
        assertEquals(ImageAccess.OnTap, imageAccessOf("https://example.com/a.png", canDownload = true))
        // Look-alike hosts and ports are not the trusted host.
        assertEquals(ImageAccess.OnTap, imageAccessOf("https://raw.githubusercontent.com.example.com/a.png", canDownload = true))
        assertEquals(ImageAccess.OnTap, imageAccessOf("https://raw.githubusercontent.com:8443/a.png", canDownload = true))
        // A query could identify the reader: even the trusted host waits for a tap.
        assertEquals(ImageAccess.OnTap, imageAccessOf("$image?token=abc", canDownload = true))
        assertEquals(ImageAccess.OnTap, imageAccessOf("https://raw.githubusercontent.com/o/r/main/a.png?#x", canDownload = true))
    }

    @Test
    fun unsafeWebAddressesAreOnlyOpened() {
        assertEquals(ImageAccess.OpenOnly, imageAccessOf("http://raw.githubusercontent.com/o/r/main/a.png", canDownload = true))
        assertEquals(ImageAccess.OpenOnly, imageAccessOf("https://user:secret@raw.githubusercontent.com/a.png", canDownload = true))
        assertEquals(ImageAccess.OpenOnly, imageAccessOf("https://evil.com\\@raw.githubusercontent.com/a.png", canDownload = true))
        assertEquals(ImageAccess.OpenOnly, imageAccessOf("https://raw.githubusercontent.com%2eevil.com/a.png", canDownload = true))
        assertEquals(ImageAccess.OpenOnly, imageAccessOf(image, canDownload = false))
    }

    @Test
    fun localAndRelativeImagesAreNeitherLoadedNorOpened() {
        listOf("file:///etc/passwd", "/tmp/a.png", "docs/a.png", "data:image/png;base64,AAAA", "content://x/y", "https:///a.png", "").forEach {
            assertEquals(ImageAccess.None, imageAccessOf(it, canDownload = true), it)
        }
    }

    @Test
    fun labelPrefersAltTextThenFileName() {
        assertEquals("Interactive review", imageLabelOf(" Interactive review ", image))
        assertEquals("450-light.png", imageLabelOf(null, image))
        assertEquals("450-light.png", imageLabelOf("", "$image?raw=1#top"))
        assertEquals("https://example.com", imageLabelOf(null, "https://example.com"))
    }

    @Test
    fun imageParagraphIsAnImage() {
        val content = "Before\n\n![Interactive review]($image)\n\n- item"
        val parts = paragraphs(content).map { describe(content, imageParagraphParts(it)) }
        assertEquals(listOf(null, listOf("image:![Interactive review]($image)"), null), parts)
    }

    @Test
    fun imageOnItsOwnLineSplitsTheParagraph() {
        val content = "Here is the review:\n![Interactive review]($image)\nAs you can see."
        assertEquals(
            listOf("text:Here is the review:", "image:![Interactive review]($image)", "text:As you can see."),
            describe(content, imageParagraphParts(paragraphs(content).single())),
        )
    }

    @Test
    fun imageBeforeAListInterruptingTheParagraph() {
        val content = "Look:\n![Interactive review]($image)\n- item"
        assertEquals(
            listOf("text:Look:", "image:![Interactive review]($image)"),
            describe(content, imageParagraphParts(paragraphs(content).first())),
        )
    }

    @Test
    fun imageWithinTextStaysInline() {
        val content = "See ![shot]($image) here"
        assertNull(imageParagraphParts(paragraphs(content).single()))
        assertNull(imageParagraphParts(paragraphs("Plain text\nwith **two** lines").single()))
        // An image nested in a link is not the paragraph's own: it stays inline.
        assertNull(imageParagraphParts(paragraphs("[![build](https://example.com/b.svg)](https://example.com/ci)").single()))
    }

    @Test
    fun inlineImageIsItsNameLinkingToTheImage() {
        val content = "See ![shot]($image) here"
        val text = render(content, paragraphs(content).single().children)
        assertEquals("See Image\u00A0shot here", text.text)
        val link = text.getLinkAnnotations(0, text.length).single()
        assertEquals(image, (link.item as LinkAnnotation.Url).url)
        assertEquals("shot", text.text.substring(link.start, link.end))
    }

    @Test
    fun inlineImageWithoutWebAddressIsNotALink() {
        val content = "See ![](docs/diagram.png) here"
        val text = render(content, paragraphs(content).single().children)
        assertEquals("See Image\u00A0docs/diagram.png here", text.text)
        assertTrue(text.getLinkAnnotations(0, text.length).isEmpty())
    }

    @Test
    fun imageInsideALinkKeepsTheLinkTarget() {
        val content = "[![build](https://example.com/badge.svg)](https://example.com/ci)"
        val text = render(content, paragraphs(content).single().children)
        val links = text.getLinkAnnotations(0, text.length)
        assertEquals(listOf("https://example.com/ci"), links.map { (it.item as LinkAnnotation.Url).url })
        assertTrue(text.text.endsWith("build"))
    }

    @Test
    fun hugeImagesAreRefusedAndLargeOnesDownsampled() {
        assertEquals(1, markdownImageSampleSize(1280, 800, 1600))
        assertEquals(1, markdownImageSampleSize(1600, 1600, 1600))
        assertEquals(2, markdownImageSampleSize(3200, 900, 1600))
        assertEquals(4, markdownImageSampleSize(4000, 3000, 1600))
        assertEquals(4, markdownImageSampleSize(1000, 6000, 1600))
        assertNull(markdownImageSampleSize(0, 10, 1600))
        assertNull(markdownImageSampleSize(50_000, 50_000, 1600))
    }

    private class Picture(val pixels: Long)

    private fun cache() = PixelBoundedCache<Picture>(100) { it.pixels }

    @Test
    fun cacheAlsoEvictsTinyImagesWhenThereAreTooMany() {
        val cache = cache()
        repeat(65) { cache.put("$it", Picture(1)) }
        assertEquals(64, cache.keys.size)
        assertNull(cache.get("0"))
    }

    @Test
    fun cacheEvictsWhenPixelBudgetIsExceeded() {
        val cache = cache()
        cache.put("a", Picture(40))
        cache.put("b", Picture(40))
        cache.put("c", Picture(40))
        assertEquals(listOf("b", "c"), cache.keys.toList())
        assertNull(cache.get("a"))
    }

    @Test
    fun cacheEvictsTheLeastRecentlyUsed() {
        val cache = cache()
        cache.put("a", Picture(40))
        cache.put("b", Picture(40))
        cache.get("a")
        cache.put("c", Picture(40))
        assertEquals(listOf("a", "c"), cache.keys.toList())
    }

    @Test
    fun cacheSkipsValuesLargerThanItsBudget() {
        val cache = cache()
        cache.put("a", Picture(40))
        cache.put("huge", Picture(101))
        assertNull(cache.get("huge"))
        assertEquals(listOf("a"), cache.keys.toList())
    }

    @Test
    fun replacingAValueFreesItsPixels() {
        val cache = cache()
        cache.put("a", Picture(60))
        cache.put("a", Picture(30))
        cache.put("b", Picture(70))
        assertEquals(listOf("a", "b"), cache.keys.toList())
    }
}
