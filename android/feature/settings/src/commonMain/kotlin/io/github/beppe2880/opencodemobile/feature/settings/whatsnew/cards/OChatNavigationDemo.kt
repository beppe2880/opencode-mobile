package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_list
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_prompt_1
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_prompt_2
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_prompt_3
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_reply
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoUserBubble
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * Moving between prompts: the up arrow above the message box brings the previous prompt to the
 * top, the prompt reached is named for a moment, then the list of every prompt opens and the first
 * one is picked.
 */
@Composable
internal fun ChatNavigationDemo(active: Boolean) {
    val prompts = listOf(
        stringResource(Res.string.tips_o_chat_navigation_prompt_1),
        stringResource(Res.string.tips_o_chat_navigation_prompt_2),
        stringResource(Res.string.tips_o_chat_navigation_prompt_3),
    )
    val reply = stringResource(Res.string.tips_o_chat_navigation_reply)
    val targets = remember { DemoTargets() }
    val finger = remember { DemoFinger() }
    // The prompt at the top of the chat, and the one just reached (named above the arrows).
    var top by remember { mutableIntStateOf(2) }
    var reached by remember { mutableStateOf<Int?>(null) }
    var listOpen by remember { mutableStateOf(false) }
    DemoLoop(active, finalFrame = {
        top = 1
        reached = 1
        listOpen = false
        finger.hide()
    }) {
        top = 2
        reached = null
        listOpen = false
        delay(600)
        finger.show(targets.center("previous"))
        delay(300)
        finger.tap()
        top = 1
        reached = 1
        delay(1600)
        reached = null
        finger.moveTo(targets.center("list"))
        finger.tap()
        listOpen = true
        delay(900)
        finger.moveTo(targets.center("row0"))
        finger.tap()
        listOpen = false
        top = 0
        reached = 0
        delay(1200)
        finger.hide()
        delay(1400)
    }
    val c = OcTheme.colors
    Box(targets.root().fillMaxSize().background(c.bgBase)) {
        Crossfade(top, label = "chatNavigationTop") { first ->
            Column(
                Modifier.fillMaxSize().padding(OcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                for (i in first until prompts.size) {
                    DemoUserBubble(prompts[i])
                    Text(reply, style = MaterialTheme.typography.bodySmall, color = c.textBase)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) { line ->
                            Box(Modifier.fillMaxWidth(if (line == 2) 0.6f else 1f).height(6.dp).background(c.layer02, RoundedCornerShape(3.dp)))
                        }
                    }
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = OcSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            AnimatedVisibility(reached != null && !listOpen, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    prompts[reached ?: 0],
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textBase,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .shadow(2.dp, RoundedCornerShape(OcRadius.md))
                        .background(c.bgBase, RoundedCornerShape(OcRadius.md))
                        .border(1.dp, c.borderMuted, RoundedCornerShape(OcRadius.md))
                        .padding(horizontal = OcSpacing.sm, vertical = 2.dp),
                )
            }
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                DemoRound(Icons.AutoMirrored.Outlined.List, targets.target("list"))
                Column(
                    Modifier
                        .shadow(2.dp, RoundedCornerShape(50))
                        .background(c.bgBase, RoundedCornerShape(50))
                        .border(1.dp, c.borderMuted, RoundedCornerShape(50)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    DemoIcon(Icons.Outlined.KeyboardArrowUp, targets.target("previous"), enabled = top > 0)
                    Box(Modifier.width(14.dp).height(1.dp).background(c.borderMuted))
                    DemoIcon(if (top < prompts.lastIndex) Icons.Outlined.KeyboardArrowDown else Icons.Outlined.ArrowDownward, Modifier)
                }
                Spacer(Modifier.size(DEMO_BUTTON))
            }
        }
        AnimatedVisibility(
            listOpen,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = OcRadius.sheet, topEnd = OcRadius.sheet))
                    .background(c.layer01)
                    .padding(OcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                Text(stringResource(Res.string.tips_o_chat_navigation_list), style = MaterialTheme.typography.labelLarge, color = c.textBase)
                prompts.forEachIndexed { index, prompt ->
                    val current = index == top
                    Row(
                        targets.target("row$index")
                            .fillMaxWidth()
                            .background(if (current) c.layer02 else Color.Transparent, RoundedCornerShape(OcRadius.sm))
                            .padding(OcSpacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .background(if (current) c.bgAccent else c.layer03, RoundedCornerShape(50))
                                .sizeIn(minWidth = 18.dp, minHeight = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelSmall, color = if (current) c.onAccent else c.textMuted)
                        }
                        Text(prompt, style = MaterialTheme.typography.bodySmall, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        finger.Draw()
    }
}

@Composable
private fun DemoRound(icon: ImageVector, modifier: Modifier) {
    val c = OcTheme.colors
    Box(
        modifier
            .size(DEMO_BUTTON)
            .shadow(2.dp, CircleShape)
            .background(c.bgBase, CircleShape)
            .border(1.dp, c.borderMuted, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun DemoIcon(icon: ImageVector, modifier: Modifier, enabled: Boolean = true) {
    val c = OcTheme.colors
    Box(modifier.size(DEMO_BUTTON), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = if (enabled) c.iconBase else c.textFaint, modifier = Modifier.size(16.dp))
    }
}

private val DEMO_BUTTON = 30.dp
