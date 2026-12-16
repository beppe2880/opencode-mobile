package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_mentions_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group O; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsO: List<FeatureCard> = listOf(
    FeatureCard(
        id = "mentions",
        version = "0.26.0",
        icon = Icons.Outlined.AlternateEmail,
        title = Res.string.tips_o_mentions_title,
        body = Res.string.tips_o_mentions_body,
        demoDescription = Res.string.tips_o_mentions_demo,
        author = "beppe2880",
        // Set when the pull request is opened.
        pullRequest = null,
        demo = { MentionsDemo(it) },
    ),
)
