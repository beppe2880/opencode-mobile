package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme

/** Agents the user can pick as primary: not hidden and not subagent-only. */
fun List<Agent>.selectablePrimary(): List<Agent> = filter { !it.hidden && it.mode != AgentMode.Subagent }

/** Horizontally scrolling agent chips with their agent color. */
@Composable
fun OcAgentChips(
    agents: List<Agent>,
    selected: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "agent",
) {
    val c = OcTheme.colors
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        agents.forEach { agent ->
            OcChip(
                text = agent.name.replaceFirstChar { it.uppercase() },
                selected = agent.id == selected,
                onClick = { onSelect(agent.id) },
                dotColor = c.agents.forAgent(agent.id),
                choiceRole = Role.RadioButton,
                // A bounded width: in this horizontally scrolling row the chip's weighted label
                // would otherwise get no space at all.
                modifier = Modifier.widthIn(max = 240.dp).testTag("${testTagPrefix}_${agent.id}"),
            )
        }
    }
}

/**
 * A model [name] followed by its [variant] in the muted color, on one line. When space is short
 * the variant is ellipsized first, then the name: the name is measured first without a weight
 * and takes what it needs, the variant only gets the width that is left.
 */
@Composable
fun OcModelName(
    name: String,
    variant: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    nameModifier: Modifier = Modifier,
    variantModifier: Modifier = Modifier,
    variantStyle: TextStyle = style,
) {
    val c = OcTheme.colors
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // The variant shows, ellipsized if needed, only when at least its first letters fit next to
    // the whole name: a bare "…" says nothing (screen readers get the full label anyway).
    val variantMinWidth = remember(variant, variantStyle, density) {
        variant?.let { measurer.measure(it.take(VARIANT_MIN_CHARS) + "…", variantStyle, maxLines = 1).size.width }
    }
    val gap = with(density) { OcSpacing.xs.roundToPx() }
    Layout(
        modifier = modifier,
        content = {
            Text(name, style = style, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = nameModifier)
            if (variant != null) {
                Text(variant, style = variantStyle, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = variantModifier)
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0)
        val namePlaceable = measurables[0].measure(loose)
        val room = constraints.maxWidth - namePlaceable.width - gap
        val variantPlaceable = measurables.getOrNull(1)?.takeIf { variantMinWidth != null && room >= variantMinWidth }
            ?.measure(loose.copy(maxWidth = room))
        val width = namePlaceable.width + (variantPlaceable?.let { gap + it.width } ?: 0)
        val height = maxOf(namePlaceable.height, variantPlaceable?.height ?: 0)
        layout(width.coerceAtLeast(constraints.minWidth), height) {
            namePlaceable.placeRelative(0, (height - namePlaceable.height) / 2)
            variantPlaceable?.placeRelative(namePlaceable.width + gap, (height - variantPlaceable.height) / 2)
        }
    }
}

/** Letters of the variant that must fit for it to show ("Med…"). */
private const val VARIANT_MIN_CHARS = 3
