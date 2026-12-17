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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_connect
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_experimental
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_name
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_running
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_start
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_starting
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_stopped
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** This device, the server run on the phone by the companion app; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsThisDevice: List<FeatureCard> = listOf(
    FeatureCard(
        id = "this-device",
        version = "0.27.0",
        icon = Icons.Outlined.PhoneAndroid,
        title = Res.string.tips_this_device_title,
        body = Res.string.tips_this_device_body,
        demoDescription = Res.string.tips_this_device_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { ThisDeviceDemo(it) },
        needsThisDevice = true,
    ),
)

private enum class DemoServer { Stopped, Starting, Running, Sessions }

private const val DEMO_PORT = 41_873

/** Start on the This device entry: the server starts, runs on a local port, Connect opens its sessions. */
@Composable
private fun ThisDeviceDemo(active: Boolean) {
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var phase by remember { mutableStateOf(DemoServer.Running) }
    DemoLoop(active, finalFrame = {
        finger.hide()
        phase = DemoServer.Running
    }) {
        phase = DemoServer.Stopped
        delay(900)
        finger.show(targets.center("action") + Offset(80f, 120f))
        finger.moveTo(targets.center("action"))
        finger.tap()
        phase = DemoServer.Starting
        finger.hide()
        delay(1600)
        phase = DemoServer.Running
        delay(900)
        finger.show(targets.center("action") + Offset(80f, 120f))
        finger.moveTo(targets.center("action"))
        finger.tap()
        phase = DemoServer.Sessions
        finger.hide()
        delay(2200)
    }
    val c = OcTheme.colors
    Box(Modifier.fillMaxSize().background(c.bgDeep).then(targets.root())) {
        if (phase == DemoServer.Sessions) {
            Column {
                DemoTopBar(stringResource(Res.string.tips_this_device_name), subtitle = "127.0.0.1:$DEMO_PORT")
                DemoSessionRow("Fix the flaky upload test", "notes-app", "now")
                DemoSessionRow("Write the release checklist", "docs", "1h")
            }
        } else {
            ThisDeviceEntry(phase, Modifier.padding(OcSpacing.lg), targets.target("action"))
        }
        finger.Draw()
    }
}

@Composable
private fun ThisDeviceEntry(phase: DemoServer, modifier: Modifier, actionModifier: Modifier) {
    val c = OcTheme.colors
    OcCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(Res.string.tips_this_device_name),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                OcBadge(stringResource(Res.string.tips_this_device_experimental), c.warning)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                if (phase == DemoServer.Starting) OcSpinner()
                Text(
                    when (phase) {
                        DemoServer.Stopped -> stringResource(Res.string.tips_this_device_stopped)
                        DemoServer.Starting -> stringResource(Res.string.tips_this_device_starting)
                        else -> stringResource(Res.string.tips_this_device_running, DEMO_PORT)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (phase == DemoServer.Running) c.success.fg else c.textMuted,
                )
            }
            when (phase) {
                DemoServer.Stopped -> OcButton(stringResource(Res.string.tips_this_device_start), onClick = {}, compact = true, modifier = actionModifier)
                DemoServer.Running -> OcButton(stringResource(Res.string.tips_this_device_connect), onClick = {}, compact = true, modifier = actionModifier)
                else -> Unit
            }
        }
    }
}
