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
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.text.label
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.customize.DeveloperModeStrip
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_full_commands
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_cost
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_show_reasoning
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_developer_mode_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_developer_mode_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_developer_mode_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The card of Developer mode in Settings; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsDeveloperMode: List<FeatureCard> = listOf(
    FeatureCard(
        id = "settings-developer-mode",
        version = "0.27.0",
        icon = Icons.Outlined.Tune,
        title = Res.string.tips_developer_mode_title,
        body = Res.string.tips_developer_mode_body,
        demoDescription = Res.string.tips_developer_mode_demo,
        author = "beppe2880",
        pullRequest = 511,
        demo = { DeveloperModeDemo(it) },
    ),
)

/** The finger turns Developer mode on and the advanced options appear under it. */
@Composable
private fun DeveloperModeDemo(active: Boolean) {
    var developer by remember { mutableStateOf(true) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = { developer = true; finger.hide() }) {
        developer = false
        delay(1200)
        val switch = targets.center("developer")
        finger.show(switch + Offset(0f, 80f))
        finger.moveTo(switch)
        finger.tap()
        developer = true
        finger.hide()
        delay(2600)
    }
    Box(targets.root().fillMaxSize().background(OcTheme.colors.bgDeep)) {
        Column {
            DemoTopBar(SettingsArea.Chat.label())
            Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
                DeveloperModeStrip(
                    on = developer,
                    options = listOf(SettingOption.FullCommands, SettingOption.ShowCost),
                    onChange = {},
                    modifier = targets.target("developer"),
                )
                OcCard {
                    OcSwitchRow(title = stringResource(Res.string.settings_show_reasoning), checked = true, onCheckedChange = {})
                    AnimatedVisibility(developer) {
                        Column {
                            OcDivider()
                            OcSwitchRow(title = stringResource(Res.string.settings_full_commands), checked = false, onCheckedChange = {})
                            OcDivider()
                            OcSwitchRow(title = stringResource(Res.string.settings_show_cost), checked = true, onCheckedChange = {})
                        }
                    }
                }
            }
        }
        finger.Draw()
    }
}
