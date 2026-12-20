package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_cloudflare_access_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_cloudflare_access_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_cloudflare_access_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The feature card of Cloudflare Access service tokens; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsCloudflareAccess: List<FeatureCard> = listOf(
    FeatureCard(
        id = "cloudflare-access",
        version = "0.27.0",
        icon = Icons.Outlined.Shield,
        title = Res.string.tips_cloudflare_access_title,
        body = Res.string.tips_cloudflare_access_body,
        demoDescription = Res.string.tips_cloudflare_access_demo,
        author = "beppe2880",
        pullRequest = 483,
        demo = { CloudflareAccessDemo(it) },
    ),
)
