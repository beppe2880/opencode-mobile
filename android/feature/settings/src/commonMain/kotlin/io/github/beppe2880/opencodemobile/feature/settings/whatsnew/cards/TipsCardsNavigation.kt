package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_chat_navigation_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group O; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsNavigation: List<FeatureCard> = listOf(
    FeatureCard(
        id = "chat-navigation",
        version = "0.26.0",
        icon = Icons.AutoMirrored.Outlined.List,
        title = Res.string.tips_o_chat_navigation_title,
        body = Res.string.tips_o_chat_navigation_body,
        demoDescription = Res.string.tips_o_chat_navigation_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { ChatNavigationDemo(it) },
    ),
)
