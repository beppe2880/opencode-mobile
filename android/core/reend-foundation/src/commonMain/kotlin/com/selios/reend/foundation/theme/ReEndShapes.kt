package com.selios.reend.foundation.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Shapes por defecto: ReEnd usa esquinas muy cerradas (`--radius-sm: 2px`, `--radius-md: 4px`). */
val ReEndShapesDefaults = Shapes(
    extraSmall = RoundedCornerShape(ReEndRadius.sm),
    small = RoundedCornerShape(ReEndRadius.sm),
    medium = RoundedCornerShape(ReEndRadius.md),
    large = RoundedCornerShape(ReEndRadius.md),
    extraLarge = RoundedCornerShape(ReEndRadius.md),
)

/**
 * Forma de "clip-corner" cuadrado: recorta una esquina en diagonal (usado en avatares
 * y tarjetas de operador, equivalente al clip-path del CSS).
 */
class ReEndCutCornerShape(
    private val cutSize: androidx.compose.ui.unit.Dp = ReEndRadius.md,
    private val corner: Corner = Corner.TopRight,
) : Shape {
    enum class Corner { TopLeft, TopRight, BottomLeft, BottomRight }

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val c = with(density) { cutSize.toPx() }
        val path = Path().apply {
            moveTo(0f, 0f)
            when (corner) {
                Corner.TopLeft -> {
                    moveTo(c, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height)
                    lineTo(0f, size.height); lineTo(0f, c); close()
                }
                Corner.TopRight -> {
                    moveTo(0f, 0f); lineTo(size.width - c, 0f); lineTo(size.width, c)
                    lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }
                Corner.BottomLeft -> {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height)
                    lineTo(c, size.height); lineTo(0f, size.height - c); close()
                }
                Corner.BottomRight -> {
                    moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height - c)
                    lineTo(size.width - c, size.height); lineTo(0f, size.height); close()
                }
            }
        }
        return Outline.Generic(path)
    }
}

/**
 * Forma `clip-corner` del CSS: recorta la esquina superior-derecha y la
 * inferior-izquierda (polígono con cortes en 2 esquinas opuestas).
 */
class ReEndClipCornerShape(private val cutSize: androidx.compose.ui.unit.Dp = 12.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { cutSize.toPx() }
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w - c, 0f); lineTo(w, c)
            lineTo(w, h)
            lineTo(c, h); lineTo(0f, h - c)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Forma de "diamante" recortada en las 4 esquinas (estilo HUD táctico). */
class ReEndDiamondShape(private val cutSize: androidx.compose.ui.unit.Dp = 4.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { cutSize.toPx() }
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(c, 0f); lineTo(w - c, 0f); lineTo(w, c)
            lineTo(w, h - c); lineTo(w - c, h); lineTo(c, h)
            lineTo(0f, h - c); lineTo(0f, c); close()
        }
        return Outline.Generic(path)
    }
}
