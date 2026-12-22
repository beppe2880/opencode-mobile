package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_full_commands
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_mode
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_mode_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_cost
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_reasoning
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_mode_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_mode_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_nerd_mode_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The card of Nerd mode in Settings; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsNerdMode: List<FeatureCard> = listOf(
    FeatureCard(
        id = "settings-nerd-mode",
        version = "0.27.0",
        icon = Icons.Outlined.Tune,
        title = Res.string.tips_nerd_mode_title,
        body = Res.string.tips_nerd_mode_body,
        demoDescription = Res.string.tips_nerd_mode_demo,
        author = "beppe2880",
        pullRequest = 507,
        demo = { NerdModeDemo(it) },
    ),
)

/** The finger turns Nerd mode on and the advanced options appear above it. */
@Composable
private fun NerdModeDemo(active: Boolean) {
    var nerd by remember { mutableStateOf(true) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = { nerd = true; finger.hide() }) {
        nerd = false
        delay(1200)
        val switch = targets.center("nerd")
        finger.show(switch + Offset(0f, 80f))
        finger.moveTo(switch)
        finger.tap()
        nerd = true
        finger.hide()
        delay(2600)
    }
    Box(targets.root().fillMaxSize().background(OcTheme.colors.bgDeep)) {
        Column {
            DemoTopBar(stringResource(Res.string.settings_title))
            Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
                OcCard {
                    OcSwitchRow(title = stringResource(Res.string.settings_show_reasoning), checked = true, onCheckedChange = {})
                    AnimatedVisibility(nerd) {
                        Column {
                            OcDivider()
                            OcSwitchRow(title = stringResource(Res.string.settings_full_commands), checked = false, onCheckedChange = {})
                            OcDivider()
                            OcSwitchRow(title = stringResource(Res.string.settings_show_cost), checked = true, onCheckedChange = {})
                        }
                    }
                }
                OcCard(targets.target("nerd")) {
                    OcSwitchRow(
                        title = stringResource(Res.string.settings_nerd_mode),
                        subtitle = stringResource(Res.string.settings_nerd_mode_sub),
                        checked = nerd,
                        onCheckedChange = {},
                    )
                }
            }
        }
        finger.Draw()
    }
}
