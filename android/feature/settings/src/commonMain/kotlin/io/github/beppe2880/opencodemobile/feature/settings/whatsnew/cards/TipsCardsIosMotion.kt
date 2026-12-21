package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Speed
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_ios_motion_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_ios_motion_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_ios_motion_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of the animations on iPhone; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsIosMotion: List<FeatureCard> = listOf(
    FeatureCard(
        id = "ios-motion",
        version = "0.27.0",
        icon = Icons.Outlined.Speed,
        title = Res.string.tips_ios_motion_title,
        body = Res.string.tips_ios_motion_body,
        demoDescription = Res.string.tips_ios_motion_demo,
        author = "beppe2880",
        // Set when the pull request is opened.
        pullRequest = null,
        demo = { IosMotionDemo(it) },
    ),
)
