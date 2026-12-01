package com.selios.reend.patterns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Contrato puro del selector de idioma: navegación con wrap y etiquetas canónicas. */
class ReEndLanguageSwitcherTest {

    @Test
    fun `next and previous wrap around the list`() {
        assertEquals(1, reEndLanguageNextIndex(0, 2, ReEndLanguageDirection.Next))
        assertEquals(0, reEndLanguageNextIndex(1, 2, ReEndLanguageDirection.Next))
        assertEquals(1, reEndLanguageNextIndex(0, 2, ReEndLanguageDirection.Previous))
        assertEquals(0, reEndLanguageNextIndex(1, 2, ReEndLanguageDirection.Previous))
    }

    @Test
    fun `home and end jump to the boundaries`() {
        assertEquals(0, reEndLanguageNextIndex(3, 4, ReEndLanguageDirection.First))
        assertEquals(3, reEndLanguageNextIndex(0, 4, ReEndLanguageDirection.Last))
    }

    @Test
    fun `an invalid current index still yields a valid target`() {
        assertEquals(0, reEndLanguageNextIndex(-1, 3, ReEndLanguageDirection.Next))
        assertEquals(2, reEndLanguageNextIndex(9, 3, ReEndLanguageDirection.Previous))
        assertEquals(0, reEndLanguageNextIndex(9, 3, ReEndLanguageDirection.First))
        assertEquals(2, reEndLanguageNextIndex(9, 3, ReEndLanguageDirection.Last))
    }

    @Test
    fun `there is no target without languages`() {
        assertNull(reEndLanguageNextIndex(0, 0, ReEndLanguageDirection.Next))
        assertNull(reEndLanguageNextIndex(0, -2, ReEndLanguageDirection.Last))
    }

    @Test
    fun `labels are canonical uppercase and never empty`() {
        assertEquals("EN", reEndLanguageLabel(ReEndLanguage("en")))
        assertEquals("ID", reEndLanguageLabel(ReEndLanguage("id", "Id")))
        assertEquals("ES", reEndLanguageLabel(ReEndLanguage("es", "  ")))
    }

    @Test
    fun `selected index resolves by code`() {
        val languages = listOf(ReEndLanguage("en"), ReEndLanguage("id"), ReEndLanguage("es"))
        assertEquals(1, reEndLanguageSelectedIndex(languages, "id"))
        assertEquals(-1, reEndLanguageSelectedIndex(languages, "fr"))
    }
}
