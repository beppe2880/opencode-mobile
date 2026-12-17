package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardDoubleArrowDown
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.promptHideIdleMs
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nav_preview_agents
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nav_preview_bottom
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nav_preview_description
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nav_preview_reading
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nav_preview_shells
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards.BRunningDots
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Sample counts of the preview: shells and subagents running, and the prompt being read of all of them. */
private const val SAMPLE_SHELLS = 3
private const val SAMPLE_AGENTS = 2
private const val SAMPLE_POSITION = "12 / 38"

/** At the latest message the prompt read is the last one. */
private const val SAMPLE_LAST_POSITION = "38 / 38"

/**
 * With the idle setting on, the preview plays a scroll ([PREVIEW_SCROLL_MS], buttons shown), then the
 * wait set before they hide, then a rest long enough to see them gone ([PREVIEW_REST_MS]), so a short
 * wait does not make it blink.
 */
private const val PREVIEW_SCROLL_MS = 1_200L
private const val PREVIEW_REST_MS = 2_000L

/**
 * The row above the message box as the navigation settings draw it, in the two places it matters:
 * while reading earlier messages and at the latest message. Changes with every switch: the prompt
 * toolbar or the small way back down, the arrows, the list button with its number on either side,
 * the jump to the latest message, the counters compact or worded, and the buttons resting when idle.
 * Drawn like the chat with sample counts; screen readers hear one description of it.
 */
@Composable
internal fun NavigationPreview(settings: AppSettings, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val description = stringResource(Res.string.settings_nav_preview_description)
    // With the idle setting on, the buttons rest and come back, as after scrolling stops.
    var resting by remember { mutableStateOf(false) }
    val idleMs = promptHideIdleMs(settings.chatPromptHideIdleMs)
    // Starts over with each change, so a new wait shows at once.
    LaunchedEffect(settings.chatPromptToolbar && settings.chatPromptHideIdle, idleMs) {
        resting = false
        if (!(settings.chatPromptToolbar && settings.chatPromptHideIdle)) return@LaunchedEffect
        while (true) {
            delay(PREVIEW_SCROLL_MS + idleMs)
            resting = true
            delay(PREVIEW_REST_MS)
            resting = false
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md)
            .clearAndSetSemantics { contentDescription = description }
            .testTag("settings_navigation_preview"),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        PreviewScene(stringResource(Res.string.settings_nav_preview_reading)) {
            if (settings.chatPromptToolbar) {
                PreviewTranscript()
                PreviewToolbar(settings, SAMPLE_POSITION, atLatest = false, resting = resting, Modifier.testTag("settings_navigation_preview_toolbar"))
            } else {
                Box {
                    PreviewTranscript()
                    // The small way back down, at the end side.
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = OcSpacing.lg)
                            .size(28.dp)
                            .background(c.layer02, CircleShape)
                            .testTag("settings_navigation_preview_jump"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.ArrowDownward, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(16.dp))
                    }
                }
                PreviewChipRow(settings)
            }
        }
        PreviewScene(stringResource(Res.string.settings_nav_preview_bottom)) {
            PreviewTranscript()
            if (settings.chatPromptToolbar && settings.chatPromptArrowsAtBottom) {
                PreviewToolbar(settings, SAMPLE_LAST_POSITION, atLatest = true, resting = resting)
            } else {
                PreviewChipRow(settings)
            }
        }
    }
}

/** A titled scene: a few lines of chat, the row under test and the message box. */
@Composable
private fun PreviewScene(title: String, content: @Composable () -> Unit) {
    val c = OcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = c.textMuted)
        Column(
            Modifier
                .fillMaxWidth()
                .background(c.bgBase, RoundedCornerShape(OcRadius.lg))
                .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.lg))
                .padding(OcSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            content()
            // The message box the row stands on.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .border(1.dp, c.borderFocus, RoundedCornerShape(OcRadius.lg)),
            )
        }
    }
}

/** Lines of an answer, so the row reads as sitting under the chat. */
@Composable
private fun PreviewTranscript() {
    val c = OcTheme.colors
    Column(Modifier.fillMaxWidth().padding(vertical = OcSpacing.xs), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(1f, 0.85f, 0.6f).forEach { width ->
            Box(Modifier.fillMaxWidth(width).height(6.dp).background(c.layer02, RoundedCornerShape(3.dp)))
        }
    }
}

/**
 * The prompt toolbar: the counters on the start side (worded when the setting asks and they fit,
 * otherwise compact), the list button with its [position] on the end side by the arrows or on the
 * start side, the arrows, and the jump to the latest message, which has nothing to do [atLatest].
 * [resting] fades the buttons as the idle setting does.
 */
@Composable
private fun PreviewToolbar(settings: AppSettings, position: String, atLatest: Boolean, resting: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val buttons by animateFloatAsState(if (resting) 0f else 1f, tween(300), label = "navigationPreviewRest")
    val index: @Composable () -> Unit = {
        if (settings.chatPromptIndex) {
            Row(
                Modifier.alpha(buttons).padding(horizontal = OcSpacing.xs).testTag("settings_navigation_preview_index"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                PreviewIcon(Icons.AutoMirrored.Outlined.List)
                if (settings.chatPromptPosition) {
                    Text(position, style = MaterialTheme.typography.labelMedium, color = c.textBase, maxLines = 1)
                }
            }
        }
    }
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.borderMuted))
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!settings.chatPromptIndexEnd) index()
            Box(Modifier.weight(1f)) { PreviewChips(settings) }
            if (settings.chatPromptIndexEnd) index()
            Row(Modifier.alpha(buttons)) {
                PreviewIcon(Icons.Outlined.KeyboardArrowUp)
                // No later prompt at the latest message.
                PreviewIcon(Icons.Outlined.KeyboardArrowDown, enabled = !atLatest)
                if (settings.chatPromptJumpLatest) PreviewIcon(Icons.Outlined.KeyboardDoubleArrowDown, enabled = !atLatest)
            }
        }
    }
}

/** The counters on their own above the message box, as in the toolbar. */
@Composable
private fun PreviewChipRow(settings: AppSettings) {
    Box(Modifier.fillMaxWidth()) { PreviewChips(settings) }
}

/**
 * The sample counters: worded when the setting asks and both fit, otherwise both compact, as the
 * chat switches them together.
 */
@Composable
private fun PreviewChips(settings: AppSettings) {
    if (!settings.runningChips) return
    val shells = pluralStringResource(Res.plurals.settings_nav_preview_shells, SAMPLE_SHELLS, SAMPLE_SHELLS)
    val agents = pluralStringResource(Res.plurals.settings_nav_preview_agents, SAMPLE_AGENTS, SAMPLE_AGENTS)
    val row: @Composable (Boolean) -> Unit = { compact ->
        Row(Modifier.testTag("settings_navigation_preview_chips"), horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            PreviewChip(Icons.Outlined.Terminal, SAMPLE_SHELLS, if (compact) null else shells)
            PreviewChip(Icons.Outlined.SmartToy, SAMPLE_AGENTS, if (compact) null else agents)
        }
    }
    if (settings.compactRunningChips) {
        row(true)
        return
    }
    SubcomposeLayout { constraints ->
        val loose = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        val wide = subcompose(false) { row(false) }.map { it.measure(loose) }
        val placeables = if ((wide.maxOfOrNull { it.width } ?: 0) <= constraints.maxWidth) {
            wide
        } else {
            subcompose(true) { row(true) }.map { it.measure(constraints.copy(minWidth = 0)) }
        }
        layout(placeables.maxOfOrNull { it.width } ?: 0, placeables.maxOfOrNull { it.height } ?: 0) {
            placeables.forEach { it.place(0, 0) }
        }
    }
}

/** A counter as the chat draws it: an icon and the count when compact, or its [words]. */
@Composable
private fun PreviewChip(icon: ImageVector, count: Int, words: String?) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(percent = 50)
    Row(
        Modifier
            .then(if (words == null) Modifier.widthIn(min = 44.dp) else Modifier)
            .heightIn(min = 24.dp)
            .background(c.layer01, shape)
            .border(1.dp, c.borderBase, shape)
            .padding(horizontal = OcSpacing.sm, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs, Alignment.CenterHorizontally),
    ) {
        if (words == null) {
            Icon(icon, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(12.dp))
            Text("$count", style = MaterialTheme.typography.labelSmall, color = c.textBase, maxLines = 1)
        } else {
            // Worded chips carry the running dots, as in the chat.
            BRunningDots(c.textMuted, height = 10.dp)
            Text(words, style = MaterialTheme.typography.labelSmall, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PreviewIcon(icon: ImageVector, enabled: Boolean = true) {
    val c = OcTheme.colors
    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = if (enabled) c.iconBase else c.textFaint, modifier = Modifier.size(18.dp))
    }
}
