package com.selios.reend.components.core

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndCorner
import com.selios.reend.foundation.theme.ReEndDecorativeTokens
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndCornerBrackets

/**
 * Overlay público de corner brackets de Endfield.
 *
 * Extrae el dibujo que antes vivía como helper privado en `Card`, `Stat`,
 * `SignatureCards` y `ErrorState`. Se coloca **encima** del contenido porque es un
 * `Box` que rellena el tamaño disponible; el dibujo no consume gestos.
 *
 * ```kotlin
 * Box {
 *     PanelContent()
 *     ReEndCornerBrackets(corners = setOf(TopLeft, TopRight, BottomLeft, BottomRight))
 * }
 * ```
 *
 * Para dibujar los brackets detrás/junto al borde de una superficie (como `Card`)
 * usa directamente `Modifier.reEndCornerBrackets(...)`, que no añade layout.
 *
 * @param modifier modificador del overlay (tamaño/posición).
 * @param color color de los brackets; por defecto `primary` al 40 % (`--bracket-color`).
 * @param size longitud de cada brazo (token: 24 dp).
 * @param strokeWidth grosor (token: 2 dp).
 * @param corners esquinas a dibujar; por defecto TL + BR.
 * @param inset desplazamiento hacia fuera; `1.dp` replica `Card`.
 */
@Composable
fun ReEndCornerBrackets(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    size: Dp = ReEndDecorativeTokens.bracketSize,
    strokeWidth: Dp = ReEndDecorativeTokens.bracketWidth,
    corners: Set<ReEndCorner> = setOf(ReEndCorner.TopLeft, ReEndCorner.BottomRight),
    inset: Dp = 1.dp,
) {
    val resolvedColor = if (color == Color.Unspecified) {
        ReEndTheme.colors.primary.copy(alpha = ReEndDecorativeTokens.bracketAlpha)
    } else {
        color
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .reEndCornerBrackets(
                color = resolvedColor,
                size = size,
                strokeWidth = strokeWidth,
                corners = corners,
                inset = inset,
            ),
    )
}
