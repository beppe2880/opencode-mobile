package com.selios.reend.components.core

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndKeyframe
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.platform.LocalReEndHaptics
import com.selios.reend.foundation.theme.reEndInfiniteFloat
import com.selios.reend.foundation.theme.reEndTween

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

private fun lighten(c: Color, f: Float) = lerp(c, Color.White, f)
private fun darken(c: Color, f: Float) = lerp(c, Color.Black, f)

/**
 * Botón ReEnd — portado de `Button` (variantes primary/secondary/ghost/danger/link/icon,
 * 6 tamaños, estado loading). Las etiquetas deben proveerse en MAYÚSCULAS.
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
            ReEndClipCornerShape(12.dp)
        // `icon` no lleva clip en el TSX; `ghost`/`link` son rectangulares.
        ReEndButtonVariant.Icon, ReEndButtonVariant.Ghost, ReEndButtonVariant.Link ->
            RoundedCornerShape(0.dp)
    }

    val bg = when (variant) {
        ReEndButtonVariant.Primary -> when {
            pressed -> darken(colors.primary, 0.10f) // active:brightness-90
            hovered -> lighten(colors.primary, 0.10f) // hover:brightness-110
            else -> colors.primary
        }
        ReEndButtonVariant.Danger -> when {
            pressed -> darken(colors.destructive, 0.10f)
            hovered -> lighten(colors.destructive, 0.10f)
            else -> colors.destructive
        }
        ReEndButtonVariant.Secondary -> when {
            pressed -> colors.primary.copy(alpha = 0.05f) // active:bg-primary/5
            else -> Color.Transparent
        }
        ReEndButtonVariant.Ghost -> when {
            pressed -> colors.primary.copy(alpha = 0.10f) // active:bg-primary/10
            hovered -> colors.primary.copy(alpha = 0.05f) // hover:bg-primary/5
            else -> Color.Transparent
        }
        ReEndButtonVariant.Icon -> when {
            hovered || pressed -> colors.primary.copy(alpha = 0.10f) // hover:bg-primary/10
            else -> colors.surface2
        }
        ReEndButtonVariant.Link -> Color.Transparent
    }

    val fg = when (variant) {
        ReEndButtonVariant.Primary -> colors.primaryForeground
        ReEndButtonVariant.Danger -> colors.destructiveForeground
        ReEndButtonVariant.Secondary -> if (hovered) colors.primary else colors.cardForeground
        ReEndButtonVariant.Ghost -> if (hovered) colors.primary else colors.mutedForeground
        ReEndButtonVariant.Icon -> if (hovered) colors.primary else colors.mutedForeground
        ReEndButtonVariant.Link -> colors.primary
    }

    val borderColor = when (variant) {
        ReEndButtonVariant.Secondary -> if (hovered) colors.primary.copy(alpha = 0.6f) else colors.borderStrong
        ReEndButtonVariant.Icon -> if (hovered) colors.primary.copy(alpha = 0.3f) else colors.border
        else -> Color.Transparent
    }

    // `transition-all duration-150`: fondo, borde y texto no cambian de golpe.
    val animatedBg by animateColorAsState(
        bg,
        reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "buttonBg",
    )
    val animatedFg by animateColorAsState(
        fg,
        reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "buttonFg",
    )
    val animatedBorder by animateColorAsState(
        borderColor,
        reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "buttonBorder",
    )
    val bgColor = animatedBg
    val fgColor = animatedFg
    val border = animatedBorder

    val opacity = when {
        !enabled -> 0.4f // disabled:opacity-40
        loading -> 0.8f // loading && "opacity-80"
        else -> 1f
    }

    // hover:-translate-y-px / active:translate-y-0 (solo `primary`; sin movimiento con reduced-motion).
    val lift by animateDpAsState(
        targetValue = if (
            variant == ReEndButtonVariant.Primary && hovered && !pressed && !isDisabled && !reduceMotion
        ) {
            (-1).dp
        } else {
            0.dp
        },
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.default,
        ),
        label = "buttonLift",
    )

    val glow = variant == ReEndButtonVariant.Primary && hovered && !pressed && !isDisabled

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(
                if (!isDisabled) {
                    Modifier.reEndFocusVisible(
                        interactionSource = interaction,
                        enabled = true,
                        shape = shape,
                        color = colors.primary,
                        offset = 2.dp,
                        width = 2.dp,
                    )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                translationY = lift.toPx()
                alpha = opacity
                if (glow) {
                    this.shape = shape
                    shadowElevation = 10.dp.toPx()
                    spotShadowColor = colors.primary
                    ambientShadowColor = colors.primary
                } else {
                    shadowElevation = 0f
                }
            }
            .clip(shape)
            .background(bgColor)
            .then(
                if (border != Color.Transparent) {
                    Modifier.border(1.dp, border, shape)
                } else {
                    Modifier
                },
            )
            .then(
                if (variant == ReEndButtonVariant.Link) {
                    Modifier.defaultMinSize(minHeight = 48.dp)
                } else {
                    Modifier.height(m.height).then(
                        // `size: icon` es el único que fija `w-10`; la variante `icon`
                        // no impone ancho (solo colores), igual que el cva de la web.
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
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = m.fontSize,
                letterSpacing = 0.1.em,
                color = fgColor,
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
                    ReEndDiamondSpinner(color = fgColor, spinning = !reduceMotion)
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
