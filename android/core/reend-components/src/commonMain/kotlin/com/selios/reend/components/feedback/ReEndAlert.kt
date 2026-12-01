package com.selios.reend.components.feedback

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndSlotTextStyle
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Variantes de alerta (info/success/warning/error). */
enum class ReEndAlertVariant { Info, Success, Warning, Error }

/**
 * Alerta inline portada de `Alert` (cva): acento `border-left` de 3 dp,
 * fondo tintado al 8 %, borde al 20 %, icono por defecto y cierre opcional.
 */
@Composable
fun ReEndAlert(
    modifier: Modifier = Modifier,
    variant: ReEndAlertVariant = ReEndAlertVariant.Info,
    title: String? = null,
    dismissible: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    showIcon: Boolean = true,
    content: @Composable () -> Unit = {},
) {
    val colors = ReEndTheme.colors
    val accent = accentFor(variant)
    val shape = RoundedCornerShape(0.dp)
    // `transition-all` de Tailwind: 150 ms y cubic-bezier(.4,0,.2,1) (`--ease-sharp`).
    // reduced-motion ⇒ duración 0 (estado final inmediato).
    val animationSpec: AnimationSpec<Color> =
        reEndTween(ReEndDuration.fast, easing = ReEndEasing.sharp)

    // `transition-all`: el tinte/borde acompañan un cambio de variante.
    val background by animateColorAsState(accent.copy(alpha = 0.08f), animationSpec, label = "alertBg")
    val borderColor by animateColorAsState(accent.copy(alpha = 0.20f), animationSpec, label = "alertBorder")
    // `transition-all` también anima el `border-left-color`.
    val accentLine by animateColorAsState(accent, animationSpec, label = "alertAccentLine")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background, shape)
            .border(1.dp, borderColor, shape)
            .drawBehind { drawRect(accentLine, size = Size(3.dp.toPx(), size.height)) }
            .semantics { liveRegion = if (variant == ReEndAlertVariant.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite }
            .padding(ReEndSpace.s4),
        verticalAlignment = Alignment.Top,
    ) {
        if (showIcon) {
            Box(Modifier.padding(top = 2.dp)) {
                if (icon != null) {
                    icon()
                } else {
                    Text(
                        text = glyphFor(variant),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        lineHeight = 14.sp,
                        color = accent,
                    )
                }
            }
            Spacer(Modifier.width(ReEndSpace.s3))
        }

        Column(Modifier.weight(1f)) {
            title?.let {
                Text(
                    text = it.uppercase(),
                    fontFamily = Orbitron,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.05.em,
                    color = colors.foreground,
                    modifier = Modifier.padding(bottom = ReEndSpace.s1),
                )
            }
            ProvideTextStyle(
                TextStyle(
                    fontFamily = Inter,
                    fontSize = 13.sp,
                    lineHeight = (13 * 1.625f).sp,
                    color = colors.foreground,
                ),
            ) {
                Column { content() }
            }
        }

        if (dismissible) {
            Spacer(Modifier.width(ReEndSpace.s3))
            DismissButton(
                contentDescription = "Dismiss",
                onClick = { onDismiss?.invoke() },
                baseAlpha = 0.5f,
            )
        }
    }
}

/** Banner superior fijo (role `banner`) portado de `TopBanner`.
 *
 * @param uppercase replica `text-transform: uppercase`; los slots deben usar `ReEndSlotText`
 *   para transformar el texto (Compose no transforma `Text` ajenos).
 * @param textStyle sobreescribe/mezcla el estilo heredado por el slot.
 */
@Composable
fun ReEndTopBanner(
    modifier: Modifier = Modifier,
    dismissible: Boolean = true,
    onDismiss: (() -> Unit)? = null,
    uppercase: Boolean = true,
    textStyle: TextStyle? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.primary)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = ReEndSpace.s6, vertical = ReEndSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            ReEndSlotTextStyle(
                baseStyle = TextStyle(
                    fontFamily = Orbitron,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 0.05.em,
                    color = colors.primaryForeground,
                ),
                textStyle = textStyle,
                uppercase = uppercase,
            ) {
                content()
            }
        }
        if (dismissible) {
            Spacer(Modifier.width(ReEndSpace.s3))
            DismissButton(
                contentDescription = "Dismiss banner",
                onClick = { onDismiss?.invoke() },
                baseAlpha = 0.7f,
                tint = colors.primaryForeground,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun DismissButton(
    contentDescription: String,
    onClick: () -> Unit,
    baseAlpha: Float,
    tint: Color? = null,
    fontSize: TextUnit = 12.sp,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val alpha by animateFloatAsState(
        targetValue = if (hovered) 1f else baseAlpha,
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.sharp),
        label = "dismissAlpha",
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .semantics { this.contentDescription = contentDescription }
            .alpha(alpha),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "✕",
            fontFamily = JetBrainsMono,
            fontSize = fontSize,
            lineHeight = fontSize,
            color = tint ?: colors.foreground,
        )
    }
}

@Composable
private fun accentFor(variant: ReEndAlertVariant): Color {
    val colors = ReEndTheme.colors
    return when (variant) {
        ReEndAlertVariant.Info -> colors.blue
        ReEndAlertVariant.Success -> colors.green
        ReEndAlertVariant.Warning -> colors.orange
        ReEndAlertVariant.Error -> colors.destructive
    }
}

private fun glyphFor(variant: ReEndAlertVariant): String = when (variant) {
    ReEndAlertVariant.Info -> "◆"
    ReEndAlertVariant.Success -> "✓"
    ReEndAlertVariant.Warning -> "⚠"
    ReEndAlertVariant.Error -> "✕"
}
