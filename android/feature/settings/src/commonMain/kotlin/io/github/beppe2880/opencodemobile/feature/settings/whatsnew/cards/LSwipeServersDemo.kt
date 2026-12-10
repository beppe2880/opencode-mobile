package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay

@Composable
internal fun SwipeServersDemo(active: Boolean) {
    val c = OcTheme.colors
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var laptop by remember { mutableStateOf(false) }
    DemoLoop(active, finalFrame = {
        finger.hide()
        laptop = false
    }) {
        delay(1000)
        val header = targets.bounds("server") ?: return@DemoLoop
        val left = Offset(header.left + header.width * 0.2f, header.center.y)
        val right = Offset(header.right - header.width * 0.2f, header.center.y)
        finger.show(if (laptop) left else right)
        finger.drag(if (laptop) right else left)
        laptop = !laptop
        finger.hide()
        delay(700)
    }
    Box(Modifier.fillMaxSize().background(c.bgDeep).then(targets.root())) {
        Column {
            OcTopBar(
                title = if (laptop) "Laptop" else "Desktop",
                titleAccessory = {
                    OcStatusDot(c.success.fg)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(16.dp), tint = c.iconMuted)
                },
                titleModifier = targets.target("server"),
                applyStatusBarInset = false,
            )
            if (laptop) {
                DemoSessionRow("Review field notes", "notes", "3m")
                DemoSessionRow("Sketch the dashboard", "design", "2h")
            } else {
                DemoSessionRow("Review settings layout", "mobile", "2m")
                DemoSessionRow("Tidy shell aliases", "dotfiles", "1h")
            }
        }
        finger.Draw()
    }
}
