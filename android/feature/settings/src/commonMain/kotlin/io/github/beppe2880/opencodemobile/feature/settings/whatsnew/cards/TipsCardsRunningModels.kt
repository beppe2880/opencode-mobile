package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_running_models_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_running_models_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_running_models_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay

/** The card of the model of each running agent; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsRunningModels: List<FeatureCard> = listOf(
    FeatureCard(
        id = "running-models",
        version = "0.29.0",
        icon = Icons.Outlined.SmartToy,
        title = Res.string.tips_running_models_title,
        body = Res.string.tips_running_models_body,
        demoDescription = Res.string.tips_running_models_demo,
        author = "beppe2880",
        pullRequest = 583,
        demo = { RunningModelsDemo(it) },
    ),
)

/** Two agents run on different models; the first is switched and its row follows. */
@Composable
private fun RunningModelsDemo(active: Boolean) {
    var switched by remember { mutableStateOf(true) }
    DemoLoop(active, finalFrame = { switched = true }) {
        switched = false
        delay(2_200)
        switched = true
        delay(2_800)
    }
    Box(Modifier.fillMaxSize().padding(OcSpacing.sm), contentAlignment = Alignment.BottomStart) {
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            PopoverCard {
                PopoverHeading("Agents")
                PopoverRow(
                    "Explore the auth module",
                    "0:42",
                    mono = false,
                    openModifier = Modifier,
                    detail = if (switched) "general · Fable 5.2" else "general · Opus 5.5",
                )
                PopoverRow("Review the API changes", "1:18", mono = false, openModifier = Modifier, detail = "explore · Haiku 5.5")
            }
            BChip("2 agents")
        }
    }
}
