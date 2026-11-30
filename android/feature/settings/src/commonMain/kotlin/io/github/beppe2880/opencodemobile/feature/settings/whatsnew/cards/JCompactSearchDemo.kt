package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_j_compact_search_placeholder
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CompactSearchDemo(active: Boolean) {
    val c = OcTheme.colors
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    DemoLoop(
        active,
        finalFrame = {
            expanded = true
            query = "checkout"
            finger.hide()
        },
    ) {
        expanded = false
        query = ""
        finger.hide()
        delay(800)
        val search = targets.center("search")
        finger.show(search + Offset(0f, 100f))
        finger.moveTo(search)
        finger.tap()
        expanded = true
        finger.hide()
        delay(400)
        for (letter in "checkout") {
            query += letter
            delay(85)
        }
        delay(2200)
    }
    Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgDeep)) {
        Column(Modifier.padding(OcSpacing.sm), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            DemoTopBar("Workstation") {
                Icon(Icons.Outlined.FilterAlt, null, Modifier.size(18.dp), tint = c.iconBase)
                Icon(Icons.Outlined.Search, null, Modifier.size(18.dp).then(targets.target("search")), tint = c.iconBase)
                Icon(Icons.Outlined.Settings, null, Modifier.size(18.dp), tint = c.iconBase)
            }
            if (expanded) {
                OcSearchField(query, {}, stringResource(Res.string.tips_j_compact_search_placeholder))
            }
            if (query.isEmpty()) DemoSessionRow("Fix flaky RSS test", "my-api", "2m")
            DemoSessionRow("Plan the checkout", "shop", "1h")
            if (query.isEmpty()) DemoSessionRow("Tidy shell aliases", "dotfiles", "3h")
        }
        finger.Draw()
    }
}
