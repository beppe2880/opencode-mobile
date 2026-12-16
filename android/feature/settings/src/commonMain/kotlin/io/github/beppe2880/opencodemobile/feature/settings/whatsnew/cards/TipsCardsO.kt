package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewCarousel
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_review_queue_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group O; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsO: List<FeatureCard> = listOf(
    FeatureCard(
        id = "review-queue",
        version = "0.26.0",
        icon = Icons.Outlined.ViewCarousel,
        title = Res.string.tips_o_review_queue_title,
        body = Res.string.tips_o_review_queue_body,
        demoDescription = Res.string.tips_o_review_queue_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { ReviewQueueDemo(it) },
    ),
)
