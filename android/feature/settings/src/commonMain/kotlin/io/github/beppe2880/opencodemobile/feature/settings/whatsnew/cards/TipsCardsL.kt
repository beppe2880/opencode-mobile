package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Public
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_tunnel_routes_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_worktrees_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_worktrees_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_l_worktrees_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group L; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsL: List<FeatureCard> = listOf(
    FeatureCard(
        id = "chat-worktrees",
        version = "0.23.0",
        icon = Icons.Outlined.AccountTree,
        title = Res.string.tips_l_worktrees_title,
        body = Res.string.tips_l_worktrees_body,
        demoDescription = Res.string.tips_l_worktrees_demo,
        author = "Andrease11",
        pullRequest = null,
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
)
