package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_worktrees_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoSessionRow
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ChatWorktreesDemo(active: Boolean) {
    val c = OcTheme.colors
    var step by remember { mutableIntStateOf(1) }
    DemoLoop(active, finalFrame = { step = 1 }) {
        step = 0
        delay(1500)
        step = 1
        delay(2100)
        step = 2
        delay(1900)
    }
    Column(Modifier.fillMaxSize().background(c.bgDeep)) {
        DemoTopBar("Atlas", subtitle = if (step == 2) "feature-ui ⌄" else "main ⌄") {
            Icon(Icons.Outlined.Difference, null, Modifier.padding(horizontal = OcSpacing.md), tint = c.iconMuted)
        }
        if (step == 1) {
            OcSectionHeader(stringResource(Res.string.tips_l_worktrees_title), Modifier.padding(horizontal = OcSpacing.md))
            DemoSessionRow("Atlas", "main", "")
            DemoSessionRow("feature-ui", "Atlas", "")
        }
    }
}
