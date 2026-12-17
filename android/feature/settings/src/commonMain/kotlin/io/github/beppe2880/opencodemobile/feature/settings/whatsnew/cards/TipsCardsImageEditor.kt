package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_image_editor_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_image_editor_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_o_image_editor_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of the image editor; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsImageEditor: List<FeatureCard> = listOf(
    FeatureCard(
        id = "image-editor",
        version = "0.27.0",
        icon = Icons.Outlined.Draw,
        title = Res.string.tips_o_image_editor_title,
        body = Res.string.tips_o_image_editor_body,
        demoDescription = Res.string.tips_o_image_editor_demo,
        author = "beppe2880",
        pullRequest = 448,
        demo = { ImageEditorDemo(it) },
    ),
)
