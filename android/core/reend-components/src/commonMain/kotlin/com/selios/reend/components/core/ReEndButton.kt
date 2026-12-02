package com.selios.reend.components.core

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import com.selios.reend.platform.LocalReEndHaptics

enum class ReEndButtonVariant { Primary, Secondary, Ghost, Danger, Link, Icon }
enum class ReEndButtonSize { Xs, Sm, Md, Lg, Xl, Icon }

private data class ButtonMetrics(val height: Dp, val horizontalPadding: Dp, val fontSize: TextUnit)

private fun metrics(size: ReEndButtonSize): ButtonMetrics = when (size) {
    ReEndButtonSize.Xs -> ButtonMetrics(28.dp, 12.dp, 11.sp)
    ReEndButtonSize.Sm -> ButtonMetrics(32.dp, 16.dp, 12.sp)
    ReEndButtonSize.Md -> ButtonMetrics(44.dp, 28.dp, 14.sp)
    ReEndButtonSize.Lg -> ButtonMetrics(52.dp, 36.dp, 16.sp)
    ReEndButtonSize.Xl -> ButtonMetrics(60.dp, 48.dp, 18.sp)
    ReEndButtonSize.Icon -> ButtonMetrics(40.dp, 0.dp, 14.sp)
}

/**
 * Botón ReEnd (field-bloom): bloque con la esquina inferior derecha cortada.
 *
 * - Primary: la única acción primaria del grupo. En táctil reposa con relleno del acento
 *   y tinta encima; al pulsar se hunde 1 dp.
 * - Secondary/Ghost: al pulsar el acento entra con un barrido desde la izquierda
 *   (100 ms in / 280 ms out, curva mech).
 * - Danger: texto y barrido en rojo. **Solo para borrar.**
 * - Sin ripples, sin sombras, sin glow decorativo: el foco visible se dibuja con el token
 *   trace (tinta en claro, acento en oscuro).
 */
@Composable
fun ReEndButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ReEndButtonVariant = ReEndButtonVariant.Primary,
    size: ReEndButtonSize = ReEndButtonSize.Md,
    enabled: Boolean = true,
    loading: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val haptics = LocalReEndHaptics.current
    val m = metrics(size)
    val isDisabled = !enabled || loading

    val interaction = interactionSource
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()

    val shape: Shape = when (variant) {
        ReEndButtonVariant.Primary, ReEndButtonVariant.Secondary, ReEndButtonVariant.Danger ->
            ReEndClipCornerShape(8.dp)
        ReEndButtonVariant.Icon, ReEndButtonVariant.Ghost, ReEndButtonVariant.Link ->
            RoundedCornerShape(0.dp)
    }

    val rest = when (variant) {
        ReEndButtonVariant.Primary -> colors.primary
        ReEndButtonVariant.Danger -> Color.Transparent
        ReEndButtonVariant.Secondary -> colors.surface3
        ReEndButtonVariant.Ghost, ReEndButtonVariant.Icon, ReEndButtonVariant.Link -> Color.Transparent
    }

    // Barrido de press: el relleno entra desde la izquierda (táctil) o al pasar el puntero.
    val wipeTarget = when {
        isDisabled -> 0f
        variant == ReEndButtonVariant.Primary -> if (pressed) 1f else 0f
        variant == ReEndButtonVariant.Danger -> if (pressed || hovered) 1f else 0f
        else -> if (pressed || hovered) 1f else 0f
    }
    val wipe by animateFloatAsState(
        targetValue = wipeTarget,
        animationSpec = tween(
            durationMillis = if (wipeTarget > 0f) {
                ReEndFieldMotion.PRESS
            } else if (reduceMotion) {
                0
            } else {
                ReEndFieldMotion.WIPE
            },
            easing = ReEndEasing.mech,
        ),
        label = "buttonWipe",
    )

    val wipeColor = when (variant) {
        ReEndButtonVariant.Primary -> colors.primaryForeground.copy(alpha = 0.12f)
        ReEndButtonVariant.Danger -> colors.destructive
        else -> colors.primary
    }

    val bg = when (variant) {
        ReEndButtonVariant.Icon -> if (hovered || pressed) colors.surfaceHover else Color.Transparent
        else -> rest
    }

    val fg = when (variant) {
        ReEndButtonVariant.Primary -> colors.primaryForeground
        ReEndButtonVariant.Danger -> if (wipe > 0.5f) colors.destructiveForeground else colors.destructive
        ReEndButtonVariant.Secondary -> if (wipe > 0.5f) colors.primaryForeground else colors.cardForeground
        ReEndButtonVariant.Ghost -> if (wipe > 0.5f) colors.primaryForeground else colors.textSecondary
        ReEndButtonVariant.Icon -> if (hovered) colors.textPrimary else colors.textSecondary
        ReEndButtonVariant.Link -> colors.textLink
    }

    val borderColor = when (variant) {
        ReEndButtonVariant.Danger -> colors.destructive
        ReEndButtonVariant.Secondary, ReEndButtonVariant.Ghost -> colors.borderStrong
        ReEndButtonVariant.Icon -> colors.border
        else -> Color.Transparent
    }

    val animatedFg by animateColorAsState(
        fg,
        tween(durationMillis = ReEndDuration.fast, easing = ReEndEasing.ease),
        label = "buttonFg",
    )
    val animatedBorder by animateColorAsState(
        borderColor,
        tween(durationMillis = ReEndDuration.fast, easing = ReEndEasing.ease),
        label = "buttonBorder",
    )

    val opacity = when {
        !enabled -> 0.4f
        loading -> 0.8f
        else -> 1f
    }

    // Pulsación: se hunde 1 px. Sin hover-lift ni sombras de glow.
    val sink by animateDpAsState(
        targetValue = if (pressed && !isDisabled && !reduceMotion) ReEndFieldMotion.PRESS_SINK_DP.dp else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else ReEndFieldMotion.PRESS, easing = ReEndEasing.mech),
        label = "buttonSink",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(
                if (!isDisabled) {
                    Modifier.reEndFocusVisible(
                        interactionSource = interaction,
                        enabled = true,
                        shape = shape,
                        color = colors.trace,
                        offset = 2.dp,
                        width = 2.dp,
                    )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                translationY = sink.toPx()
                alpha = opacity
                shadowElevation = 0f
            }
            .clip(shape)
            .background(bg)
            .drawBehind {
                if (wipe > 0f) {
                    val w = this.size.width * wipe
                    drawRect(wipeColor, size = Size(w, this.size.height))
                }
            }
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, animatedBorder, shape)
                } else {
                    Modifier
                },
            )
            .then(
                if (variant == ReEndButtonVariant.Link) {
                    Modifier.defaultMinSize(minHeight = 48.dp)
                } else {
                    Modifier.height(m.height).then(
                        if (size == ReEndButtonSize.Icon) {
                            Modifier.width(40.dp)
                        } else {
                            Modifier
                        },
                    )
                },
            )
            .padding(
                horizontal = if (variant == ReEndButtonVariant.Link || size == ReEndButtonSize.Icon) {
                    0.dp
                } else {
                    m.horizontalPadding
                },
            )
            .semantics {
                role = Role.Button
                if (isDisabled) disabled()
                if (loading) stateDescription = "Loading"
            }
            .then(
                if (isDisabled) Modifier
                else Modifier.clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClickLabel = if (variant == ReEndButtonVariant.Link) "Open link" else null,
                    role = Role.Button,
                    onClick = {
                        haptics?.selection()
                        onClick()
                    },
                ),
            ),
    ) {
        ProvideTextStyle(
            TextStyle(
                fontFamily = saira(700, 112f),
                fontWeight = FontWeight.Bold,
                fontSize = m.fontSize,
                letterSpacing = 0.08.em,
                color = animatedFg,
                textDecoration = if (variant == ReEndButtonVariant.Link && hovered) {
                    TextDecoration.Underline
                } else {
                    TextDecoration.None
                },
            ),
        ) {
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                if (loading) {
                    ReEndDiamondSpinner(color = animatedFg, spinning = !reduceMotion)
                }
                content()
            }
        }
    }
}

/** Indicador de carga en forma de diamante (`animate-diamond-spin`), borde 2dp currentColor. */
@Composable
fun ReEndDiamondSpinner(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    spinning: Boolean = true,
) {
    val resolved = if (color == Color.Unspecified) ReEndTheme.colors.primary else color
    // Stepped rotation on a ~90 ms timer: a spinner that redraws every frame keeps the whole
    // window at the display rate for as long as it is visible.
    var step by remember { mutableStateOf(0) }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        while (true) {
            delay(90)
            step = (step + 1) % 12
        }
    }
    val shape = ReEndClipCornerShape(8.dp)
    Box(
        modifier = modifier
            .size(16.dp)
            .graphicsLayer { rotationZ = if (spinning) step * 30f else 0f }
            .border(2.dp, resolved, shape),
    )
}
