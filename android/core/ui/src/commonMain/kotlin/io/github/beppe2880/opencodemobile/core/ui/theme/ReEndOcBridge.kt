package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.runtime.Immutable
import com.selios.reend.foundation.theme.ReEndColors

/**
 * Bridges the ReEnd token set into the legacy [OcColors] surface used by existing
 * screens. The application chrome (backgrounds, text, borders, actions, states) comes
 * from ReEnd; syntax, markdown, diff and terminal colours still come from the selected
 * OpenCode theme.
 */
@Immutable
private data class ReEndState(
    val fg: androidx.compose.ui.graphics.Color,
    val bg: androidx.compose.ui.graphics.Color,
    val border: androidx.compose.ui.graphics.Color,
)

private fun ReEndColors.state(
    fg: androidx.compose.ui.graphics.Color,
    soft: androidx.compose.ui.graphics.Color,
): OcStateColors = OcStateColors(
    fg = fg,
    bg = soft,
    border = fg.copy(alpha = 0.35f),
)

fun ReEndColors.toOcColors(syntax: OcColors): OcColors = syntax.copy(
    isDark = isDark,
    bgDeep = background,
    bgBase = surface1,
    layer01 = surface1,
    layer02 = surface2,
    layer03 = surface3,
    layer04 = surfaceHover,
    bgInverse = primary,
    bgAccent = primary,
    onAccent = primaryForeground,
    textBase = foreground,
    textMuted = mutedForeground,
    textFaint = textMuted,
    // El acento puro (#FFFA00) es invisible como texto en el tema claro (1.1:1):
    // en claro el acento tipográfico es ámbar oscuro legible; en oscuro, el acento.
    textAccent = if (isDark) primary else androidx.compose.ui.graphics.Color(0xFF7A5B00),
    textInverse = primaryForeground,
    textCodePath = blueLight,
    bgCodePath = surface2,
    borderBase = border,
    borderMuted = border,
    borderStrong = borderStrong,
    borderFocus = ring,
    iconBase = foreground,
    iconMuted = mutedForeground,
    userBubbleBg = surface2,
    // El texto del prompt del usuario marca posición: trace (tinta en claro, acento en oscuro).
    userBubbleText = trace,
    scrim = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.72f),
    success = state(green, greenSoft),
    warning = state(orange, orangeSoft),
    danger = state(destructive, redSoft),
    info = state(blue, surface2),
    agents = OcAgentColors(
        build = primary,
        plan = purple,
        explore = orange,
        review = green,
        writer = blue,
    ),
)
