package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_attachments_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_attachments_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_attachments_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of the attachment menu; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsAttachments: List<FeatureCard> = listOf(
    FeatureCard(
        id = "attachment-camera-quality",
        version = "0.26.0",
        icon = Icons.Outlined.PhotoCamera,
        title = Res.string.tips_o_attachments_title,
        body = Res.string.tips_o_attachments_body,
        demoDescription = Res.string.tips_o_attachments_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { AttachmentQualityDemo(it) },
    ),
)
