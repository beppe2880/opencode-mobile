package com.selios.reend.components.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.selios.reend.foundation.theme.ReEndTheme

/** Variantes de separador, portadas de `separatorVariants`. */
enum class ReEndSeparatorVariant { Default, Subtle, Strong, Glow, Accent }

/** Orientación del separador. */
enum class ReEndSeparatorOrientation { Horizontal, Vertical }

/**
 * Separador ReEnd — portado de `Separator` (5 variantes, horizontal/vertical).
 *
 * Un separador decorativo no se anuncia a lectores de pantalla; con
 * `decorative = false` se expone como "Separator".
 */
@Composable
fun ReEndSeparator(
    modifier: Modifier = Modifier,
    variant: ReEndSeparatorVariant = ReEndSeparatorVariant.Default,
    orientation: ReEndSeparatorOrientation = ReEndSeparatorOrientation.Horizontal,
    decorative: Boolean = true,
) {
    val colors = ReEndTheme.colors

    val sizeModifier = when (orientation) {
        ReEndSeparatorOrientation.Horizontal -> Modifier.fillMaxWidth().height(1.dp)
        ReEndSeparatorOrientation.Vertical -> Modifier.fillMaxHeight().width(1.dp)
    }

    val paintModifier = when (variant) {
        ReEndSeparatorVariant.Glow -> {
            // El original usa `bg-gradient-to-r` en ambas orientaciones.
            val brush = Brush.horizontalGradient(
                listOf(Color.Transparent, colors.primary.copy(alpha = 0.4f), Color.Transparent),
            )
            Modifier.background(brush)
        }
        ReEndSeparatorVariant.Accent -> Modifier.background(colors.primary.copy(alpha = 0.3f))
        ReEndSeparatorVariant.Strong -> Modifier.background(colors.borderStrong)
        ReEndSeparatorVariant.Default, ReEndSeparatorVariant.Subtle -> Modifier.background(colors.border)
    }

    val semanticsModifier = if (decorative) {
        Modifier
    } else {
        Modifier.semantics {
            contentDescription = "Separator"
            stateDescription = if (orientation == ReEndSeparatorOrientation.Horizontal) "Horizontal" else "Vertical"
        }
    }

    Box(
        modifier = modifier
            .then(sizeModifier)
            .then(paintModifier)
            .then(semanticsModifier),
    )
}
