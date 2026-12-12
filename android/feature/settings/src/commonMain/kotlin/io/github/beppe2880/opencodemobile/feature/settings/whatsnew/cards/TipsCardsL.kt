package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Public
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_browse_files_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_browse_files_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_project_cards_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_project_cards_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_project_cards_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_projects_picker_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_projects_picker_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_projects_picker_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_servers_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_servers_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_servers_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_swipe_servers_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_swipe_servers_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_swipe_servers_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_update_download_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_update_download_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_update_download_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_worktrees_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_worktrees_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_worktrees_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** Feature cards of group L; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsL: List<FeatureCard> = listOf(
    FeatureCard(
        id = "browse-workspace-files",
        version = "0.24.0",
        icon = Icons.Outlined.FolderOpen,
        title = UiRes.string.oc_browse_files,
        body = Res.string.tips_browse_files_body,
        demoDescription = Res.string.tips_browse_files_demo,
        author = "Andrease11",
        pullRequest = 353,
        demo = { BrowseFilesDemo(it) },
    ),
    FeatureCard(
        id = "swipe-servers",
        version = "0.24.0",
        icon = Icons.Outlined.Dns,
        title = Res.string.tips_l_swipe_servers_title,
        body = Res.string.tips_l_swipe_servers_body,
        demoDescription = Res.string.tips_l_swipe_servers_demo,
        author = "Andrease11",
        pullRequest = 354,
        demo = { SwipeServersDemo(it) },
    ),
    FeatureCard(
        id = "chat-worktrees",
        version = "0.23.0",
        icon = Icons.Outlined.AccountTree,
        title = Res.string.tips_l_worktrees_title,
        body = Res.string.tips_l_worktrees_body,
        demoDescription = Res.string.tips_l_worktrees_demo,
        author = "Andrease11",
        pullRequest = 325,
        demo = { ChatWorktreesDemo(it) },
    ),
    FeatureCard(
        id = "tunnel-routes",
        version = "0.20.0",
        icon = Icons.Outlined.Public,
        title = Res.string.tips_l_tunnel_routes_title,
        body = Res.string.tips_l_tunnel_routes_body,
        demoDescription = Res.string.tips_l_tunnel_routes_demo,
        author = "beppe2880",
        pullRequest = 303,
        morePullRequests = listOf(304),
        demo = { TunnelRoutesDemo(it) },
    ),
    FeatureCard(
        id = "servers-from-sessions",
        version = "0.24.0",
        icon = Icons.Outlined.Dns,
        title = Res.string.tips_l_servers_title,
        body = Res.string.tips_l_servers_body,
        demoDescription = Res.string.tips_l_servers_demo,
        author = "Andrease11",
        pullRequest = 307,
        morePullRequests = listOf(376),
        demo = { ServersFromSessionsDemo(it) },
    ),
    FeatureCard(
        id = "project-cards",
        version = "0.23.0",
        icon = Icons.Outlined.Folder,
        title = Res.string.tips_l_project_cards_title,
        body = Res.string.tips_l_project_cards_body,
        demoDescription = Res.string.tips_l_project_cards_demo,
        author = "beppe2880",
        pullRequest = 338,
        demo = { ProjectCardsDemo(it) },
    ),
    FeatureCard(
        id = "projects-picker",
        version = "0.23.0",
        icon = Icons.Outlined.FolderOpen,
        title = Res.string.tips_l_projects_picker_title,
        body = Res.string.tips_l_projects_picker_body,
        demoDescription = Res.string.tips_l_projects_picker_demo,
        author = "beppe2880",
        pullRequest = 340,
        demo = { ProjectsPickerDemo(it) },
    ),
    FeatureCard(
        id = "update-download",
        version = "0.24.0",
        icon = Icons.Outlined.Download,
        title = Res.string.tips_l_update_download_title,
        body = Res.string.tips_l_update_download_body,
        demoDescription = Res.string.tips_l_update_download_demo,
        author = "rollins1338",
        pullRequest = 348,
        demo = { UpdateDownloadDemo(it) },
    ),
)
