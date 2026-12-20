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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_connected_servers_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_connected_servers_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_connected_servers_running
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_connected_servers_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_server_switcher_connected
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Several saved servers connected at once; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsConnectedServers: List<FeatureCard> = listOf(
    FeatureCard(
        id = "connected-servers",
        version = "0.27.0",
        icon = Icons.Outlined.Hub,
        title = Res.string.tips_connected_servers_title,
        body = Res.string.tips_connected_servers_body,
        demoDescription = Res.string.tips_connected_servers_demo,
        author = "beppe2880",
        pullRequest = 482,
        demo = { ConnectedServersDemo(it) },
    ),
)

/** Name, version and whether something runs there, as the server menu shows them. */
private data class ConnectedDemoServer(val name: String, val version: String, val running: Boolean)

private val CONNECTED_SERVERS =
    listOf(ConnectedDemoServer("Desktop", "2.3.0", false), ConnectedDemoServer("Laptop", "1.14.0", true), ConnectedDemoServer("Studio", "2.2.1", false))

private val CONNECTED_SESSIONS = mapOf(
    "Desktop" to listOf(Triple("Review settings layout", "mobile", "2m"), Triple("Tidy shell aliases", "dotfiles", "1h")),
    "Laptop" to listOf(Triple("Port the parser", "compiler", "now"), Triple("Sketch the dashboard", "design", "2h")),
)

/**
 * A dot beside the header says another server is at work; the menu shows each server connected
 * with its version and what runs there, and switching to one is instant: it is already connected.
 */
@Composable
private fun ConnectedServersDemo(active: Boolean) {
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
        server = "Desktop"
        open = false
        delay(1100)
        val title = targets.center("title")
        finger.show(title + Offset(0f, 90f))
        finger.moveTo(title)
        finger.tap()
        open = true
        delay(1300)
        finger.moveTo(targets.center("server-Laptop"))
        finger.tap()
        server = "Laptop"
        open = false
        delay(250)
        finger.hide()
        delay(1800)
    }
    Box(Modifier.fillMaxSize().background(c.bgDeep).then(targets.root())) {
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
                        Text("${CONNECTED_SERVERS.indexOfFirst { it.name == server } + 1}/3", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        // Laptop works while Desktop is shown.
                        if (server == "Desktop") OcStatusDot(c.success.fg)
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
            CONNECTED_SESSIONS.getValue(server).forEach { (title, project, time) -> DemoSessionRow(title, project, time) }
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
                Column(Modifier.padding(OcSpacing.xs)) {
                    CONNECTED_SERVERS.forEach { demo ->
                        ConnectedServerRow(demo, selected = demo.name == server, modifier = targets.target("server-${demo.name}"))
                    }
                }
            }
        }
        finger.Draw()
    }
}

@Composable
private fun ConnectedServerRow(server: ConnectedDemoServer, selected: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val connected = stringResource(Res.string.tips_server_switcher_connected)
    val status =
        listOfNotNull(connected, "v${server.version}", stringResource(Res.string.tips_connected_servers_running).takeIf { server.running && !selected })
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(OcRadius.md))
            .background(if (selected) c.layer02 else c.bgBase)
            .padding(horizontal = OcSpacing.sm, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        OcProjectAvatar(server.name, size = 22.dp)
        Column(Modifier.weight(1f)) {
            Text(server.name, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
            when {
                selected -> Icon(Icons.Outlined.Check, null, Modifier.size(18.dp), tint = c.textAccent)
                server.running -> OcStatusDot(c.success.fg)
            }
        }
    }
}
