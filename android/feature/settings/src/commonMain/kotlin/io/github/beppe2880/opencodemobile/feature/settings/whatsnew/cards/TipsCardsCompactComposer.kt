package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.UnfoldLess
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_p_compact_composer_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_p_compact_composer_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_p_compact_composer_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group P; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsCompactComposer: List<FeatureCard> = listOf(
    FeatureCard(
        id = "compact-composer",
        version = "0.27.0",
        icon = Icons.Outlined.UnfoldLess,
        title = Res.string.tips_p_compact_composer_title,
        body = Res.string.tips_p_compact_composer_body,
        demoDescription = Res.string.tips_p_compact_composer_demo,
        author = "beppe2880",
        pullRequest = 488,
        demo = { CompactComposerDemo(it) },
    ),
)
