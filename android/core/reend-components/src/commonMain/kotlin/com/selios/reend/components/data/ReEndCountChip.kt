package com.selios.reend.components.data

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndTheme

/** Variante de color del [ReEndCountChip]. */
enum class ReEndCountChipVariant { Danger, Primary, Neutral }

/** Tamaños del [ReEndCountChip]. `Sm` es el patrón web (20 dp, texto 10 sp). */
enum class ReEndCountChipSize(
    val minSize: androidx.compose.ui.unit.Dp,
    val fontSize: androidx.compose.ui.unit.TextUnit,
    val lineHeight: androidx.compose.ui.unit.TextUnit,
    val horizontalPadding: androidx.compose.ui.unit.Dp,
) {
    Sm(20.dp, 10.sp, 20.sp, 8.dp),
    Md(24.dp, 11.sp, 24.sp, 10.dp),
}

/**
 * Etiqueta visible del contador. Por encima de [max] muestra el máximo con
 * [overflowSuffix] (`99+`), el patrón canónico de la web.
 */
fun reEndCountChipLabel(
    count: Int,
    max: Int = 99,
    overflowSuffix: String = "+",
): String {
    val safeMax = max.coerceAtLeast(0)
    return if (count > safeMax) "$safeMax$overflowSuffix" else count.toString()
}

/**
 * Descripción accesible por defecto del contador.
 *
 * Evita que TalkBack lea “99 más”: cuando hay desbordamiento anuncia
 * “More than 99”; en el resto, el número exacto.
 */
fun reEndCountChipContentDescription(
    count: Int,
    max: Int = 99,
    overflowSuffix: String = "+",
): String {
    val safeMax = max.coerceAtLeast(0)
    return if (count > safeMax) "More than $safeMax" else count.toString()
}

internal data class ReEndCountChipPalette(
    val background: Color,
    val foreground: Color,
)

internal fun reEndCountChipPalette(
    colors: ReEndColors,
    variant: ReEndCountChipVariant,
): ReEndCountChipPalette = when (variant) {
    ReEndCountChipVariant.Danger -> ReEndCountChipPalette(
        background = colors.destructive,
        foreground = colors.pureWhite,
    )
    ReEndCountChipVariant.Primary -> ReEndCountChipPalette(
        background = colors.primary,
        foreground = colors.primaryForeground,
    )
    ReEndCountChipVariant.Neutral -> ReEndCountChipPalette(
        background = colors.surface3,
        foreground = colors.foreground,
    )
}

/**
 * Count chip público — contador compacto en forma de esquina recortada.
 *
 * Portado del patrón `10.6 Count chip` de `04-data-display.md`:
 * `clip-corner-sm`, mínimo 20 dp de ancho, texto centrado y `99+` como máximo
 * canónico. No es un botón: si debe ser clicable, envuélvelo en el control
 * correspondiente.
 *
 * ```kotlin
 * ReEndCountChip(count = 3)
 * ReEndCountChip(count = 128, variant = ReEndCountChipVariant.Primary)
 * ```
 *
 * @param count valor del contador; los negativos se muestran tal cual (el host
 *   decide si oculta el chip).
 * @param modifier modifier del chip.
 * @param max máximo visible antes de desbordar; 99 por defecto.
 * @param overflowSuffix sufijo de desbordamiento.
 * @param variant color del chip.
 * @param size tamaño del chip.
 * @param contentDescription descripción accesible; si es `null` se usa
 *   [reEndCountChipContentDescription].
 */
@Composable
fun ReEndCountChip(
    count: Int,
    modifier: Modifier = Modifier,
    max: Int = 99,
    overflowSuffix: String = "+",
    variant: ReEndCountChipVariant = ReEndCountChipVariant.Danger,
    size: ReEndCountChipSize = ReEndCountChipSize.Sm,
    contentDescription: String? = null,
) {
    val colors = ReEndTheme.colors
    val palette = reEndCountChipPalette(colors, variant)
    val label = reEndCountChipLabel(count, max, overflowSuffix)
    val description = contentDescription
        ?: reEndCountChipContentDescription(count, max, overflowSuffix)
    val shape = ReEndClipCornerShape(4.dp)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = size.minSize, minHeight = size.minSize)
            .clip(shape)
            .background(palette.background)
            .semantics { this.contentDescription = description }
            .padding(horizontal = size.horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            maxLines = 1,
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Bold,
                fontSize = size.fontSize,
                lineHeight = size.lineHeight,
                color = palette.foreground,
            ),
        )
    }
}
