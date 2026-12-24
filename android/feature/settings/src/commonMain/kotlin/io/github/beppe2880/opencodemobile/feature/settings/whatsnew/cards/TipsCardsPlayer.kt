package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayCircle
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_player_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_player_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_player_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The feature card of the video and audio player; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsPlayer: List<FeatureCard> = listOf(
    FeatureCard(
        id = "media-player",
        version = "0.28.0",
        icon = Icons.Outlined.PlayCircle,
        title = Res.string.tips_player_title,
        body = Res.string.tips_player_body,
        demoDescription = Res.string.tips_player_demo,
        author = "beppe2880",
        pullRequest = 530,
        demo = { MediaPlayerDemo(it) },
    ),
)
