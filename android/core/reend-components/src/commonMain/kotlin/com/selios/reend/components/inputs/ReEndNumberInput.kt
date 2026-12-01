package com.selios.reend.components.inputs

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Tamaño del `ReEndNumberInput` (sm = 32dp, md = 36dp, lg = 40dp). */
enum class ReEndNumberInputSize { Sm, Md, Lg }

/** Aplica `min`/`max` a un valor numérico. */
internal fun clampFloat(value: Float, min: Float?, max: Float?): Float {
    val lo = min ?: Float.NEGATIVE_INFINITY
    val hi = max ?: Float.POSITIVE_INFINITY
    return value.coerceIn(lo, hi)
}

/** Formatea un número sin ceros decimales innecesarios (1.0 -> "1", 1.5 -> "1.5"). */
internal fun formatNumber(value: Float): String {
    if (value.isNaN() || value.isInfinite()) return ""
    val longValue = value.toLong()
    return if (value == longValue.toFloat()) longValue.toString() else value.toString()
}

/**
 * Entrada numérica ReEnd — portada de `NumberInput` (+/−, min/max/step).
 */
@Composable
fun ReEndNumberInput(
    modifier: Modifier = Modifier,
    value: Float? = null,
    onChange: ((Float) -> Unit)? = null,
    defaultValue: Float = 0f,
    min: Float? = null,
    max: Float? = null,
    step: Float = 1f,
    size: ReEndNumberInputSize = ReEndNumberInputSize.Md,
    enabled: Boolean = true,
    focusFlash: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val shape = RoundedCornerShape(0.dp)
    val isControlled = value != null

    var internal by remember { mutableStateOf(clampFloat(defaultValue, min, max)) }
    val current = value ?: internal

    fun update(next: Float) {
        val clamped = clampFloat(next, min, max)
        if (!isControlled) internal = clamped
        onChange?.invoke(clamped)
    }

    val atMin = min != null && current <= min
    val atMax = max != null && current >= max

    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val flash = if (focusFlash) {
        rememberReEndFieldFlash(focused = focused && enabled)
    } else {
        null
    }

    val height = when (size) {
        ReEndNumberInputSize.Sm -> 32.dp
        ReEndNumberInputSize.Md -> 36.dp
        ReEndNumberInputSize.Lg -> 40.dp
    }

    Box(
        modifier = modifier.then(
            if (flash != null) {
                Modifier.reEndFieldRing(
                    shape = shape,
                    color = colors.white.copy(
                        alpha = reEndFieldFlashAlpha(
                            peakAlpha = ReEndFieldFlashPeakAlpha,
                            flash = flash.alpha,
                        ),
                    ),
                    progress = flash.progress,
                )
            } else {
                Modifier
            },
        ),
        // Si el caller fuerza un ancho (fillMaxWidth/weight), la Row interior
        // debe recibir ese mínimo y estirarse como antes del wrapper.
        propagateMinConstraints = true,
    ) {
        Row(
            modifier = Modifier
                .height(height)
                .clip(shape)
                .border(1.dp, colors.input, shape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ReEndStepButton(
                label = "−",
                contentDescription = "Decrement",
                enabled = enabled && !atMin,
                height = height,
                onClick = { update(current - step) },
            )
            BasicTextField(
                value = formatNumber(current),
                onValueChange = { raw -> raw.toFloatOrNull()?.let { update(it) } },
                modifier = Modifier
                    .width(64.dp)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
                    // Un único borde compartido a cada lado del input: antes eran dos
                    // cajas de 1dp que, junto al borde del contenedor, podían leerse
                    // como una línea doble. Ahora el separador se dibuja dentro del
                    // propio campo y no participa del layout.
                    .drawBehind {
                        val stroke = 1.dp.toPx()
                        val x = stroke / 2f
                        drawLine(
                            color = colors.input,
                            start = Offset(x, 0f),
                            end = Offset(x, this.size.height),
                            strokeWidth = stroke,
                        )
                        drawLine(
                            color = colors.input,
                            start = Offset(this.size.width - x, 0f),
                            end = Offset(this.size.width - x, this.size.height),
                            strokeWidth = stroke,
                        )
                    }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            false
                        } else {
                            when (event.key) {
                                Key.DirectionUp -> { update(current + step); true }
                                Key.DirectionDown -> { update(current - step); true }
                                else -> false
                            }
                        }
                    },
                enabled = enabled,
                interactionSource = interaction,
                textStyle = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    color = colors.foreground,
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                maxLines = 1,
                minLines = 1,
                visualTransformation = VisualTransformation.None,
                cursorBrush = SolidColor(colors.primary),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { inner() }
                },
            )
            ReEndStepButton(
                label = "+",
                contentDescription = "Increment",
                enabled = enabled && !atMax,
                height = height,
                onClick = { update(current + step) },
            )
        }
    }
}

@Composable
private fun ReEndStepButton(
    label: String,
    contentDescription: String,
    enabled: Boolean,
    height: Dp,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetColor = when {
        !enabled -> colors.mutedForeground.copy(alpha = 0.4f)
        hovered -> colors.foreground
        else -> colors.mutedForeground
    }
    // `transition-colors`.
    val contentColor by androidx.compose.animation.animateColorAsState(
        targetColor,
        androidx.compose.animation.core.tween(ReEndDuration.fast),
        label = "numberStepColor",
    )

    Box(
        modifier = Modifier
            .height(height)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = ReEndSpace.s2),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = 13.sp,
                color = contentColor,
            ),
        )
    }
}
