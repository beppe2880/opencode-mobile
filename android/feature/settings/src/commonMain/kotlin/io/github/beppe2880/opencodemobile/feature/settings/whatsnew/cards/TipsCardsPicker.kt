package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The feature card of the agent and model picker; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsPicker: List<FeatureCard> = listOf(
    FeatureCard(
        id = "model-picker-favorites",
        version = "0.26.0",
        icon = Icons.Outlined.StarOutline,
        title = Res.string.tips_picker_title,
        body = Res.string.tips_picker_body,
        demoDescription = Res.string.tips_picker_demo,
        author = "beppe2880",
        pullRequest = null,
        demo = { PickerFavoritesDemo(it) },
    ),
)
