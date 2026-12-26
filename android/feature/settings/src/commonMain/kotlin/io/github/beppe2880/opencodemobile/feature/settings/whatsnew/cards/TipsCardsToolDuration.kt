package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_tool_duration_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_tool_duration_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_tool_duration_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoUserBubble
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay

/** The card of the time each tool call took; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsToolDuration: List<FeatureCard> = listOf(
    FeatureCard(
        id = "tool-duration",
        version = "0.28.0",
        icon = Icons.Outlined.Timer,
        title = Res.string.tips_tool_duration_title,
        body = Res.string.tips_tool_duration_body,
        demoDescription = Res.string.tips_tool_duration_demo,
        author = "voida6",
        pullRequest = 562,
        demo = { ToolDurationDemo(it) },
    ),
)

private const val TEST_SECONDS = 8

/** A file is read at once, then the seconds of a test run count up and stay when it ends. */
@Composable
private fun ToolDurationDemo(active: Boolean) {
    var seconds by remember { mutableIntStateOf(TEST_SECONDS) }
    var running by remember { mutableStateOf(false) }
    DemoLoop(active, finalFrame = {
        seconds = TEST_SECONDS
        running = false
    }) {
        seconds = 0
        running = true
        repeat(TEST_SECONDS) {
            delay(1_000)
            seconds++
        }
        running = false
        delay(2_500)
    }
    Column(Modifier.fillMaxSize().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        DemoUserBubble("Run the cart tests")
        BToolRow(Icons.AutoMirrored.Outlined.Article, "Read", "src/cart/Coupon.kt", Modifier.fillMaxWidth()) { DemoDuration("240ms") }
        BToolRow(Icons.Outlined.Terminal, "Shell", "npm test cart", Modifier.fillMaxWidth(), running = running) { DemoDuration("${seconds}s") }
    }
}

@Composable
private fun DemoDuration(text: String) {
    Text(text, style = OcTheme.mono.codeSmall, color = OcTheme.colors.textMuted, maxLines = 1)
}
