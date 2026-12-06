package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schema
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group M; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsM: List<FeatureCard> = listOf(
    FeatureCard(
        id = "mermaid-diagrams",
        version = "0.23.0",
        icon = Icons.Outlined.Schema,
        title = Res.string.tips_m_mermaid_title,
        body = Res.string.tips_m_mermaid_body,
        demoDescription = Res.string.tips_m_mermaid_demo,
        author = "beppe2880",
        pullRequest = 336,
        demo = { MermaidDemo(it) },
    ),
)
