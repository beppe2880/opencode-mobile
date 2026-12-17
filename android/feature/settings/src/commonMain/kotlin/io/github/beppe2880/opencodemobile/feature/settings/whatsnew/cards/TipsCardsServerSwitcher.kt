package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_manage_servers
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_server_switcher_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_server_switcher_connected
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_server_switcher_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_server_switcher_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** The quick server switcher of Sessions; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsServerSwitcher: List<FeatureCard> = listOf(
    FeatureCard(
        id = "server-switcher",
        version = "0.26.0",
        icon = Icons.Outlined.SwapVert,
        title = Res.string.tips_server_switcher_title,
        body = Res.string.tips_server_switcher_body,
        demoDescription = Res.string.tips_server_switcher_demo,
        author = "Andrease11",
        pullRequest = 376,
        demo = { ServerSwitcherDemo(it) },
    ),
)

private val SWITCHER_SERVERS = listOf("Desktop", "Laptop", "Studio", "Homelab")

private val SWITCHER_SESSIONS = mapOf(
    "Desktop" to listOf(Triple("Review settings layout", "mobile", "2m"), Triple("Tidy shell aliases", "dotfiles", "1h")),
    "Laptop" to listOf(Triple("Review field notes", "notes", "3m"), Triple("Sketch the dashboard", "design", "2h")),
)

private val SWITCHER_ROW_HEIGHT = 36.dp

/** Tap the server name, the menu opens below it, pick the other server: the list switches. */
@Composable
private fun ServerSwitcherDemo(active: Boolean) {
    val c = OcTheme.colors
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var server by remember { mutableStateOf("Desktop") }
    var open by remember { mutableStateOf(true) }
    DemoLoop(active, finalFrame = {
        finger.hide()
        server = "Desktop"
        open = true
    }) {
        open = false
        delay(900)
        val title = targets.center("title")
        finger.show(title + Offset(0f, 90f))
        finger.moveTo(title)
        finger.tap()
        open = true
        delay(1100)
        val next = if (server == "Desktop") "Laptop" else "Desktop"
        finger.moveTo(targets.center("server-$next"))
        finger.tap()
        server = next
        open = false
        delay(250)
        finger.hide()
        delay(1600)
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(c.bgDeep).then(targets.root())) {
        // On a compact tile the list shows a row and a half less, so its scrollbar shows there are more.
        val listMax = (maxHeight - 56.dp - SWITCHER_ROW_HEIGHT - 24.dp).coerceIn(SWITCHER_ROW_HEIGHT * 2, SWITCHER_ROW_HEIGHT * 4 + 8.dp)
        Column {
            OcTopBar(
                title = server,
                subtitleContent = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                        OcStatusDot(c.success.fg)
                        Text(
                            stringResource(Res.string.tips_server_switcher_connected),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                titleAccessory = {
                    Icon(
                        if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        null,
                        Modifier.size(18.dp),
                        tint = if (open) c.textAccent else c.iconBase,
                    )
                },
                titleModifier = targets.target("title"),
                applyStatusBarInset = false,
            )
            SWITCHER_SESSIONS.getValue(server).forEach { (title, project, time) -> DemoSessionRow(title, project, time) }
        }
        AnimatedVisibility(
            open,
            modifier = Modifier.padding(start = OcSpacing.sm, end = OcSpacing.sm, top = 52.dp),
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth(),
                shape = RoundedCornerShape(OcRadius.xl),
                color = c.bgBase,
                border = BorderStroke(1.dp, c.borderBase),
                shadowElevation = 3.dp,
            ) {
                Column(Modifier.padding(vertical = OcSpacing.xs)) {
                    val scroll = rememberScrollState()
                    val thumb = c.iconMuted
                    Column(
                        Modifier
                            .heightIn(max = listMax)
                            .drawWithContent {
                                drawContent()
                                val range = scroll.maxValue
                                if (range == 0 || range == Int.MAX_VALUE) return@drawWithContent
                                val inset = 4.dp.toPx()
                                val track = size.height - 2 * inset
                                val length = track * size.height / (size.height + range)
                                val top = inset + (track - length) * scroll.value / range
                                val x = if (layoutDirection == LayoutDirection.Ltr) size.width - inset else inset
                                drawLine(thumb, Offset(x, top), Offset(x, top + length), 2.dp.toPx(), StrokeCap.Round)
                            }
                            .verticalScroll(scroll, enabled = false)
                            .padding(horizontal = OcSpacing.xs),
                    ) {
                        SWITCHER_SERVERS.forEach { name ->
                            SwitcherRow(name, selected = name == server, modifier = targets.target("server-$name"))
                        }
                    }
                    OcDivider(Modifier.padding(vertical = OcSpacing.xs))
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = SWITCHER_ROW_HEIGHT).padding(horizontal = OcSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                    ) {
                        Icon(Icons.Outlined.Settings, null, Modifier.size(18.dp), tint = c.iconBase)
                        Text(
                            stringResource(UiRes.string.oc_manage_servers),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textBase,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(18.dp), tint = c.iconMuted)
                    }
                }
            }
        }
        finger.Draw()
    }
}

/** A saved server in the menu: the active one is marked and shows its connection status. */
@Composable
private fun SwitcherRow(name: String, selected: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = SWITCHER_ROW_HEIGHT)
            .clip(RoundedCornerShape(OcRadius.md))
            .background(if (selected) c.layer02 else c.bgBase)
            .padding(horizontal = OcSpacing.sm, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        OcProjectAvatar(name, size = 22.dp)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (selected) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OcStatusDot(c.success.fg)
                    Text(
                        stringResource(Res.string.tips_server_switcher_connected),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            if (selected) Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = c.textAccent)
        }
    }
}
