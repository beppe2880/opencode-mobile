package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_debian
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_engine
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_native
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_preparing
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_runtime_engines_usage
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_this_device_running
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** The engine choice in OpenCode Runtime: native Bun or Debian; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsRuntimeEngines: List<FeatureCard> = listOf(
    FeatureCard(
        id = "runtime-engines",
        version = "0.27.0",
        icon = Icons.Outlined.Memory,
        title = Res.string.tips_runtime_engines_title,
        body = Res.string.tips_runtime_engines_body,
        demoDescription = Res.string.tips_runtime_engines_demo,
        author = "beppe2880",
        pullRequest = 470,
        demo = { RuntimeEnginesDemo(it) },
        needsThisDevice = true,
    ),
)

private enum class DemoEngine { Native, Debian }

private enum class DemoEngineState { Running, Preparing }

private const val DEMO_PORT = 41_873
private const val DEMO_DEBIAN_SIZE = "1.2 GB"

/** The companion runs on the native engine; tapping Debian prepares its files and restarts the service. */
@Composable
private fun RuntimeEnginesDemo(active: Boolean) {
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    var engine by remember { mutableStateOf(DemoEngine.Debian) }
    var state by remember { mutableStateOf(DemoEngineState.Running) }
    DemoLoop(active, finalFrame = {
        finger.hide()
        engine = DemoEngine.Debian
        state = DemoEngineState.Running
    }) {
        engine = DemoEngine.Native
        state = DemoEngineState.Running
        delay(1200)
        finger.show(targets.center("debian") + Offset(80f, 120f))
        finger.moveTo(targets.center("debian"))
        finger.tap()
        engine = DemoEngine.Debian
        state = DemoEngineState.Preparing
        finger.hide()
        delay(2000)
        state = DemoEngineState.Running
        delay(2200)
    }
    Box(Modifier.fillMaxSize().background(OcTheme.colors.bgDeep).then(targets.root())) {
        EnginePanel(engine, state, Modifier.padding(OcSpacing.lg), targets.target("debian"))
        finger.Draw()
    }
}

@Composable
private fun EnginePanel(engine: DemoEngine, state: DemoEngineState, modifier: Modifier, debianModifier: Modifier) {
    val c = OcTheme.colors
    OcCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            Text(stringResource(Res.string.tips_runtime_engines_engine), style = MaterialTheme.typography.titleSmall, color = c.textBase)
            EngineOption(stringResource(Res.string.tips_runtime_engines_native), engine == DemoEngine.Native, Modifier)
            EngineOption(stringResource(Res.string.tips_runtime_engines_debian), engine == DemoEngine.Debian, debianModifier)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                if (state == DemoEngineState.Preparing) OcSpinner()
                Text(
                    when (state) {
                        DemoEngineState.Preparing -> stringResource(Res.string.tips_runtime_engines_preparing)
                        DemoEngineState.Running -> stringResource(Res.string.tips_this_device_running, DEMO_PORT)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state == DemoEngineState.Running) c.success.fg else c.textMuted,
                )
            }
            if (engine == DemoEngine.Debian && state == DemoEngineState.Running) {
                Text(
                    stringResource(Res.string.tips_runtime_engines_usage, DEMO_DEBIAN_SIZE),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
        }
    }
}

@Composable
private fun EngineOption(label: String, selected: Boolean, modifier: Modifier) {
    val c = OcTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = c.bgAccent, unselectedColor = c.iconMuted),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = c.textBase, modifier = Modifier.padding(start = OcSpacing.sm))
    }
}
