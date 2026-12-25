package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.TextFields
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import io.github.beppe2880.opencodemobile.core.ui.selection.labelRes
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.SelectionMenuPreview
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_selection_menu_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_selection_menu_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_selection_menu_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The card of the text selection menu; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsSelectionMenu: List<FeatureCard> = listOf(
    FeatureCard(
        id = "selection-menu",
        version = "0.28.0",
        icon = Icons.Outlined.TextFields,
        title = Res.string.tips_selection_menu_title,
        body = Res.string.tips_selection_menu_body,
        demoDescription = Res.string.tips_selection_menu_demo,
        author = "beppe2880",
        pullRequest = 557,
        demo = { SelectionMenuDemo(it) },
    ),
)

private val before = listOf(SelectionAction.Copy, SelectionAction.Ask, SelectionAction.Speak)
private val after = listOf(SelectionAction.Speak, SelectionAction.Copy, SelectionAction.Ask)

/** A word is selected and its menu opens; Speak moves up in the list below and first in the menu. */
@Composable
private fun SelectionMenuDemo(active: Boolean) {
    var selected by remember { mutableStateOf(true) }
    var order by remember { mutableStateOf(after) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(
        active,
        finalFrame = {
            selected = true
            order = after
            finger.hide()
        },
    ) {
        selected = false
        order = before
        delay(700)
        finger.show(targets.center("word") + Offset(0f, 100f))
        finger.moveTo(targets.center("word"))
        finger.longPress()
        selected = true
        delay(1200)
        repeat(2) {
            finger.moveTo(targets.center("up"))
            finger.tap()
            val from = order.indexOf(SelectionAction.Speak)
            order = (order - SelectionAction.Speak).toMutableList().apply { add(from - 1, SelectionAction.Speak) }
            delay(600)
        }
        finger.hide()
        delay(2400)
    }
    val c = OcTheme.colors
    Box(Modifier.fillMaxSize().then(targets.root())) {
        Column(Modifier.fillMaxWidth().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            SelectionMenuPreview(order.map { stringResource(it.labelRes) }, more = emptyList(), Modifier.alpha(if (selected) 1f else 0f))
            Row {
                Text("Are there any additional ", style = MaterialTheme.typography.bodyMedium, color = c.textBase)
                Text(
                    "fees",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textBase,
                    modifier = Modifier.then(targets.target("word")).then(if (selected) Modifier.background(c.info.border) else Modifier),
                )
                Text("?", style = MaterialTheme.typography.bodyMedium, color = c.textBase)
            }
            Column(Modifier.padding(top = OcSpacing.sm).fillMaxWidth().background(c.layer01, RoundedCornerShape(OcRadius.md))) {
                order.forEach { action ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(horizontal = OcSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(action.labelRes), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = c.textBase)
                        Icon(
                            Icons.Outlined.ArrowUpward,
                            contentDescription = null,
                            tint = c.iconMuted,
                            modifier = if (action == SelectionAction.Speak) targets.target("up") else Modifier,
                        )
                    }
                }
            }
        }
        finger.Draw()
    }
}
