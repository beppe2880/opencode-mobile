package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import com.mikepenz.markdown.annotator.DefaultAnnotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import com.mikepenz.markdown.model.markdownAnnotator
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.MarkdownParser
import kotlin.test.Test
import kotlin.test.assertEquals

class TableCodeAnnotatorTest {
    private val code = SpanStyle(background = Color.Gray)

    private val table = """
        | Item | Result |
        | --- | --- |
        | Plain | hello |
        | Code | `hello` |
        | Path | `examples/mobile/src/screens/chat/ExampleScreen.kt` |
        | Literal | `` a ` b `` |
    """.trimIndent()

    private fun render(content: String, node: ASTNode): AnnotatedString {
        val annotator = tableCodeAnnotator(markdownAnnotator(), code)
        val settings = DefaultAnnotatorSettings(TextLinkStyles(), code, annotator, highlightSpanStyle = SpanStyle())
        return buildAnnotatedString { buildMarkdownAnnotatedString(content, node, settings) }
    }

    private fun ASTNode.all(): List<ASTNode> = listOf(this) + children.flatMap { it.all() }

    private fun cells(content: String): List<AnnotatedString> {
        val tree = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(content)
        return tree.all().filter { it.type == GFMTokenTypes.CELL }.map { render(content, it) }
    }

    @Test
    fun codeInACellStartsAtTheColumnEdge() {
        val values = cells(table).map { it.text.trim() }.chunked(2).associate { it[0] to it[1] }
        assertEquals("hello", values["Plain"])
        assertEquals("hello", values["Code"])
        assertEquals("examples/mobile/src/screens/chat/ExampleScreen.kt", values["Path"])
    }

    @Test
    fun codeInACellHasNoAddedSpaces() {
        val cell = cells(table).first { it.text.contains("examples/") }
        val styled = cell.spanStyles.single { it.item == code }
        assertEquals("examples/mobile/src/screens/chat/ExampleScreen.kt", cell.text.substring(styled.start, styled.end))
    }

    @Test
    fun literalBackticksStayInTheCode() {
        val cell = cells(table).first { it.text.contains("a ") }
        val styled = cell.spanStyles.single { it.item == code }
        assertEquals("a ` b", cell.text.substring(styled.start, styled.end).trim())
    }

    @Test
    fun codeInAParagraphKeepsItsPadding() {
        val content = "Run `hello` now"
        val paragraph = MarkdownParser(GFMFlavourDescriptor()).buildMarkdownTreeFromString(content)
            .all().first { it.type == MarkdownElementTypes.PARAGRAPH }
        assertEquals("Run  hello  now", render(content, paragraph).text)
    }
}
