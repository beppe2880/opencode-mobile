package com.selios.reend.components.inputs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Tamaño de los diamantes del rating. */
enum class ReEndRatingSize { Sm, Md, Lg }

private data class RatingMetrics(val glyphSize: TextUnit, val cellSize: Dp, val spacing: Dp)

private fun ratingMetrics(size: ReEndRatingSize): RatingMetrics = when (size) {
    // El TSX fija w-5 h-5 (20px) en todos los tamaños; solo cambia glyph y gap.
    ReEndRatingSize.Sm -> RatingMetrics(14.sp, 20.dp, 2.dp)
    ReEndRatingSize.Md -> RatingMetrics(16.sp, 20.dp, 4.dp)
    ReEndRatingSize.Lg -> RatingMetrics(20.sp, 20.dp, 6.dp)
}

/** `focus:ring-2 ring-primary/25` — banda exterior de 2dp pegada al borde. */
private fun Modifier.reEndRatingFocusRing(color: Color): Modifier = drawBehind {
    val w = 2.dp.toPx()
    val inset = w / 2f
    val outline = androidx.compose.foundation.shape.RoundedCornerShape(0.dp).createOutline(
        Size(size.width + inset * 2f, size.height + inset * 2f),
        layoutDirection,
        this,
    )
    translate(-inset, -inset) {
        drawOutline(outline, color = color, style = Stroke(width = w))
    }
}

/**
 * Rating ReEnd — portado de `Rating`. Diamantes ◆/◇ con preview al pasar el puntero
 * y soporte completo de teclado (flechas, Home/End).
 *
 * @param value valor controlado; `null` habilita el modo no controlado (con [defaultValue]).
 * @param onChange recibe el nuevo valor (0..[max]).
 */
@Composable
fun ReEndRating(
    value: Int? = null,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    max: Int = 5,
    readOnly: Boolean = false,
    size: ReEndRatingSize = ReEndRatingSize.Md,
    defaultValue: Int = 0,
) {
    val colors = ReEndTheme.colors
    var internalValue by remember { mutableIntStateOf(defaultValue) }
    var hovered by remember { mutableStateOf<Int?>(null) }
    var focused by remember { mutableStateOf(false) }

    val resolved = value ?: internalValue
    val display = hovered ?: resolved
    val m = ratingMetrics(size)
    val focusRequester = remember { FocusRequester() }

    fun handleSelect(next: Int) {
        if (readOnly) return
        val clamped = next.coerceIn(0, max)
        if (value == null) internalValue = clamped
        onChange(clamped)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(m.spacing),
        modifier = modifier
            .semantics {
                if (readOnly) role = Role.Image
                contentDescription = "Rating: $resolved of $max"
                stateDescription = "$resolved of $max"
            }
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (readOnly || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val next = when (event.key) {
                    Key.DirectionRight, Key.DirectionUp -> (resolved + 1).coerceAtMost(max)
                    Key.DirectionLeft, Key.DirectionDown -> (resolved - 1).coerceAtLeast(0)
                    Key.MoveHome -> 0
                    Key.MoveEnd -> max
                    else -> return@onPreviewKeyEvent false
                }
                handleSelect(next)
                true
            }
            .then(if (!readOnly) Modifier.focusRequester(focusRequester).focusable() else Modifier)
            .then(
                if (focused && !readOnly) {
                    Modifier.reEndRatingFocusRing(colors.primary.copy(alpha = 0.1f))
                } else {
                    Modifier
                },
            )
            .defaultMinSize(minHeight = 48.dp),
    ) {
        repeat(max) { index ->
            val starValue = index + 1
            val interaction = remember { MutableInteractionSource() }
            val isHovered by interaction.collectIsHoveredAsState()
            LaunchedEffect(isHovered) {
                if (isHovered) hovered = starValue
                else if (hovered == starValue) hovered = null
            }
            val filled = starValue <= display
            // `hover:text-primary/70` se aplica al glifo bajo el puntero (también si está lleno).
            val targetColor = when {
                isHovered && !readOnly -> colors.primary.copy(alpha = 0.7f)
                filled -> colors.primary
                else -> colors.mutedForeground.copy(alpha = 0.25f)
            }
            val glyphColor by animateColorAsState(
                targetValue = targetColor,
                animationSpec = reEndTween(100),
                label = "ratingGlyph",
            )
            Box(
                modifier = Modifier
                    .size(m.cellSize)
                    .then(
                        if (!readOnly) {
                            Modifier.clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = {
                                    // La web enfoca el contenedor (tabIndex=0) al hacer clic.
                                    focusRequester.requestFocus()
                                    handleSelect(starValue)
                                },
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (filled) "◆" else "◇",
                    color = glyphColor,
                    style = TextStyle(fontSize = m.glyphSize, lineHeight = m.glyphSize),
                )
            }
        }
    }
}
