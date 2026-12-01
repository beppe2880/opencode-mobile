package com.selios.reend.components.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndProseTest {

    @Test
    fun `inline parser splits plain text and backticked code`() {
        val spans = reEndParseInlineCode("Instala `reend-foundation` y usa `ReEndTheme`.")

        assertEquals(
            listOf(
                ReEndInlineSpan.Text("Instala "),
                ReEndInlineSpan.Code("reend-foundation"),
                ReEndInlineSpan.Text(" y usa "),
                ReEndInlineSpan.Code("ReEndTheme"),
                ReEndInlineSpan.Text("."),
            ),
            spans,
        )
    }

    @Test
    fun `inline parser keeps unmatched and empty backticks literal`() {
        assertEquals(
            listOf(ReEndInlineSpan.Text("a ` b")),
            reEndParseInlineCode("a ` b"),
        )
        assertEquals(
            listOf(ReEndInlineSpan.Text("a `` b")),
            reEndParseInlineCode("a `` b"),
        )
    }

    @Test
    fun `inline parser handles empty input`() {
        assertTrue(reEndParseInlineCode("").isEmpty())
    }

    @Test
    fun `prose parser reads headings, paragraphs, lists and code`() {
        val blocks = reEndParseProse(
            """
            # Título
            Primer párrafo con `code`.
            Sigue en la misma línea lógica.

            ## Sección
            - Uno
            - Dos

            ```kotlin
            val x = 1
            ```
            ### Detalle
            Cierre.
            """.trimIndent(),
        )

        assertEquals(7, blocks.size)
        assertEquals(ReEndProseBlock.Heading("Título", 1), blocks[0])
        assertEquals(
            ReEndProseBlock.Paragraph("Primer párrafo con `code`. Sigue en la misma línea lógica."),
            blocks[1],
        )
        assertEquals(ReEndProseBlock.Heading("Sección", 2), blocks[2])
        assertEquals(ReEndProseBlock.BulletList(listOf("Uno", "Dos")), blocks[3])
        assertEquals(ReEndProseBlock.Code("val x = 1", "kotlin"), blocks[4])
        assertEquals(ReEndProseBlock.Heading("Detalle", 3), blocks[5])
        assertEquals(ReEndProseBlock.Paragraph("Cierre."), blocks[6])
    }

    @Test
    fun `prose parser flushes an unclosed code block`() {
        val blocks = reEndParseProse(
            """
            Antes.
            ```
            sin cierre
            """.trimIndent(),
        )
        assertEquals(ReEndProseBlock.Paragraph("Antes."), blocks[0])
        assertEquals(ReEndProseBlock.Code("sin cierre", null), blocks[1])
    }

    @Test
    fun `prose parser groups separated paragraphs and ignores blank input`() {
        assertTrue(reEndParseProse("").isEmpty())
        assertEquals(
            listOf(
                ReEndProseBlock.Paragraph("Uno"),
                ReEndProseBlock.Paragraph("Dos"),
            ),
            reEndParseProse("Uno\n\nDos"),
        )
    }

    @Test
    fun `asterisk bullets are accepted as list markers`() {
        assertEquals(
            listOf(ReEndProseBlock.BulletList(listOf("A", "B"))),
            reEndParseProse("* A\n* B"),
        )
    }
}
