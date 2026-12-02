package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SignalCellularAlt
import androidx.compose.material.icons.outlined.Wifi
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
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_route_local
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_route_remote
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_connected
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_mobile
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_reconnecting
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_wifi
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private enum class RouteStep { Home, LeavingHome, Away, BackHome }

/** The Sessions top bar while the phone leaves the home Wi-Fi and comes back: Local, then Remote, then Local. */
@Composable
internal fun TunnelRoutesDemo(active: Boolean) {
    val c = OcTheme.colors
    var step by remember { mutableStateOf(RouteStep.Away) }
    DemoLoop(active, finalFrame = { step = RouteStep.Away }) {
        step = RouteStep.Home
        delay(2200)
        step = RouteStep.LeavingHome
        delay(1200)
        step = RouteStep.Away
        delay(2600)
        step = RouteStep.BackHome
        delay(1200)
    }
    val onWifi = step == RouteStep.Home || step == RouteStep.BackHome
    val switching = step == RouteStep.LeavingHome || step == RouteStep.BackHome
    val remote = step == RouteStep.LeavingHome || step == RouteStep.Away
    val status = when {
        switching -> stringResource(Res.string.tips_l_tunnel_routes_reconnecting)
        else -> stringResource(
            Res.string.tips_l_tunnel_routes_connected,
            stringResource(if (remote) Res.string.settings_route_remote else Res.string.settings_route_local),
        )
    }
    Box(Modifier.fillMaxSize().background(c.bgDeep)) {
        Column(Modifier.fillMaxSize()) {
            OcTopBar(
                title = "Desktop",
                subtitle = status,
                titleAccessory = { OcStatusDot(if (switching) c.warning.fg else c.success.fg) },
                applyStatusBarInset = false,
            )
            AnimatedContent(onWifi, label = "network") { wifi ->
                Row(
                    Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    Icon(
                        if (wifi) Icons.Outlined.Wifi else Icons.Outlined.SignalCellularAlt,
                        contentDescription = null,
                        tint = c.iconMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        stringResource(if (wifi) Res.string.tips_l_tunnel_routes_wifi else Res.string.tips_l_tunnel_routes_mobile),
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textMuted,
                    )
                }
            }
            OcSectionHeader("Today", Modifier.padding(horizontal = OcSpacing.md))
            DemoSessionRow("Fix flaky RSS test", "blog", "2m")
            DemoSessionRow("Tidy shell aliases", "dotfiles", "1h")
        }
    }
}
