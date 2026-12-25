package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcSiteIcon
import io.github.beppe2880.opencodemobile.core.ui.markdown.MarkdownCache
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_reply_sources_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_reply_sources_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_reply_sources_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoAssistantText
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import kotlinx.coroutines.delay

/** The card of the sources of a reply; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsReplySources: List<FeatureCard> = listOf(
    FeatureCard(
        id = "reply-sources",
        version = "0.28.0",
        icon = Icons.Outlined.TravelExplore,
        title = Res.string.tips_reply_sources_title,
        body = Res.string.tips_reply_sources_body,
        demoDescription = Res.string.tips_reply_sources_demo,
        author = "beppe2880",
        pullRequest = 555,
        demo = { ReplySourcesDemo(it) },
    ),
)

@Composable
private fun ReplySourcesDemo(active: Boolean) {
    val cache = remember { MarkdownCache() }
    val scroll = remember { ScrollState(0) }
    var shown by remember { mutableStateOf(true) }
    DemoLoop(active, finalFrame = {
        shown = true
        scroll.scrollTo(0)
    }) {
        shown = false
        scroll.scrollTo(0)
        delay(1200)
        shown = true
        delay(1500)
        scroll.animateScrollTo(scroll.maxValue)
        delay(1300)
        scroll.animateScrollTo(0)
        delay(1500)
    }
    Column(Modifier.fillMaxSize().padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        DemoAssistantText("reply-sources", REPLY, cache)
        AnimatedVisibility(shown, enter = OcTheme.motion.fadeIn, exit = OcTheme.motion.fadeOut) {
            Row(Modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                sources.forEach { DemoSource(it) }
            }
        }
    }
}

@Composable
private fun DemoSource(source: DemoLink) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    Column(
        Modifier.width(132.dp).background(c.layer01, shape).border(1.dp, c.borderMuted, shape).padding(OcSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OcSiteIcon("https://${source.site}", 14.dp, Modifier.size(14.dp))
            Text(source.site, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            source.title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = c.textBase,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private class DemoLink(val site: String, val title: String)

private const val REPLY = "Pages stay **fresh** for the time the server sets, then the browser asks again. Next.js adds its own layers on top."

private val sources = listOf(
    DemoLink("developer.mozilla.org", "HTTP caching"),
    DemoLink("nextjs.org", "Caching in Next.js"),
    DemoLink("en.wikipedia.org", "Web cache"),
    DemoLink("stackoverflow.com", "How to disable caching"),
)
