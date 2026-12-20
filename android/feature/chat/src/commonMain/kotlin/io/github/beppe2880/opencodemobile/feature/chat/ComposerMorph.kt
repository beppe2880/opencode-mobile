package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcRoundIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_composer_expand
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_composer_placeholder
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_start
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_stop
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_record
import org.jetbrains.compose.resources.stringResource
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Short and snappy, settling in about 200 ms with no visible bounce: the box and the header share it. */
private val MORPH_SPRING = spring<Float>(dampingRatio = 0.9f, stiffness = 500f)

/** 0 while [collapsed] is false, 1 once true, moving with the morph spring; instant with [reducedMotion]. */
@Composable
internal fun rememberCollapseProgress(collapsed: Boolean, reducedMotion: Boolean): State<Float> {
    val progress = remember { Animatable(if (collapsed) 1f else 0f) }
    LaunchedEffect(collapsed, reducedMotion) {
        val target = if (collapsed) 1f else 0f
        if (reducedMotion) progress.snapTo(target) else progress.animateTo(target, MORPH_SPRING)
    }
    return progress.asState()
}

/**
 * Slides the content up out of its own bounds by [fraction] (0 shown, 1 gone), giving the room it
 * leaves to what is below; read while laying out, so the slide recomposes nothing.
 */
internal fun Modifier.slideAwayUp(fraction: () -> Float): Modifier = clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val f = fraction().coerceIn(0f, 1f)
    val height = (placeable.height * (1f - f)).roundToInt()
    layout(placeable.width, height) { placeable.placeRelative(0, height - placeable.height) }
}

/** The full box is gone by this point of the morph; the pill starts to appear at [PILL_FADE_START]. */
private const val FULL_FADE_END = 0.55f
private const val PILL_FADE_START = 0.35f

/** How much the full box sinks as it fades, and how small the pill starts. */
private const val FULL_SINK = 0.05f
private const val PILL_START_SCALE = 0.9f

private val PILL_MIN_WIDTH = 240.dp
private val PILL_MAX_WIDTH = 420.dp
private const val PILL_WIDTH_FRACTION = 0.72f
private val PILL_MIN_HEIGHT = 44.dp
private val FULL_ELEVATION = 2.dp
private val PILL_ELEVATION = 6.dp
private val OUTLINE_WIDTH = 1.dp

/**
 * The message box's frame, morphing between the full [content] and the [pill] when [compact]
 * changes: its size, corner radius and shadow follow one spring while the full content sinks and
 * fades and the pill grows in its place, both centered, so nothing jumps. The full content stays
 * composed (its text, focus and recorder are kept) but is hidden from screen readers while compact.
 * The progress is read only while laying out and drawing: the morph recomposes nothing.
 * Instant with [reducedMotion].
 */
@Composable
internal fun MorphingComposerFrame(
    compact: Boolean,
    reducedMotion: Boolean,
    outline: State<Color>,
    pill: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val c = OcTheme.colors
    val progress = rememberCollapseProgress(compact, reducedMotion)
    val pillShown by remember { derivedStateOf { progress.value > 0f } }
    val background = c.bgBase
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.contentColorFor(background)) {
        Layout(
            contents = listOf(
                {
                    Box(
                        Modifier
                            .graphicsLayer {
                                val p = progress.value
                                alpha = 1f - (p / FULL_FADE_END).coerceIn(0f, 1f)
                                val scale = 1f - FULL_SINK * p.coerceIn(0f, 1f)
                                scaleX = scale
                                scaleY = scale
                            }
                            .then(if (compact) Modifier.clearAndSetSemantics { } else Modifier),
                    ) { content() }
                },
                {
                    if (compact || pillShown) {
                        Box(
                            Modifier.graphicsLayer {
                                val p = progress.value.coerceIn(0f, 1f)
                                alpha = ((p - PILL_FADE_START) / (1f - PILL_FADE_START)).coerceIn(0f, 1f)
                                val scale = PILL_START_SCALE + (1f - PILL_START_SCALE) * p
                                scaleX = scale
                                scaleY = scale
                            },
                        ) { pill() }
                    }
                },
            ),
            modifier = modifier
                .semantics { isTraversalGroup = true }
                .graphicsLayer {
                    val p = progress.value
                    shape = morphShape(p, size.height)
                    clip = true
                    shadowElevation = lerp(FULL_ELEVATION.toPx(), PILL_ELEVATION.toPx(), p.coerceIn(0f, 1f))
                }
                .drawWithContent {
                    val shape = morphShape(progress.value, size.height)
                    val frame = shape.createOutline(size, layoutDirection, this)
                    drawOutline(frame, background)
                    drawContent()
                    // Centered on the clipped edge: half of it shows, OUTLINE_WIDTH wide.
                    drawOutline(frame, outline.value, style = Stroke(OUTLINE_WIDTH.toPx() * 2))
                },
        ) { (fullMeasurables, pillMeasurables), constraints ->
            val fullConstraints = if (constraints.hasBoundedWidth) {
                constraints.copy(minWidth = constraints.maxWidth, minHeight = 0)
            } else {
                constraints.copy(minHeight = 0)
            }
            val full = fullMeasurables.first().measure(fullConstraints)
            val pillWidth = pillWidth(full.width)
            val pillPlaceable = pillMeasurables.firstOrNull()?.measure(
                Constraints(minWidth = pillWidth, maxWidth = pillWidth, maxHeight = constraints.maxHeight),
            )
            if (pillPlaceable == null) {
                layout(full.width, full.height) { full.place(0, 0) }
            } else {
                val p = progress.value
                val width = lerp(full.width.toFloat(), pillPlaceable.width.toFloat(), p).roundToInt().coerceAtLeast(0)
                val height = lerp(full.height.toFloat(), pillPlaceable.height.toFloat(), p).roundToInt().coerceAtLeast(0)
                layout(width, height) {
                    full.place((width - full.width) / 2, (height - full.height) / 2)
                    pillPlaceable.place((width - pillPlaceable.width) / 2, (height - pillPlaceable.height) / 2)
                }
            }
        }
    }
}

/** From the box's rounded rectangle to a capsule. */
private fun Density.morphShape(progress: Float, height: Float): Shape =
    RoundedCornerShape(lerp(OcRadius.xl.toPx(), height / 2f, progress.coerceIn(0f, 1f)).coerceAtLeast(0f))

/** Narrower than the box, so it reads as a pill floating over the chat, never wider than the box. */
private fun Density.pillWidth(fullWidth: Int): Int {
    val wanted = min((fullWidth * PILL_WIDTH_FRACTION).roundToInt(), PILL_MAX_WIDTH.roundToPx())
    return min(fullWidth, max(PILL_MIN_WIDTH.roundToPx(), wanted))
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

/**
 * The compact message box: the agent's dot, the placeholder and the main action (Stop while the
 * agent works, otherwise the microphone when there is one). A tap anywhere else brings the full
 * box back through [onExpand]; screen readers hear the placeholder and the action that expands it.
 */
@Composable
internal fun CompactComposer(
    state: ChatState,
    voice: VoiceInput?,
    onEvent: (ChatEvent) -> Unit,
    onDictate: () -> Unit,
    onExpand: () -> Unit,
) {
    val c = OcTheme.colors
    val haptics = LocalHapticFeedback.current
    val placeholder = stringResource(Res.string.chat_composer_placeholder)
    Row(
        modifier = Modifier
            .heightIn(min = PILL_MIN_HEIGHT)
            .clickable(onClickLabel = stringResource(Res.string.chat_composer_expand), role = Role.Button, onClick = onExpand)
            .semantics { contentDescription = placeholder }
            .padding(start = OcSpacing.md, end = OcSpacing.xxs)
            .testTag("chat_composer_compact"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        OcStatusDot(c.agents.forAgent(state.agent ?: state.agents.firstOrNull()?.id ?: "build"))
        Text(
            placeholder,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textFaint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clearAndSetSemantics { },
        )
        when {
            state.running -> OcRoundIconButton(
                icon = Icons.Filled.Stop,
                contentDescription = stringResource(Res.string.chat_stop),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEvent(ChatEvent.Stop)
                },
                enabled = !state.stopping,
                container = c.danger.bg,
                content = c.danger.fg,
                size = 30.dp,
                modifier = Modifier.testTag("chat_compact_stop_button"),
            )
            voice != null -> OcIconButton(
                icon = Icons.Outlined.Mic,
                contentDescription = stringResource(if (voice.cloud != null) Res.string.chat_voice_record else Res.string.chat_dictation_start),
                onClick = onDictate,
                modifier = Modifier.testTag("chat_compact_mic_button"),
            )
            else -> Box(Modifier.padding(end = OcSpacing.sm))
        }
    }
}
