package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatSize
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_ios_text_size_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_ios_text_size_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_ios_text_size_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The card of the iOS text size; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsIosTextSize: List<FeatureCard> = listOf(
    FeatureCard(
        id = "ios-text-size",
        version = "0.27.0",
        icon = Icons.Outlined.FormatSize,
        title = Res.string.tips_ios_text_size_title,
        body = Res.string.tips_ios_text_size_body,
        demoDescription = Res.string.tips_ios_text_size_demo,
        author = "beppe2880",
        // Set when the pull request is opened.
        pullRequest = null,
        demo = { IosTextSizeDemo(it) },
        needsIos = true,
    ),
)
