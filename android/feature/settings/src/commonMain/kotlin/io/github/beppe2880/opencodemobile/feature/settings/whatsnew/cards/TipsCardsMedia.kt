package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_media_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The feature card of the session media gallery; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsMedia: List<FeatureCard> = listOf(
    FeatureCard(
        id = "session-media",
        version = "0.26.0",
        icon = Icons.Outlined.PhotoLibrary,
        title = Res.string.tips_media_title,
        body = Res.string.tips_media_body,
        demoDescription = Res.string.tips_media_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { SessionMediaDemo(it) },
    ),
)
