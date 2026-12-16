package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewCarousel
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_review_queue_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_review_queue_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_review_queue_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of the review queue; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsReviewQueue: List<FeatureCard> = listOf(
    FeatureCard(
        id = "review-queue",
        version = "0.26.0",
        icon = Icons.Outlined.ViewCarousel,
        title = Res.string.tips_review_queue_title,
        body = Res.string.tips_review_queue_body,
        demoDescription = Res.string.tips_review_queue_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { ReviewQueueDemo(it) },
    ),
)
