package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay

/**
 * Long-press a prompt's image to select it in the chat, tap an image a tool read in another
 * message, then share both from the selection bar that replaces the chat's top bar.
 */
@Composable
internal fun ImageActionsDemo(active: Boolean) {
    val c = OcTheme.colors
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var selected by remember { mutableStateOf<Set<String>?>(null) }
    DemoLoop(active, finalFrame = { selected = setOf("prompt-0", "tool"); finger.hide() }) {
        selected = null
        finger.hide()
        delay(700)
        val first = targets.center("prompt-0")
        finger.show(first + Offset(0f, 100f))
        finger.moveTo(first)
        finger.longPress(550)
        selected = setOf("prompt-0")
        delay(600)
        finger.moveTo(targets.center("tool"))
        finger.tap()
        selected = setOf("prompt-0", "tool")
        delay(700)
        finger.moveTo(targets.center("share"))
        finger.tap()
        delay(500)
        selected = null
        finger.hide()
        delay(1400)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgDeep)) {
        Column(Modifier.fillMaxSize().padding(OcSpacing.sm), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            val selection = selected
            if (selection == null) {
                DemoTopBar("Pick a header photo", subtitle = "site")
            } else {
                Row(
                    Modifier.fillMaxWidth().background(c.bgBase).padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
                    Text(
                        "${selection.size} selected",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textBase,
                        modifier = Modifier.weight(1f).padding(start = OcSpacing.md),
                    )
                    BarAction(Icons.Outlined.OpenInFull, "Full screen")
                    if (selection.size == 1) BarAction(Icons.Outlined.ContentCopy, "Copy")
                    BarAction(Icons.Outlined.Share, "Share", Modifier.then(targets.target("share")))
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selection != null) DemoImageSelectionIndicator("prompt-0" in selection && "prompt-1" in selection)
                repeat(2) { index ->
                    DemoImage(index, "prompt-$index" in selection.orEmpty(), selection != null, Modifier.then(targets.target("prompt-$index")))
                }
            }
            Text("Read 1 image", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            DemoImage(2, "tool" in selection.orEmpty(), selection != null, Modifier.then(targets.target("tool")))
        }
        finger.Draw()
    }
}

@Composable
private fun BarAction(icon: ImageVector, label: String, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Column(modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1)
    }
}

@Composable
private fun DemoImage(index: Int, checked: Boolean, selecting: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    Box(modifier.size(88.dp, 64.dp).clip(shape)) {
        APicture(index, Modifier.fillMaxSize())
        if (checked) Box(Modifier.matchParentSize().background(c.textAccent.copy(alpha = 0.18f)).border(3.dp, c.textAccent, shape))
        if (selecting) {
            DemoImageSelectionIndicator(checked, Modifier.align(Alignment.TopEnd).padding(OcSpacing.xs))
        }
    }
}

@Composable
private fun DemoImageSelectionIndicator(checked: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Icon(
        if (checked) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
        contentDescription = null,
        tint = if (checked) c.textAccent else c.textBase,
        modifier = modifier.size(20.dp).background(c.bgBase.copy(alpha = 0.85f), CircleShape),
    )
}
