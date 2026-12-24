package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.UnfoldLess
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_message_box_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_message_box_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_message_box_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The card of the message box; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsMessageBox: List<FeatureCard> = listOf(
    FeatureCard(
        id = "message-box",
        version = "0.28.0",
        icon = Icons.Outlined.UnfoldLess,
        title = Res.string.tips_message_box_title,
        body = Res.string.tips_message_box_body,
        demoDescription = Res.string.tips_message_box_demo,
        author = "beppe2880",
        pullRequest = 548,
        demo = { MessageBoxDemo(it) },
    ),
)
