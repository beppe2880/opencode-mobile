package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TableChart
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_documents_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_documents_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_documents_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** The feature card of the document, table and archive previews; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsDocuments: List<FeatureCard> = listOf(
    FeatureCard(
        id = "document-preview",
        version = "0.28.0",
        icon = Icons.Outlined.TableChart,
        title = Res.string.tips_documents_title,
        body = Res.string.tips_documents_body,
        demoDescription = Res.string.tips_documents_demo,
        author = "beppe2880",
        pullRequest = 546,
        demo = { DocumentPreviewDemo(it) },
    ),
)
