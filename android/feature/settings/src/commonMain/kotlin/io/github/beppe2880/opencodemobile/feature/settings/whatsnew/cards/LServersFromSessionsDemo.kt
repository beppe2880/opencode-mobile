package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_manage_servers
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
internal fun ServersFromSessionsDemo(active: Boolean) {
    val c = OcTheme.colors
    var pickerOpen by remember { mutableStateOf(true) }
    var server by remember { mutableStateOf("Desktop") }
    DemoLoop(active, finalFrame = {
        pickerOpen = true
        server = "Desktop"
    }) {
        pickerOpen = false
        server = "Desktop"
        delay(1300)
        pickerOpen = true
        delay(1500)
        pickerOpen = false
        server = "Laptop"
        delay(1700)
    }
    Box(Modifier.fillMaxSize().background(c.bgDeep)) {
        Column {
            OcTopBar(
                title = server,
                titleAccessory = {
                    Icon(
                        if (pickerOpen) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        null,
                        Modifier.size(18.dp),
                        tint = if (pickerOpen) c.textAccent else c.iconBase,
                    )
                },
                applyStatusBarInset = false,
            )
            DemoSessionRow("Review settings layout", "mobile", "2m")
            DemoSessionRow("Tidy shell aliases", "dotfiles", "1h")
        }
        if (pickerOpen) {
            OcCard(Modifier.align(Alignment.TopStart).padding(start = OcSpacing.gutter, top = 56.dp).widthIn(max = 240.dp)) {
                Column(Modifier.padding(OcSpacing.xs)) {
                    listOf("Desktop", "Laptop").forEach { name ->
                        val selected = name == server
                        OcListRow(
                            title = name,
                            titleColor = if (selected) c.textAccent else c.textBase,
                            leading = { OcProjectAvatar(name) },
                            trailing = { if (selected) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp), tint = c.textAccent) },
                            modifier = Modifier.heightIn(max = 40.dp)
                                .background(if (selected) c.textAccent.copy(alpha = 0.1f) else Color.Transparent, RoundedCornerShape(OcRadius.md)),
                        )
                    }
                }
                OcDivider()
                OcListRow(
                    title = stringResource(UiRes.string.oc_manage_servers),
                    leading = { Icon(Icons.Outlined.Settings, null, Modifier.size(20.dp), tint = c.iconBase) },
                    modifier = Modifier.padding(horizontal = OcSpacing.xs).heightIn(max = 40.dp),
                )
            }
        }
    }
}
