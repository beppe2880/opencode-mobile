package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_saved_models_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_saved_models_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_saved_models_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The feature card of the saved model list; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsSavedModels: List<FeatureCard> = listOf(
    FeatureCard(
        id = "saved-model-list",
        version = "0.29.0",
        icon = Icons.Outlined.Bolt,
        title = Res.string.tips_saved_models_title,
        body = Res.string.tips_saved_models_body,
        demoDescription = Res.string.tips_saved_models_demo,
        author = "beppe2880",
        pullRequest = 585,
        demo = { SavedModelsDemo(it) },
    ),
)
