package com.selios.reend.components.core

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndShadowSpec
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndBoxShadow

/** Tamaños del `Avatar` React (`xs/sm/md/lg/xl/2xl`). */
enum class ReEndAvatarSize { Xs, Sm, Md, Lg, Xl, Xxl }

/** Estados del `Avatar` React (`online/offline/busy/away`). */
enum class ReEndAvatarStatus { Online, Offline, Busy, Away }

internal data class ReEndAvatarMetrics(
    val size: Dp,
    val fontSize: TextUnit,
    /** Line-height Tailwind de la clase de texto (`text-[10px]`, `text-sm`, …). */
    val lineHeight: TextUnit,
)

internal fun reEndAvatarMetrics(size: ReEndAvatarSize): ReEndAvatarMetrics = when (size) {
    // text-[10px] → hereda 1.5 = 15px
    ReEndAvatarSize.Xs -> ReEndAvatarMetrics(24.dp, 10.sp, 15.sp)
    // text-xs → 12/16
    ReEndAvatarSize.Sm -> ReEndAvatarMetrics(32.dp, 12.sp, 16.sp)
    // text-sm → 14/20
    ReEndAvatarSize.Md -> ReEndAvatarMetrics(40.dp, 14.sp, 20.sp)
    // text-lg → 18/28
    ReEndAvatarSize.Lg -> ReEndAvatarMetrics(56.dp, 18.sp, 28.sp)
    // text-2xl → 24/32
    ReEndAvatarSize.Xl -> ReEndAvatarMetrics(80.dp, 24.sp, 32.sp)
    // text-4xl → 36/40
    ReEndAvatarSize.Xxl -> ReEndAvatarMetrics(120.dp, 36.sp, 40.sp)
}

internal fun reEndAvatarStatusColor(colors: ReEndColors, status: ReEndAvatarStatus): Color = when (status) {
    ReEndAvatarStatus.Online -> colors.green
    ReEndAvatarStatus.Offline -> colors.mutedForeground.copy(alpha = 0.5f)
    ReEndAvatarStatus.Busy -> colors.destructive
    ReEndAvatarStatus.Away -> colors.orange
}

internal val ReEndAvatarStatus.label: String
    get() = when (this) {
        ReEndAvatarStatus.Online -> "online"
        ReEndAvatarStatus.Offline -> "offline"
        ReEndAvatarStatus.Busy -> "busy"
        ReEndAvatarStatus.Away -> "away"
    }

/**
 * Deriva las iniciales de [name]: primera letra/número de cada palabra, como máximo
 * [max] caracteres y en mayúsculas. Devuelve `""` si no hay ninguna palabra válida.
 */
internal fun reEndAvatarInitials(name: String, max: Int = 2): String =
    name.trim()
        .split(Regex("\\s+"))
        .asSequence()
        .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() }
        .take(max.coerceAtLeast(0))
        .joinToString("")

/**
 * Avatar ReEnd — portado de `Avatar` (6 tamaños, clip-corner, dot de estado ◆ y fallback
 * de iniciales/slot). Si [image] es `null` se muestra [fallback] o, en su defecto,
 * [initials] o las iniciales derivadas de [name]; si no hay ninguno se muestra la
 * superficie vacía.
 */
@Composable
fun ReEndAvatar(
    modifier: Modifier = Modifier,
    size: ReEndAvatarSize = ReEndAvatarSize.Md,
    status: ReEndAvatarStatus? = null,
    image: Painter? = null,
    imageContentDescription: String? = null,
    initials: String? = null,
    fallback: (@Composable () -> Unit)? = null,
    name: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val m = reEndAvatarMetrics(size)
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()
    val avatarShape = ReEndClipCornerShape(8.dp)
    val fallbackInitials = initials
        ?: name?.let { reEndAvatarInitials(it) }?.takeIf { it.isNotEmpty() }

    // `hover:drop-shadow-[0_0_6px_rgba(255,212,41,0.5)] transition-all duration-200`
    val glow by animateFloatAsState(
        // prefers-reduced-motion recorta la duración, no el estado final.
        targetValue = if (hovered || pressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 200),
        label = "avatarGlow",
    )

    Box(
        modifier = modifier
            .hoverable(interactionSource = interaction)
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = avatarShape,
                color = colors.primary,
                inset = true,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(m.size)
                .reEndBoxShadow(
                    ReEndShadowSpec(
                        color = colors.primary.copy(alpha = 0.5f * glow),
                        blur = 6.dp,
                    ),
                    avatarShape,
                )
                .clip(avatarShape)
                .background(colors.surface2),
        ) {
            when {
                image != null -> Image(
                    painter = image,
                    contentDescription = imageContentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                fallback != null -> fallback()
                fallbackInitials != null -> Text(
                    text = fallbackInitials.uppercase(),
                    style = TextStyle(
                        fontFamily = Orbitron,
                        fontSize = m.fontSize,
                        lineHeight = m.lineHeight,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
        if (status != null) {
            Text(
                text = "◆",
                fontSize = 10.sp,
                lineHeight = 10.sp,
                color = reEndAvatarStatusColor(colors, status),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .semantics { contentDescription = status.label },
            )
        }
    }
}
