package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.outlined.ContentPaste
import io.github.beppe2880.opencodemobile.core.ui.platform.sessionNotificationsSupported
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_notification_reply_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_paste_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_paste_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_k_paste_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group K; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsK: List<FeatureCard> = listOfNotNull(
    if (sessionNotificationsSupported) FeatureCard(
        id = "notification-reply",
        version = "0.20.0",
        icon = Icons.AutoMirrored.Outlined.Reply,
        title = Res.string.tips_k_notification_reply_title,
        body = Res.string.tips_k_notification_reply_body,
        demoDescription = Res.string.tips_k_notification_reply_demo,
        author = "buddhistblueberry",
        pullRequest = 300,
        demo = { NotificationReplyDemo(it) },
    ) else null,
    FeatureCard(
        id = "paste-image",
        version = "0.20.0",
        icon = Icons.Outlined.ContentPaste,
        title = Res.string.tips_k_paste_title,
        body = Res.string.tips_k_paste_body,
        demoDescription = Res.string.tips_k_paste_demo,
        author = "buddhistblueberry",
        // Filled with the upstream pull request number once it is opened.
        pullRequest = null,
        demo = { PasteImageDemo(it) },
    ),
)
