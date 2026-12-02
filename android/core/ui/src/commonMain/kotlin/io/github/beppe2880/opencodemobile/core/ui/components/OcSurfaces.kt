package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndClipCornerShape
import com.selios.reend.foundation.theme.ReEndCutCornerShape
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcStateColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.coroutines.delay

/** Hairline-bordered surface. Clickable when [onClick] is provided. */
@Composable
fun OcCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = OcTheme.colors.bgBase,
    borderColor: Color = OcTheme.colors.borderBase,
    shape: Shape = ReEndClipCornerShape(12.dp),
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
fun OcSectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = androidx.compose.ui.text.TextStyle(
            fontFamily = Orbitron,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            letterSpacing = 0.12.em,
        ),
        color = OcTheme.colors.textMuted,
        modifier = modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm),
    )
}

/** Pill badge with semantic state colors. */
@Composable
fun OcBadge(text: String, colors: OcStateColors, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = androidx.compose.ui.text.TextStyle(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 0.08.em,
        ),
        color = colors.fg,
        modifier = modifier
            .clip(ReEndClipCornerShape(8.dp))
            .background(colors.bg)
            .border(1.dp, colors.border, ReEndClipCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/**
 * Consola Ice: número de registro `No.001` para filas de listas (sheets, colas, grupos).
 * Relleno ice = posición actual/seleccionado; chip quieto en otro caso.
 */
@Composable
fun OcLedgerTag(number: Int, current: Boolean = false, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Text(
        text = "No." + number.toString().padStart(3, '0'),
        style = androidx.compose.ui.text.TextStyle(
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            letterSpacing = 0.08.em,
            fontFeatureSettings = "tnum",
        ),
        color = if (current) c.onAccent else c.textMuted,
        maxLines = 1,
        modifier = modifier
            .clip(ReEndClipCornerShape(6.dp))
            .background(if (current) c.bgAccent else c.layer02)
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .testTag("ledger_tag_$number"),
    )
}

/** Rounded-square avatar with the project initial, as in the web session list. */
@Composable
fun OcProjectAvatar(name: String, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    val c = OcTheme.colors
    val initial = name.trim().trimStart('/', '.').firstOrNull()?.uppercaseChar()?.toString() ?: "/"
    Box(
        modifier = modifier
            .size(size)
            .clip(ReEndCutCornerShape(cutSize = 6.dp, corner = ReEndCutCornerShape.Corner.TopRight))
            .background(c.layer03)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            style = androidx.compose.ui.text.TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.48f).sp,
            ),
            color = c.textAccent,
        )
    }
}

/**
 * Diamond that marks a running session or live work. It does not pulse: an always-on
 * animation made the session list and the chat repaint at the display rate for as long as
 * they were open, which drained the battery without adding information.
 */
@Composable
fun OcPulsingDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp, pulsing: Boolean = true) {
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { rotationZ = 45f }
            .drawBehind { drawRect(color = color) },
    )
}

/**
 * Small loading arc. It advances in 30-degree steps on a ~100 ms timer: an indeterminate
 * [CircularProgressIndicator] repaints every frame while visible, which kept live chats and
 * running rows at the display refresh rate.
 */
@Composable
fun OcSpinner(modifier: Modifier = Modifier, size: Dp = 14.dp, color: Color = OcTheme.colors.textMuted) {
    var step by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(100)
            step = (step + 1) % 12
        }
    }
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        drawArc(
            color = color,
            startAngle = step * 30f,
            sweepAngle = 270f,
            useCenter = false,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
        )
    }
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
