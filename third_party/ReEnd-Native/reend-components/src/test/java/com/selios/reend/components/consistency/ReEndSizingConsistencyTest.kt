package com.selios.reend.components.consistency

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.components.core.ReEndAvatarSize
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.reEndAvatarMetrics
import com.selios.reend.components.inputs.ReEndInputSize
import com.selios.reend.components.inputs.inputHeight
import com.selios.reend.foundation.theme.ReEndIcon
import com.selios.reend.foundation.theme.ReEndLayout
import com.selios.reend.foundation.theme.ReEndSidebarTokens
import com.selios.reend.foundation.theme.ReEndSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Consistencia de sizing y touch targets entre familias de componentes.
 *
 * Los valores se leen de los helpers internos ya compilados (no se duplican en
 * producción) y se contrastan con el token canónico de 44 dp
 * ([ReEndSidebarTokens.itemHeight]) y el de 48 dp ([ReEndSidebarTokens.triggerHeight]).
 *
 * Excepciones compactas documentadas (no son acciones principales):
 * - `Button` Xs = 28 dp, Sm = 32 dp, Icon = 40 dp (el `w-10` de la referencia web).
 * - `Input` Sm = 32 dp (densidad de tablas/formularios compactos).
 * `Button` Md/Lg/Xl e `Input` Md/Lg sí deben cumplir >= 44 dp.
 *
 * [buttonMetrics] usa reflexión porque `metrics()` es privado en `ReEndButton.kt`;
 * así el test detecta cambios reales sin abrir API nueva ni tocar el componente.
 */
class ReEndSizingConsistencyTest {

    /* ── Botones ─────────────────────────────────────────────────────────── */

    @Test
    fun `button size scale keeps documented heights and paddings`() {
        val expected = linkedMapOf(
            ReEndButtonSize.Xs to (28.dp to 12.dp),
            ReEndButtonSize.Sm to (32.dp to 16.dp),
            ReEndButtonSize.Md to (44.dp to 28.dp),
            ReEndButtonSize.Lg to (52.dp to 36.dp),
            ReEndButtonSize.Xl to (60.dp to 48.dp),
            ReEndButtonSize.Icon to (40.dp to 0.dp),
        )

        expected.forEach { (size, values) ->
            val metrics = buttonMetrics(size)
            assertEquals("height de $size", values.first.value, metrics.height.value, 0.001f)
            assertEquals("padding de $size", values.second.value, metrics.horizontalPadding.value, 0.001f)
        }
    }

    @Test
    fun `default button matches the 44dp target token`() {
        assertEquals(
            ReEndSidebarTokens.Default.itemHeight.value,
            buttonMetrics(ReEndButtonSize.Md).height.value,
            0.001f,
        )
    }

    @Test
    fun `button sizes above md meet the 44dp touch target`() {
        ReEndButtonSize.entries
            .filterNot { it in COMPACT_BUTTON_SIZES }
            .forEach { size ->
                val height = buttonMetrics(size).height.value
                assertTrue("$size debe medir >= 44 dp (mide $height)", height >= 44f)
            }
    }

    @Test
    fun `compact button sizes are the only documented sub-44dp exceptions`() {
        val belowTarget = ReEndButtonSize.entries
            .filter { buttonMetrics(it).height.value < 44f }
            .toSet()
        assertEquals(COMPACT_BUTTON_SIZES, belowTarget)
    }

    @Test
    fun `icon button variant uses a square 40dp visual box`() {
        val metrics = buttonMetrics(ReEndButtonSize.Icon)
        assertEquals(40f, metrics.height.value, 0.001f)
        assertEquals(0f, metrics.horizontalPadding.value, 0.001f)
    }

    /* ── Inputs ──────────────────────────────────────────────────────────── */

    @Test
    fun `input size scale keeps documented heights`() {
        assertEquals(32.dp, inputHeight(ReEndInputSize.Sm))
        assertEquals(44.dp, inputHeight(ReEndInputSize.Md))
        assertEquals(52.dp, inputHeight(ReEndInputSize.Lg))
    }

    @Test
    fun `input and button scales share the same heights`() {
        assertEquals(
            buttonMetrics(ReEndButtonSize.Sm).height.value,
            inputHeight(ReEndInputSize.Sm).value,
            0.001f,
        )
        assertEquals(
            buttonMetrics(ReEndButtonSize.Md).height.value,
            inputHeight(ReEndInputSize.Md).value,
            0.001f,
        )
        assertEquals(
            buttonMetrics(ReEndButtonSize.Lg).height.value,
            inputHeight(ReEndInputSize.Lg).value,
            0.001f,
        )
    }

    @Test
    fun `default input meets the 44dp target and only sm is a compact exception`() {
        assertEquals(ReEndSidebarTokens.Default.itemHeight, inputHeight(ReEndInputSize.Md))
        assertTrue(inputHeight(ReEndInputSize.Lg).value >= 44f)
        val belowTarget = ReEndInputSize.entries.filter { inputHeight(it).value < 44f }.toSet()
        assertEquals(setOf(ReEndInputSize.Sm), belowTarget)
    }

    /* ── Tokens y targets ────────────────────────────────────────────────── */

    @Test
    fun `spacing scale is strictly increasing without duplicates`() {
        val values = listOf(
            ReEndSpace.s1, ReEndSpace.s2, ReEndSpace.s3, ReEndSpace.s4,
            ReEndSpace.s5, ReEndSpace.s6, ReEndSpace.s8, ReEndSpace.s10,
            ReEndSpace.s12, ReEndSpace.s16, ReEndSpace.s20, ReEndSpace.s24,
            ReEndSpace.s32,
        ).map { it.value }

        assertEquals(13, values.size)
        assertEquals(values.sorted(), values)
        assertEquals(values.distinct(), values)
        assertEquals(4f, values.first(), 0.001f)
        assertEquals(128f, values.last(), 0.001f)
        assertEquals(48f, ReEndSpace.s12.value, 0.001f)
    }

    @Test
    fun `icon scale is ordered and keeps the 24dp default`() {
        val icons = listOf(
            ReEndIcon.xs, ReEndIcon.sm, ReEndIcon.md,
            ReEndIcon.lg, ReEndIcon.xl, ReEndIcon.xxl,
        ).map { it.value }

        assertEquals(icons.sorted(), icons)
        assertEquals(icons.distinct(), icons)
        assertEquals(24f, ReEndIcon.md.value, 0.001f)
        assertEquals(48f, ReEndIcon.xl.value, 0.001f)
        assertTrue(ReEndIcon.xl.value >= ReEndSidebarTokens.Default.triggerHeight.value)
    }

    @Test
    fun `sidebar targets expose 44dp items and 48dp compact trigger`() {
        val tokens = ReEndSidebarTokens.Default
        assertEquals(ReEndLayout.sidebarWidth, tokens.width)
        assertEquals(ReEndSpace.s4, tokens.padding)
        assertTrue(tokens.itemHeight.value >= 44f)
        assertTrue(tokens.triggerHeight.value >= 48f)
        assertEquals(ReEndSpace.s1, tokens.itemGap)
        assertEquals(ReEndIcon.xs, tokens.iconSize)
        assertEquals(ReEndIcon.sm, tokens.triggerIconSize)
    }

    @Test
    fun `avatar sizes are ordered and scale monotonically`() {
        val sizes = ReEndAvatarSize.entries.map { reEndAvatarMetrics(it).size.value }
        assertEquals(sizes.sorted(), sizes)
        assertEquals(sizes.distinct(), sizes)
        assertTrue(sizes.first() >= ReEndIcon.md.value)
    }

    /* ── Helpers ─────────────────────────────────────────────────────────── */

    private data class ButtonMetrics(val height: Dp, val horizontalPadding: Dp)

    /**
     * Los getters de `Dp` se compilan con nombre mangled (`getHeight-D9Ej5fM`)
     * por ser un value class; leer los campos privados evita acoplarse al sufijo.
     */
    private fun buttonMetrics(size: ReEndButtonSize): ButtonMetrics {
        val instance = metricsMethod.invoke(null, size)
        val type = instance.javaClass
        fun dpField(name: String): Dp {
            val field = type.getDeclaredField(name).apply { isAccessible = true }
            return Dp(field.getFloat(instance))
        }

        return ButtonMetrics(
            height = dpField("height"),
            horizontalPadding = dpField("horizontalPadding"),
        )
    }

    private companion object {
        /** Excepciones visuales compactas de la referencia web (no acciones principales). */
        val COMPACT_BUTTON_SIZES = setOf(
            ReEndButtonSize.Xs,
            ReEndButtonSize.Sm,
            ReEndButtonSize.Icon,
        )

        val metricsMethod = run {
            val clazz = Class.forName("com.selios.reend.components.core.ReEndButtonKt")
            clazz.getDeclaredMethod("metrics", ReEndButtonSize::class.java).apply {
                isAccessible = true
            }
        }
    }
}
