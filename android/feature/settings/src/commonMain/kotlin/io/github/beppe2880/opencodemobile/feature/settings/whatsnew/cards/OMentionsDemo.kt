package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_agents
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_kind_session
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_preview
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_prompt
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_session
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_session_other
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_sessions
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoComposer
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private enum class MentionsStep { Typing, Menu, Sessions, Picked }

/**
 * `@` opens one menu of agents and sessions; the Sessions filter narrows it, and the picked
 * session becomes a reference chip above the message box with "What is sent" next to it.
 */
@Composable
internal fun MentionsDemo(active: Boolean) {
    val c = OcTheme.colors
    var step by remember { mutableStateOf(MentionsStep.Picked) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        step = MentionsStep.Picked
        finger.hide()
    }) {
        step = MentionsStep.Typing
        finger.hide()
        delay(900)
        step = MentionsStep.Menu
        delay(1100)
        finger.show(targets.center("filter") + Offset(0f, 120f))
        finger.moveTo(targets.center("filter"))
        finger.tap()
        step = MentionsStep.Sessions
        delay(700)
        finger.moveTo(targets.center("session"))
        finger.tap()
        step = MentionsStep.Picked
        finger.hide()
        delay(2400)
    }
    val prompt = stringResource(Res.string.tips_o_mentions_prompt)
    val session = stringResource(Res.string.tips_o_mentions_session)
    Box(
        Modifier
            .fillMaxSize()
            .then(targets.root())
            .background(c.layer02)
            .padding(OcSpacing.sm),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            if (step == MentionsStep.Menu || step == MentionsStep.Sessions) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(OcRadius.lg))
                        .background(c.bgBase)
                        .padding(OcSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                        FilterChip(stringResource(Res.string.tips_o_mentions_all), selected = step == MentionsStep.Menu)
                        FilterChip(stringResource(Res.string.tips_o_mentions_agents), selected = false)
                        FilterChip(
                            stringResource(Res.string.tips_o_mentions_sessions),
                            selected = step == MentionsStep.Sessions,
                            modifier = targets.target("filter"),
                        )
                    }
                    if (step == MentionsStep.Menu) {
                        GroupTitle(stringResource(Res.string.tips_o_mentions_agents))
                        MenuRow(Icons.Outlined.SmartToy, "@explore")
                    }
                    GroupTitle(stringResource(Res.string.tips_o_mentions_sessions))
                    MenuRow(Icons.Outlined.ChatBubbleOutline, session, Modifier.then(targets.target("session")))
                    if (step == MentionsStep.Sessions) MenuRow(Icons.Outlined.ChatBubbleOutline, stringResource(Res.string.tips_o_mentions_session_other))
                }
            }
            if (step == MentionsStep.Picked) {
                Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    ReferenceChip("@$session", stringResource(Res.string.tips_o_mentions_kind_session))
                    FilterChip(stringResource(Res.string.tips_o_mentions_preview), selected = false, icon = Icons.Outlined.Info)
                }
            }
            DemoComposer(text = if (step == MentionsStep.Picked) "$prompt @$session" else "$prompt @")
        }
        finger.Draw()
    }
}

@Composable
private fun FilterChip(text: String, selected: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = OcTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(OcRadius.md))
            .background(if (selected) c.bgAccent else c.layer02)
            .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(14.dp)) }
        Text(text, style = MaterialTheme.typography.labelSmall, color = if (selected) c.onAccent else c.textBase)
    }
}

@Composable
private fun GroupTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = OcTheme.colors.textMuted)
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier.fillMaxWidth().padding(vertical = OcSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(icon, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ReferenceChip(text: String, kind: String) {
    val c = OcTheme.colors
    Row(
        Modifier
            .clip(RoundedCornerShape(OcRadius.md))
            .background(c.bgBase)
            .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(kind, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(14.dp))
    }
}
