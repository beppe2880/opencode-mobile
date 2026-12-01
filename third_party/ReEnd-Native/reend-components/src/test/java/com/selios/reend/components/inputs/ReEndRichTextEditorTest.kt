package com.selios.reend.components.inputs

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndRichTextEditorTest {

    @Test
    fun `inline formatting wraps the selection and moves the cursor`() {
        val initial = TextFieldValue("hello world", TextRange(6, 11))
        val result = applyInlineFormatting(initial, "**", "**", "bold")

        assertEquals("hello **world**", result.text)
        assertEquals(13, result.selection.min)
        assertEquals(13, result.selection.max)
    }

    @Test
    fun `inline formatting inserts the placeholder without selection`() {
        val result = applyInlineFormatting(TextFieldValue("", TextRange.Zero), "*", "*", "italic")

        assertEquals("*italic*", result.text)
        assertEquals(7, result.selection.min)
    }

    @Test
    fun `block formatting inserts on a new line`() {
        val initial = TextFieldValue("intro", TextRange(5))
        val result = applyBlockFormatting(initial, "# Heading 1")

        assertEquals("intro\n# Heading 1\n", result.text)
        assertEquals(18, result.selection.min)
    }

    @Test
    fun `block formatting at line start does not add a blank line`() {
        val initial = TextFieldValue("", TextRange.Zero)
        val result = applyBlockFormatting(initial, "> Quote")

        assertEquals("> Quote\n", result.text)
        assertEquals(8, result.selection.min)
    }

    @Test
    fun `markdown parser mirrors the React block rules`() {
        val blocks = parseReEndMarkdown(
            """
            # Mission
            ## Objectives
            ### Detail
            - Secure
            - Extract
            1. One
            2. Two
            > Quote
            ---
            Body line one
            body line two
            """.trimIndent(),
        )

        assertEquals(10, blocks.size)
        assertTrue(blocks[0] is MdBlock.Heading)
        assertEquals(1, (blocks[0] as MdBlock.Heading).level)
        assertEquals(2, (blocks[1] as MdBlock.Heading).level)
        assertEquals(3, (blocks[2] as MdBlock.Heading).level)
        assertEquals(false, (blocks[3] as MdBlock.ListItem).ordered)
        assertEquals(true, (blocks[5] as MdBlock.ListItem).ordered)
        assertTrue(blocks[7] is MdBlock.Quote)
        assertTrue(blocks[8] is MdBlock.Divider)
        assertTrue(blocks[9] is MdBlock.Paragraph)
    }

    @Test
    fun `consecutive paragraph lines collapse into one paragraph`() {
        val blocks = parseReEndMarkdown("first line\nsecond line\n\nnew paragraph")
        assertEquals(2, blocks.size)
        assertEquals("first line second line", (blocks[0] as MdBlock.Paragraph).inline)
        assertEquals("new paragraph", (blocks[1] as MdBlock.Paragraph).inline)
    }
}
