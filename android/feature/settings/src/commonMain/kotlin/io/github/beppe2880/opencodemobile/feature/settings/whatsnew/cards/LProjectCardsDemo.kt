package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay

private data class DemoSession(val title: String, val project: String, val time: String, val running: Boolean = false)

private val demoSessions = listOf(
    DemoSession("Checkout totals", "shop", "now", running = true),
    DemoSession("Review settings layout", "mobile", "5m"),
    DemoSession("Fix cart badge", "shop", "1h"),
    DemoSession("Tidy shell aliases", "dotfiles", "3h"),
    DemoSession("Draft release post", "blog", "1d"),
)

/** A tap on the shop card narrows the list to its sessions; a second tap shows every project again. */
@Composable
internal fun ProjectCardsDemo(active: Boolean) {
    val c = OcTheme.colors
    var selected by remember { mutableStateOf<String?>("shop") }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        selected = "shop"
        finger.hide()
    }) {
        selected = null
        delay(900)
        finger.show(targets.center("shop") + Offset(0f, 140f))
        finger.moveTo(targets.center("shop"))
        finger.tap()
        selected = "shop"
        delay(1800)
        finger.tap()
        selected = null
        delay(900)
        finger.hide()
        delay(900)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgBase)) {
        Column(Modifier.fillMaxSize()) {
            OcTopBar(title = "Desktop", applyStatusBarInset = false)
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState(), enabled = false)
                    .padding(horizontal = OcSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OcChip(
                    text = selected ?: "All projects",
                    onClick = {},
                    selected = selected != null,
                    leadingIcon = Icons.Outlined.Folder,
                    trailingIcon = Icons.Outlined.ExpandMore,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
                listOf("shop", "mobile", "dotfiles", "blog").forEach { project ->
                    OcProjectChip(
                        name = project,
                        selected = selected == project,
                        onClick = {},
                        dotColor = if (project == "shop") c.info.fg else null,
                        modifier = if (project == "shop") Modifier.then(targets.target("shop")) else Modifier,
                    )
                }
            }
            demoSessions.filter { selected == null || it.project == selected }.forEach { session ->
                DemoSessionRow(
                    session.title,
                    session.project,
                    session.time,
                    trailing = { if (session.running) OcPulsingDot(c.info.fg) },
                )
            }
        }
        finger.Draw()
    }
}
