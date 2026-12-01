package com.selios.reend.patterns

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Forma de diamante real (`clip-path: polygon(50% 0%, 100% 50%, 50% 100%, 0% 50%)`).
 *
 * [com.selios.reend.foundation.theme.ReEndDiamondShape] recorta las cuatro esquinas
 * de un cuadrado y por eso no produce un rombo; este shape dibuja el polígono completo y se
 * usa en el FAB y en el botón de reproducción del reproductor de audio.
 */
internal object ReEndPatternDiamondShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path().apply {
            moveTo(size.width / 2f, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(size.width / 2f, size.height)
            lineTo(0f, size.height / 2f)
            close()
        }
        return Outline.Generic(path)
    }
}
