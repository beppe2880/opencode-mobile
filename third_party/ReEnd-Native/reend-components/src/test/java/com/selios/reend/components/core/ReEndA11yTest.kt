package com.selios.reend.components.core

import androidx.compose.ui.unit.dp
import com.selios.reend.components.inputs.ReEndSelectScrollDownGlyph
import com.selios.reend.components.inputs.ReEndSelectScrollStepDistance
import com.selios.reend.components.inputs.ReEndSelectScrollUpGlyph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReEndA11yTest {

    // ── focus-visible ──────────────────────────────────────────────────────────

    @Test
    fun focusVisibleOnlyWhenFocusedByKeyboard() {
        assertTrue(
            reEndIsFocusVisible(
                enabled = true,
                focused = true,
                keyboardMode = true,
                pressing = false,
            ),
        )
        // Click/touch: el control queda enfocado, pero no es focus-visible.
        assertFalse(
            reEndIsFocusVisible(
                enabled = true,
                focused = true,
                keyboardMode = false,
                pressing = false,
            ),
        )
        // Foco de teclado pero el puntero está pulsando.
        assertFalse(
            reEndIsFocusVisible(
                enabled = true,
                focused = true,
                keyboardMode = true,
                pressing = true,
            ),
        )
        // Sin foco o deshabilitado nunca muestra el anillo.
        assertFalse(
            reEndIsFocusVisible(
                enabled = true,
                focused = false,
                keyboardMode = true,
                pressing = false,
            ),
        )
        assertFalse(
            reEndIsFocusVisible(
                enabled = false,
                focused = true,
                keyboardMode = true,
                pressing = false,
            ),
        )
        // Foco llegado tras una pulsación (ratón) aunque el modo siga siendo teclado.
        assertFalse(
            reEndIsFocusVisible(
                enabled = true,
                focused = true,
                keyboardMode = true,
                pressing = false,
                focusFromPointer = true,
            ),
        )
    }

    // ── `text-transform: uppercase` para slots ─────────────────────────────────

    @Test
    fun transformTextHonoursUppercaseFlag() {
        assertEquals("SECTOR 7", reEndTransformText("sector 7", uppercase = true))
        assertEquals("sector 7", reEndTransformText("sector 7", uppercase = false))
        // Idempotente y estable con caracteres ya en mayúsculas/acentuados.
        assertEquals("CAUTION", reEndTransformText("CAUTION", uppercase = true))
        assertEquals("ÑANDÚ", reEndTransformText("ñandú", uppercase = true))
    }

    // ── Glifos de scroll del Select ────────────────────────────────────────────

    @Test
    fun selectScrollGlyphsMatchWeb() {
        assertEquals("\u25B4", ReEndSelectScrollUpGlyph) // ▴
        assertEquals("\u25BE", ReEndSelectScrollDownGlyph) // ▾
        assertEquals(96.dp, ReEndSelectScrollStepDistance)
    }

    // ── Semántica de colecciones (`list`/`listitem`) ───────────────────────────

    @Test
    fun collectionInfoUsesHorizontalColumnsOrVerticalRows() {
        val horizontal = reEndCollectionInfo(4, ReEndCollectionAxis.Horizontal)
        assertEquals(1, horizontal.rowCount)
        assertEquals(4, horizontal.columnCount)

        val vertical = reEndCollectionInfo(3, ReEndCollectionAxis.Vertical)
        assertEquals(3, vertical.rowCount)
        assertEquals(1, vertical.columnCount)
    }

    @Test
    fun collectionInfoSanitizesNegativeCounts() {
        val info = reEndCollectionInfo(-2, ReEndCollectionAxis.Vertical)
        assertEquals(0, info.rowCount)
        assertEquals(1, info.columnCount)
    }

    @Test
    fun collectionItemInfoUsesRowOrColumnIndex() {
        val horizontal = reEndCollectionItemInfo(2, 5, ReEndCollectionAxis.Horizontal)
        assertEquals(0, horizontal.rowIndex)
        assertEquals(2, horizontal.columnIndex)

        val vertical = reEndCollectionItemInfo(2, 5, ReEndCollectionAxis.Vertical)
        assertEquals(2, vertical.rowIndex)
        assertEquals(0, vertical.columnIndex)
    }

    @Test
    fun collectionItemInfoClampsIndexToValidRange() {
        val below = reEndCollectionItemInfo(-4, 3, ReEndCollectionAxis.Vertical)
        assertEquals(0, below.rowIndex)

        val above = reEndCollectionItemInfo(9, 3, ReEndCollectionAxis.Vertical)
        assertEquals(2, above.rowIndex)

        // Una colección vacía no puede producir índices negativos.
        val empty = reEndCollectionItemInfo(0, 0, ReEndCollectionAxis.Vertical)
        assertEquals(0, empty.rowIndex)
    }

    @Test
    fun collectionItemInfoMapsAxisToIndices() {
        // Compose 1.10 eliminó `heading`/`selected` de CollectionItemInfo: ahora se
        // publican como propiedades de semántica en `Modifier.reEndCollection`.
        val vertical = reEndCollectionItemInfo(
            index = 1,
            count = 4,
            axis = ReEndCollectionAxis.Vertical,
        )
        assertEquals(1, vertical.rowIndex)
        assertEquals(0, vertical.columnIndex)

        val horizontal = reEndCollectionItemInfo(
            index = 1,
            count = 4,
            axis = ReEndCollectionAxis.Horizontal,
        )
        assertEquals(0, horizontal.rowIndex)
        assertEquals(1, horizontal.columnIndex)
    }

    // ── Semántica de enlace (`Role.Link` aproximado) ───────────────────────────

    @Test
    fun linkSemanticsDescribeLinkAndExternalState() {
        assertEquals("Link", reEndLinkStateDescription(external = false))
        assertEquals("Link, opens in a new tab", reEndLinkStateDescription(external = true))
    }

    @Test
    fun linkSemanticsOnClickLabelNamesTheDestination() {
        assertEquals("Open Documentation", reEndLinkOnClickLabel("Documentation"))
    }
}
