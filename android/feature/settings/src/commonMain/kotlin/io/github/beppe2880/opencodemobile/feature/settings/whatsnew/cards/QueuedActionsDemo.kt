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
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_queued_actions_labels
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_queued_actions_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_queued_actions_working
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoUserBubble
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val QUEUED = 0
private const val SHEET = 1
private const val ASIDE = 2

/**
 * While the agent works, a queued message is tapped in the chat: the sheet of its actions opens,
 * Ask aside is chosen, and the message leaves the chat as a side question answered apart.
 */
@Composable
internal fun QueuedActionsDemo(active: Boolean) {
    val c = OcTheme.colors
    // Queued, Queued message, Steer now, Ask aside (/btw), Edit, Remove, Preparing answer…
    val labels = stringResource(Res.string.tips_queued_actions_labels).split('\n')
    val message = stringResource(Res.string.tips_queued_actions_message)
    var phase by remember { mutableIntStateOf(SHEET) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        phase = SHEET
        finger.hide()
    }) {
        phase = QUEUED
        finger.hide()
        delay(1200)
        finger.show(targets.center("bubble") + Offset(-60f, 120f))
        finger.moveTo(targets.center("bubble"))
        finger.tap()
        phase = SHEET
        delay(1600)
        finger.moveTo(targets.center("aside"))
        finger.tap()
        phase = ASIDE
        finger.hide()
        delay(2600)
    }
    Box(Modifier.fillMaxSize().then(targets.root())) {
        Column(
            Modifier.fillMaxSize().padding(OcSpacing.md),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.Bottom),
        ) {
            DemoUserBubble("Run the tests and fix what fails")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcPulsingDot(color = c.agents.build)
                Text(stringResource(Res.string.tips_queued_actions_working), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
            FVisible(phase != ASIDE) {
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth()) {
                    DemoUserBubble(message, Modifier.alpha(0.75f).then(targets.target("bubble")))
                    Row(
                        Modifier.padding(top = OcSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    ) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = c.textFaint, modifier = Modifier.size(12.dp))
                        Text(labels[0], style = MaterialTheme.typography.labelSmall, color = c.textFaint)
                    }
                }
            }
            FVisible(phase == ASIDE) {
                OcChip("/btw · " + labels[6], onClick = {})
            }
        }
        if (phase == SHEET) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(c.layer02, RoundedCornerShape(topStart = OcRadius.lg, topEnd = OcRadius.lg))
                    .padding(vertical = OcSpacing.sm),
            ) {
                Text(
                    labels[1],
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                )
                SheetRow(Icons.AutoMirrored.Outlined.Send, labels[2], c.textBase)
                SheetRow(Icons.Outlined.QuestionAnswer, labels[3], c.textBase, Modifier.then(targets.target("aside")))
                SheetRow(Icons.Outlined.Edit, labels[4], c.textBase)
                SheetRow(Icons.Outlined.DeleteOutline, labels[5], c.danger.fg)
            }
        }
        finger.Draw()
    }
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(icon, contentDescription = null, tint = if (color == OcTheme.colors.textBase) OcTheme.colors.iconBase else color, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = color)
    }
}
