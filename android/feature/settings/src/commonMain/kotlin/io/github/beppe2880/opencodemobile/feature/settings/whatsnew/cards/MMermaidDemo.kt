package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.core.ui.markdown.rememberMarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoAssistantText
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import kotlinx.coroutines.delay

private const val MERMAID_REPLY = "Here is the flow:\n\n" +
    "```mermaid\n" +
    "flowchart LR\n" +
    "    A[Prompt] --> B[Reply] --> C[Diagram]\n" +
    "```"

/** A reply streams in: its Mermaid block is code until the fence closes, then the diagram. */
@Composable
internal fun MermaidDemo(active: Boolean) {
    val cache = rememberMarkdownCache()
    var shown by remember { mutableIntStateOf(MERMAID_REPLY.length) }
    DemoLoop(active, finalFrame = { shown = MERMAID_REPLY.length }) {
        shown = 0
        delay(500)
        while (shown < MERMAID_REPLY.length) {
            shown = minOf(MERMAID_REPLY.length, shown + 3)
            delay(40)
        }
        delay(4000)
    }
    Column(
        Modifier.fillMaxSize().background(OcTheme.colors.bgDeep).padding(OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm, Alignment.Bottom),
    ) {
        DemoAssistantText("demo-mermaid", MERMAID_REPLY.take(shown), cache)
    }
}
