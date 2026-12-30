package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ProjectIcon
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcStateColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.projectTile

/** Hairline-bordered surface. Clickable when [onClick] is provided. */
@Composable
fun OcCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = OcTheme.colors.bgBase,
    borderColor: Color = OcTheme.colors.borderBase,
    shape: Shape = RoundedCornerShape(OcRadius.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border) {
            Column(content = content)
        }
    } else {
        Surface(modifier = modifier, shape = shape, color = color, border = border) {
            Column(content = content)
        }
    }
}

@Composable
fun OcDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, thickness = 1.dp, color = OcTheme.colors.borderMuted)
}

/** Small uppercase-free section caption, like the "Today" headers of the web UI. */
@Composable
fun OcSectionHeader(text: String, modifier: Modifier = Modifier, inset: Boolean = true) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = OcTheme.colors.textMuted,
        modifier = modifier.padding(horizontal = if (inset) OcSpacing.gutter else 0.dp, vertical = OcSpacing.sm),
    )
}

/** Pill badge with semantic state colors. */
@Composable
fun OcBadge(text: String, colors: OcStateColors, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = colors.fg,
        modifier = modifier
            .clip(RoundedCornerShape(OcRadius.xs))
            .background(colors.bg)
            .border(1.dp, colors.border, RoundedCornerShape(OcRadius.xs))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/**
 * Rounded-square avatar of a project: its [icon], else the initial of [name], as in the web session
 * list, on the color chosen on the server. Decorative: the project's name is always next to it.
 */
@Composable
fun OcProjectAvatar(name: String, modifier: Modifier = Modifier, icon: ProjectIcon? = null, size: Dp = 20.dp) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.xs)
    val entry = icon?.image?.let { projectIconEntry(it, size) }
    val image = entry?.image
    if (image != null) {
        // A see-through logo as dark, or as light, as the page behind it gets a tile it stands out on.
        val backing = when {
            !image.transparent -> Color.Transparent
            c.isDark && image.brightness < DARK_LOGO -> c.bgInverse
            !c.isDark && image.brightness > LIGHT_LOGO -> c.iconBase
            else -> Color.Transparent
        }
        Image(
            bitmap = image.bitmap,
            contentDescription = null,
            modifier = modifier.size(size).clip(shape).background(backing),
        )
        return
    }
    val chosen = c.projectTile(icon?.color)
    val tile = chosen ?: if (c.isDark) c.layer03 else c.iconBase
    val initial = name.trim().trimStart('/', '.').firstOrNull()?.uppercaseChar()?.toString() ?: "/"
    Box(
        modifier = modifier.size(size).clip(shape).background(tile).clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        // While the icon is read, for a moment after the first start, the tile stays empty: no letter flashes by.
        if (icon?.image == null || entry != null) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (chosen != null) Color.White else if (c.isDark) c.textBase else c.bgBase,
            )
        }
    }
}

/** What is known of the icon in [data] at [size]; null until it is decoded. */
@Composable
private fun projectIconEntry(data: String, size: Dp): ProjectIcons.Entry? {
    val side = with(LocalDensity.current) { size.roundToPx() }
    val key = remember(data, side) { ProjectIcons.Key(data, side) }
    var entry by remember(key) { mutableStateOf(ProjectIcons.known(key)) }
    if (entry == null) LaunchedEffect(key) { entry = ProjectIcons.load(key) }
    return entry
}

private const val DARK_LOGO = 0.12f
private const val LIGHT_LOGO = 0.75f

/**
 * Dot that pulses while something is running. A [ring] draws only the outline, a shape that tells
 * running work apart from a filled unread dot in a still frame and in grayscale.
 */
@Composable
fun OcPulsingDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp, pulsing: Boolean = true, ring: Boolean = false) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "pulse")
        val value by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
            label = "pulseAlpha",
        )
        value
    } else {
        1f
    }
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                if (ring) {
                    val stroke = RING_STROKE.toPx()
                    drawCircle(color = color, alpha = alpha, radius = (this.size.minDimension - stroke) / 2, style = Stroke(stroke))
                } else {
                    drawCircle(color = color, alpha = alpha)
                }
            },
    )
}

private val RING_STROKE = 2.dp

@Composable
fun OcSpinner(modifier: Modifier = Modifier, size: Dp = 14.dp, color: Color = OcTheme.colors.textMuted) {
    CircularProgressIndicator(modifier = modifier.size(size), strokeWidth = 1.5.dp, color = color)
}

/** Shimmering placeholder block used by skeleton loaders. */
@Composable
fun OcSkeleton(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(OcRadius.xs)) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    Box(
        modifier = modifier
            .clip(shape)
            .alpha(alpha)
            .background(OcTheme.colors.layer03),
    )
}

/** Centered, width-limited container keeping content readable on large screens. */
@Composable
fun OcContentWidth(
    modifier: Modifier = Modifier,
    maxWidth: Dp = OcSpacing.contentMaxWidth,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth(), content = content)
    }
}

/** Status dot in a small circle, e.g. connection state. */
@Composable
fun OcStatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
fun OcCaption(text: String, modifier: Modifier = Modifier, color: Color = OcTheme.colors.textFaint) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        textAlign = TextAlign.Start,
        modifier = modifier,
    )
}

/** Fixed-height spacer for vertical rhythm. */
@Composable
fun OcVSpace(height: Dp) {
    Box(Modifier.height(height))
}
