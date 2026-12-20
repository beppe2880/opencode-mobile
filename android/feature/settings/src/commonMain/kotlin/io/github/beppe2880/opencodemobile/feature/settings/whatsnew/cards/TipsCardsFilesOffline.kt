package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_files_offline_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_files_offline_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_files_offline_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of Browse files without a connection; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsFilesOffline: List<FeatureCard> = listOf(
    FeatureCard(
        id = "browse-files-offline",
        version = "0.27.0",
        icon = Icons.Outlined.CloudOff,
        title = Res.string.tips_files_offline_title,
        body = Res.string.tips_files_offline_body,
        demoDescription = Res.string.tips_files_offline_demo,
        author = "beppe2880",
        pullRequest = 480,
        demo = { FilesOfflineDemo(it) },
    ),
)
