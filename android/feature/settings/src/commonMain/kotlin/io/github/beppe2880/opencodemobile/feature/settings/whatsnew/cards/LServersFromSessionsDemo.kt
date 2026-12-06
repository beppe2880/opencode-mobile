package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_active
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_add_server
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_servers
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ServersFromSessionsDemo(active: Boolean) {
    val c = OcTheme.colors
    var pageOpen by remember { mutableStateOf(false) }
    var server by remember { mutableStateOf("Laptop") }
    DemoLoop(active, finalFrame = {
        pageOpen = false
        server = "Laptop"
    }) {
        server = "Desktop"
        delay(1300)
        pageOpen = true
        delay(1500)
        server = "Laptop"
        delay(1100)
        pageOpen = false
        delay(1700)
    }
    Column(Modifier.fillMaxSize().background(c.bgDeep)) {
        if (pageOpen) {
            OcTopBar(title = stringResource(Res.string.settings_servers), applyStatusBarInset = false)
            OcCard(Modifier.padding(OcSpacing.sm)) {
                listOf("Desktop", "Laptop").forEach { name ->
                    OcListRow(
                        title = name,
                        trailing = { if (name == server) OcBadge(stringResource(Res.string.settings_active), c.success) },
                        modifier = Modifier.height(40.dp),
                    )
                    OcDivider()
                }
                OcListRow(
                    title = stringResource(Res.string.settings_add_server),
                    titleColor = c.textAccent,
                    leading = { Icon(Icons.Outlined.Add, null, Modifier.size(16.dp), tint = c.textAccent) },
                    modifier = Modifier.height(40.dp),
                )
            }
        } else {
            OcTopBar(
                title = server,
                titleAccessory = {
                    OcStatusDot(c.success.fg)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(16.dp), tint = c.iconMuted)
                },
                applyStatusBarInset = false,
            )
            DemoSessionRow("Review settings layout", "mobile", "2m")
            DemoSessionRow("Tidy shell aliases", "dotfiles", "1h")
        }
    }
}
