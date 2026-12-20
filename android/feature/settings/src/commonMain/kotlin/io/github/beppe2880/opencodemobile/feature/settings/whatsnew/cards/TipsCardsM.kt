package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Schema
import androidx.compose.material.icons.outlined.Search
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_list_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_list_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_list_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_chat_search_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_files_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_files_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_files_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_export_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_export_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_export_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_m_mermaid_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group M; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsM: List<FeatureCard> = listOf(
    FeatureCard(
        id = "mermaid-export",
        version = "0.27.0",
        icon = Icons.Outlined.IosShare,
        title = Res.string.tips_m_mermaid_export_title,
        body = Res.string.tips_m_mermaid_export_body,
        demoDescription = Res.string.tips_m_mermaid_export_demo,
        author = "beppe2880",
        pullRequest = 485,
        demo = { MermaidExportDemo(it) },
    ),
    FeatureCard(
        id = "file-search",
        version = "0.26.0",
        icon = Icons.Outlined.Search,
        title = Res.string.tips_m_files_title,
        body = Res.string.tips_m_files_body,
        demoDescription = Res.string.tips_m_files_demo,
        author = "Andrease11",
        pullRequest = 426,
        demo = { FileSearchDemo(it) },
    ),
    FeatureCard(
        id = "chat-search",
        version = "0.24.0",
        icon = Icons.Outlined.Search,
        title = Res.string.tips_m_chat_search_title,
        body = Res.string.tips_m_chat_search_body,
        demoDescription = Res.string.tips_m_chat_search_demo,
        author = "rollins1338",
        pullRequest = 350,
        demo = { ChatSearchDemo(it) },
    ),
    FeatureCard(
        id = "chat-search-list",
        version = "0.24.0",
        icon = Icons.AutoMirrored.Outlined.List,
        title = Res.string.tips_m_chat_search_list_title,
        body = Res.string.tips_m_chat_search_list_body,
        demoDescription = Res.string.tips_m_chat_search_list_demo,
        author = "rollins1338",
        pullRequest = 355,
        demo = { ChatSearchListDemo(it) },
    ),
    FeatureCard(
        id = "mermaid-diagrams",
        version = "0.24.0",
        icon = Icons.Outlined.Schema,
        title = Res.string.tips_m_mermaid_title,
        body = Res.string.tips_m_mermaid_body,
        demoDescription = Res.string.tips_m_mermaid_demo,
        author = "beppe2880",
        pullRequest = 336,
        demo = { MermaidDemo(it) },
    ),
)
