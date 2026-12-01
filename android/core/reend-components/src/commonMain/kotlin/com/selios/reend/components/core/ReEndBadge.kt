package com.selios.reend.components.core

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndOpacity
import com.selios.reend.foundation.theme.ReEndTheme

/**
 * Variantes del `Badge` React (`default/primary/info/success/warning/danger/purple`).
 *
 * `Purple` corresponde al tag "rare" del catálogo web (usa `--ef-purple`).
 */
enum class ReEndBadgeVariant { Default, Primary, Info, Success, Warning, Danger, Purple }

/** Paleta resuelta de un badge (border / texto / fondo), derivada 100% de los tokens del tema. */
internal data class ReEndBadgePalette(
    val border: Color,
    val foreground: Color,
    val background: Color,
)

internal fun reEndBadgePalette(
    colors: ReEndColors,
    variant: ReEndBadgeVariant,
): ReEndBadgePalette = when (variant) {
    ReEndBadgeVariant.Default -> ReEndBadgePalette(colors.border, colors.mutedForeground, colors.surface2)
    ReEndBadgeVariant.Primary -> ReEndBadgePalette(
        colors.primary.copy(alpha = 0.4f),
        colors.primary,
        colors.primary.copy(alpha = 0.1f),
    )
    ReEndBadgeVariant.Info -> ReEndBadgePalette(
        colors.blue.copy(alpha = 0.4f),
        colors.blue,
        colors.blue.copy(alpha = 0.1f),
    )
    ReEndBadgeVariant.Success -> ReEndBadgePalette(
        colors.green.copy(alpha = 0.4f),
        colors.green,
        colors.green.copy(alpha = 0.1f),
    )
    ReEndBadgeVariant.Warning -> ReEndBadgePalette(
        colors.orange.copy(alpha = 0.4f),
        colors.orange,
        colors.orange.copy(alpha = 0.1f),
    )
    ReEndBadgeVariant.Danger -> ReEndBadgePalette(
        colors.destructive.copy(alpha = 0.4f),
        colors.destructive,
        colors.destructive.copy(alpha = 0.1f),
    )
    ReEndBadgeVariant.Purple -> ReEndBadgePalette(
        colors.purple.copy(alpha = 0.4f),
        colors.purple,
        colors.purple.copy(alpha = 0.1f),
    )
}

private val BadgeShape = RoundedCornerShape(0.dp)

/** Área táctil mínima del “×” (48dp) sin alterar la altura visual del badge. */
internal val ReEndBadgeRemoveTouchTarget = 48.dp

/** `focus-visible:ring-1 ring-current` — anillo de 1dp pegado al control. */
private fun Modifier.reEndCurrentRing(
    shape: Shape,
    color: Color,
): Modifier = drawBehind {
    val w = 1.dp.toPx()
    val outline = shape.createOutline(
        Size(size.width + w, size.height + w),
        layoutDirection,
        this,
    )
    translate(-w / 2f, -w / 2f) {
        drawOutline(outline, color = color, style = Stroke(width = w))
    }
}

/**
 * Badge ReEnd — portado de `Badge` (7 variantes + modo `removable`).
 *
 * El contenido de la etiqueta debe proveerse en MAYÚSCULAS (Compose no aplica `text-transform`).
 * Cuando [removable] es `true` se muestra un botón "×" al final; su área táctil es de 48dp,
 * pero el tamaño reportado al layout sigue siendo el del glifo para no inflar la altura del badge.
 */
@Composable
fun ReEndBadge(
    modifier: Modifier = Modifier,
    variant: ReEndBadgeVariant = ReEndBadgeVariant.Default,
    removable: Boolean = false,
    onRemove: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val palette = reEndBadgePalette(colors, variant)
    // `transition-colors` del badge (Tailwind sin duración → 150ms, ease).
    val transitionDuration = if (ReEndTheme.reduceMotion) 0 else ReEndDuration.fast
    val bgColor by animateColorAsState(
        palette.background,
        tween(transitionDuration, easing = ReEndEasing.default),
        label = "badgeBg",
    )
    val borderTint by animateColorAsState(
        palette.border,
        tween(transitionDuration, easing = ReEndEasing.default),
        label = "badgeBorder",
    )
    val fgColor by animateColorAsState(
        palette.foreground,
        tween(transitionDuration, easing = ReEndEasing.default),
        label = "badgeFg",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .background(bgColor)
            .border(1.dp, borderTint, BadgeShape)
            .padding(
                start = 10.dp,
                top = 2.dp,
                bottom = 2.dp,
                end = if (removable) 4.dp else 10.dp,
            ),
    ) {
        ProvideTextStyle(
            TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = 10.sp,
                // `text-[10px]` no fija line-height: hereda 1.5 de Tailwind (15px),
                // que es lo que determina la altura visual del badge (15 + 4 + 2).
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.12.em,
                color = fgColor,
            ),
        ) {
            content()
        }
        if (removable) {
            ReEndBadgeRemoveButton(color = fgColor, onRemove = onRemove)
        }
    }
}

@Composable
private fun ReEndBadgeRemoveButton(color: Color, onRemove: (() -> Unit)?) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    // La web solo sube la opacidad con `hover:opacity-100`; foco/press no la cambian.
    val emphasized = hovered
    val reduceMotion = ReEndTheme.reduceMotion
    val alpha by animateFloatAsState(
        targetValue = if (emphasized) 1f else ReEndOpacity.muted,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else ReEndDuration.fast,
            easing = ReEndEasing.default,
        ),
        label = "badgeRemoveOpacity",
    )

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val textStyle = remember(color) {
        TextStyle(
            fontFamily = JetBrainsMono,
            fontSize = 10.sp,
            lineHeight = 10.sp,
            color = color,
        )
    }
    // Tamaño que reporta el slot original: solo el glifo, nunca los 48dp táctiles.
    val visualSize = remember(textStyle, density, textMeasurer) {
        textMeasurer.measure(text = "×", style = textStyle).size
    }
    val touchSizePx = with(density) { ReEndBadgeRemoveTouchTarget.roundToPx() }

    Box(
        modifier = Modifier
            // `ml-0.5` — el gap del Row (6dp) + 2dp = 8dp del label al "×".
            .padding(start = 2.dp)
            // Mide el área táctil a 48dp, la centra sobre el glifo y reporta el tamaño
            // original para que la fila del badge conserve su altura visual (~21dp).
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints.fixed(touchSizePx, touchSizePx),
                )
                layout(visualSize.width, visualSize.height) {
                    placeable.place(
                        x = (visualSize.width - touchSizePx) / 2,
                        y = (visualSize.height - touchSizePx) / 2,
                    )
                }
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ReEndBadgeRemoveTouchTarget)
                // `opacity-50 hover:opacity-100 transition-opacity`
                .graphicsLayer { this.alpha = alpha }
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClickLabel = "Remove",
                    role = Role.Button,
                    onClick = { onRemove?.invoke() },
                )
                .semantics { contentDescription = "Remove" },
        ) {
            Text(
                text = "×",
                style = textStyle,
                modifier = Modifier.then(
                    if (focused) {
                        Modifier.reEndCurrentRing(BadgeShape, color)
                    } else {
                        Modifier
                    },
                ),
            )
        }
    }
}
