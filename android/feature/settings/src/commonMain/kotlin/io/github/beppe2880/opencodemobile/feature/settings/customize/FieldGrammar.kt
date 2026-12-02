package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.saira
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment

/*
 * The field-bloom grammar of Settings, built on the committed ReEnd primitives: square
 * switches, ink-filled segmented controls, and the reading-index rows with the trace-bar
 * press feedback. Behavior, testTags and strings stay those of the app.
 */

/** How a Settings row answers a press: the trace bar drops on the left and the row shifts right. */
internal object FieldRowMotion {
    const val PRESS_MS = 200
    val TRACE_DP = 4.dp
    val SHIFT_DP = 6.dp

    /** The mech move of a switch knob. */
    const val KNOB_MS = 280
}

/**
 * The press feedback of an index row: a trace bar 4dp on the left that falls while pressed
 * and the row shifted 6dp, 200ms snap; reduced motion makes both a snap.
 */
@Composable
private fun Modifier.rowPressTrace(pressed: Boolean): Modifier {
    val reduceMotion = ReEndTheme.reduceMotion
    val trace by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else FieldRowMotion.PRESS_MS, easing = ReEndEasing.snap),
        label = "fieldRowTrace",
    )
    val shift by animateDpAsState(
        targetValue = if (pressed) FieldRowMotion.SHIFT_DP else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else FieldRowMotion.PRESS_MS, easing = ReEndEasing.snap),
        label = "fieldRowShift",
    )
    val colors = ReEndTheme.colors
    return drawBehind {
        if (trace > 0f) {
            drawRect(
                colors.trace,
                size = androidx.compose.ui.geometry.Size(FieldRowMotion.TRACE_DP.toPx(), size.height * trace),
            )
        }
        // The hairline under every index row.
        drawLine(
            colors.border,
            start = Offset(0f, size.height - 0.5.dp.toPx()),
            end = Offset(size.width, size.height - 0.5.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
        )
    }.graphicsLayer { translationX = shift.toPx() }
}

/** The `// AREA` eyebrow that opens a group of the reading index. */
@Composable
internal fun IndexEyebrow(text: String, modifier: Modifier = Modifier) {
    ReEndEyebrow(
        text.uppercase(),
        slash = true,
        modifier = modifier.padding(start = 4.dp, top = 2.dp, bottom = 2.dp).semantics { heading() },
    )
}

/**
 * One row of the reading index: the name in Saira 600 16sp and a one-line description in
 * Inter 13 muted, the chevron on the right, a hairline under it, and the press feedback.
 */
@Composable
internal fun IndexRow(
    title: String,
    description: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.background(colors.surface1) else Modifier)
            // The open category keeps its trace bar: it reads as current.
            .rowPressTrace(pressed || selected)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onClick()
                    }
                } else {
                    Modifier
                },
            )
            .heightIn(min = 64.dp)
            .padding(start = 4.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontFamily = saira(600), fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 16.sp * 1.4f),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (description.isNotEmpty()) {
                Text(
                    text = description,
                    style = TextStyle(fontFamily = Inter, fontSize = 13.sp, lineHeight = 13.sp * 1.45f),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke(this)
        Text(
            text = "›",
            style = TextStyle(fontFamily = saira(600), fontSize = 20.sp, lineHeight = 20.sp),
            color = colors.textTertiary,
        )
    }
}

/** The square switch: ON = accent track + ink square knob, OFF = chip track + panel knob. */
@Composable
internal fun SquareSwitch(checked: Boolean, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val x by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else FieldRowMotion.KNOB_MS, easing = ReEndEasing.mech),
        label = "squareKnob",
    )
    Box(
        modifier = modifier
            .size(width = 40.dp, height = 22.dp)
            .background(if (enabled && checked) colors.primary else colors.surface3)
            .border(1.dp, if (checked && enabled) colors.foreground else colors.borderStrong),
    ) {
        Box(
            Modifier
                .offset(x = x, y = 2.dp)
                .size(16.dp)
                .background(if (checked) colors.foreground else colors.surface1)
                .border(1.dp, colors.borderStrong),
        )
    }
}

/** The row of a switch option, like OcSwitchRow but with the square switch. */
@Composable
internal fun FieldSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCheckedChange(it)
                },
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = TextStyle(fontFamily = saira(500), fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 15.sp * 1.4f),
                color = if (enabled) colors.textPrimary else colors.textDisabled,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = TextStyle(fontFamily = Inter, fontSize = 12.sp, lineHeight = 12.sp * 1.5f),
                    color = colors.textSecondary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        SquareSwitch(checked = checked, enabled = enabled)
    }
}

/**
 * The segmented control: an ink thin frame, hairline separators, and the current segment
 * filled with ink and reversed text (never the accent, which marks navigation "current").
 */
@Composable
internal fun <T> FieldSegmentedControl(
    segments: List<OcSegment<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, colors.foreground)
            .selectableGroup(),
    ) {
        segments.forEachIndexed { index, segment ->
            val isSelected = segment.value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .background(if (isSelected) colors.foreground else Color.Transparent)
                    .drawBehind {
                        if (index > 0) {
                            drawLine(
                                colors.border,
                                start = Offset(0.5.dp.toPx(), 0f),
                                end = Offset(0.5.dp.toPx(), size.height),
                                strokeWidth = 1.dp.toPx(),
                            )
                        }
                    }
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSelect(segment.value)
                        },
                    )
                    .testTag(segment.testTag),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = segment.label,
                    style = TextStyle(
                        fontFamily = saira(600),
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 13.sp,
                        lineHeight = 13.sp * 1.4f,
                    ),
                    color = if (isSelected) colors.background else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
