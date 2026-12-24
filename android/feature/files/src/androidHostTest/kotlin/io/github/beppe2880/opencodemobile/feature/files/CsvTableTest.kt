package io.github.beppe2880.opencodemobile.feature.files

import io.github.beppe2880.opencodemobile.feature.files.preview.parseCsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CsvTableTest {

    @Test
    fun `quoted fields keep separators, line breaks and quotes`() {
        val table = parseCsv("name,note\r\n\"Rossi, Mario\",\"said \"\"hi\"\"\nand left\"\r\n")!!
        assertEquals(listOf(listOf("name", "note"), listOf("Rossi, Mario", "said \"hi\"\nand left")), table.rows)
    }

    @Test
    fun `the separator is recognized`() {
        for (separator in listOf(",", ";", "\t", "|")) {
            assertEquals(listOf(listOf("a", "b"), listOf("1", "2")), parseCsv("a${separator}b\n1${separator}2")!!.rows)
        }
        assertEquals(listOf(listOf("prezzo", "città"), listOf("1,50", "Roma")), parseCsv("prezzo;città\n1,50;Roma")!!.rows)
    }

    @Test
    fun `short rows are filled and empty lines skipped`() {
        assertEquals(listOf(listOf("a", "b", "c"), listOf("1", "", "")), parseCsv("\uFEFFa,b,c\n\n1\n")!!.rows)
    }

    @Test
    fun `the partial last row of a cut file is left out`() {
        assertEquals(listOf(listOf("a", "b"), listOf("1", "2")), parseCsv("a,b\n1,2\n3,\"unfin", cut = true)!!.rows)
    }

    @Test
    fun `text with one column is not a table`() {
        assertNull(parseCsv("just\nsome\nlines"))
        assertNull(parseCsv(""))
    }
}
