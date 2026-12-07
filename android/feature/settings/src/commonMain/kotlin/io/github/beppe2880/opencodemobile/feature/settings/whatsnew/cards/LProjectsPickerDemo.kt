package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcProjectAvatar
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcTopBar
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay

private val pickerProjects = listOf("shop" to "~/work/shop", "mobile" to "~/work/mobile", "dotfiles" to "~/dotfiles", "blog" to "~/sites/blog")

/** The filter opens Projects: shop, the selected one, is first; a search finds dotfiles and a tap filters to it. */
@Composable
internal fun ProjectsPickerDemo(active: Boolean) {
    val c = OcTheme.colors
    var selected by remember { mutableStateOf("shop") }
    var open by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        selected = "shop"
        query = ""
        open = true
        finger.hide()
    }) {
        selected = "shop"
        query = ""
        open = false
        delay(800)
        finger.show(targets.center("filter") + Offset(0f, 140f))
        finger.moveTo(targets.center("filter"))
        finger.tap()
        open = true
        finger.hide()
        delay(1400)
        for (letter in "dot") {
            query += letter
            delay(120)
        }
        delay(700)
        finger.show(targets.center("dotfiles") + Offset(0f, 120f))
        finger.moveTo(targets.center("dotfiles"))
        finger.tap()
        selected = "dotfiles"
        open = false
        finger.hide()
        delay(2200)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgBase)) {
        Column(Modifier.fillMaxSize()) {
            OcTopBar(title = "Desktop", applyStatusBarInset = false)
            OcChip(
                text = selected,
                onClick = {},
                selected = true,
                leadingIcon = Icons.Outlined.Folder,
                trailingIcon = Icons.Outlined.ExpandMore,
                modifier = Modifier.padding(horizontal = OcSpacing.md).widthIn(max = 160.dp).then(targets.target("filter")),
            )
            if (selected == "shop") {
                DemoSessionRow("Checkout totals", "shop", "now")
                DemoSessionRow("Fix cart badge", "shop", "1h")
            } else {
                DemoSessionRow("Tidy shell aliases", "dotfiles", "3h")
            }
        }
        Box(Modifier.fillMaxSize().background(c.scrim.copy(alpha = if (open) 0.4f else 0f)))
        AnimatedVisibility(
            open,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.9f)
                    .clip(RoundedCornerShape(topStart = OcRadius.sheet, topEnd = OcRadius.sheet))
                    .background(c.bgBase)
                    .padding(vertical = OcSpacing.md),
            ) {
                Text("Projects", style = MaterialTheme.typography.titleSmall, color = c.textBase, modifier = Modifier.padding(horizontal = OcSpacing.lg))
                OcSearchField(query, {}, "Search projects", Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs))
                // The rest of the list scrolls in the app: here it is cut at the bottom of the scene.
                Column(Modifier.weight(1f).clipToBounds()) {
                    if (query.isEmpty()) {
                        PickerRow(null, "Choose folder", null, selected = false)
                    }
                    val ordered = pickerProjects.sortedByDescending { it.first == selected }
                    ordered.filter { (name, _) -> query.isEmpty() || query in name }.forEach { (name, path) ->
                        key(name) {
                            val target = if (name == "dotfiles") targets.target("dotfiles") else Modifier
                            PickerRow(name, name, path, selected = name == selected, modifier = target)
                        }
                    }
                }
            }
        }
        finger.Draw()
    }
}

@Composable
private fun PickerRow(avatar: String?, title: String, path: String?, selected: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        if (avatar != null) {
            OcProjectAvatar(avatar)
        } else {
            Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (path != null) Text(path, style = OcTheme.mono.codeSmall, color = c.textFaint, maxLines = 1)
        }
        if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(20.dp))
    }
}
