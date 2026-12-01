package io.github.beppe2880.opencodemobile.feature.command.designlab

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReEndCatalogTest {
    @Test
    fun catalogueContainsEveryPortableReEndSymbol() {
        assertEquals(ReEndCatalog.TOTAL, ReEndCatalog.entries.size)
        assertTrue(ReEndCatalog.entries.size >= 194, "ReEnd port lost components: ${ReEndCatalog.entries.size}")
        assertTrue(ReEndCatalog.entries.any { it.name == "ReEndTacticalPanel" })
        assertTrue(ReEndCatalog.entries.any { it.name == "ReEndHudOverlay" })
        assertTrue(ReEndCatalog.entries.any { it.name == "ReEndGlitchText" })
    }
}
