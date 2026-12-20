package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_queued_actions_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_queued_actions_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_queued_actions_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of the actions of queued messages; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsQueuedActions: List<FeatureCard> = listOf(
    FeatureCard(
        id = "queued-actions",
        version = "0.27.0",
        icon = Icons.Outlined.Schedule,
        title = Res.string.tips_queued_actions_title,
        body = Res.string.tips_queued_actions_body,
        demoDescription = Res.string.tips_queued_actions_demo,
        author = "beppe2880",
        pullRequest = 478,
        demo = { QueuedActionsDemo(it) },
    ),
)
