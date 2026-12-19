package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Difference
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Tune
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_git_status_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_git_status_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_git_status_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_project_list_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_project_list_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_project_list_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_session_drafts_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_session_drafts_demo
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_session_drafts_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.FeatureCard

/** Feature cards of group N; see the toolkit in ../DemoKit.kt. */
internal val tipsCardsN: List<FeatureCard> = listOf(
    FeatureCard(
        id = "session-drafts",
        version = "0.25.0",
        icon = Icons.Outlined.Edit,
        title = Res.string.tips_n_session_drafts_title,
        body = Res.string.tips_n_session_drafts_body,
        demoDescription = Res.string.tips_n_session_drafts_demo,
        author = "beppe2880",
        pullRequest = 422,
        demo = { SessionDraftsDemo(it) },
    ),
    FeatureCard(
        id = "new-session-projects",
        version = "0.25.0",
        icon = Icons.Outlined.Tune,
        title = Res.string.tips_n_project_list_title,
        body = Res.string.tips_n_project_list_body,
        demoDescription = Res.string.tips_n_project_list_demo,
        author = "beppe2880",
        pullRequest = 425,
        demo = { ProjectListDemo(it) },
    ),
    FeatureCard(
        id = "browse-files-git-status",
        version = "0.27.0",
        icon = Icons.Outlined.Difference,
        title = Res.string.tips_n_git_status_title,
        body = Res.string.tips_n_git_status_body,
        demoDescription = Res.string.tips_n_git_status_demo,
        author = "rollins1338",
        pullRequest = 429,
        demo = { GitStatusDemo(it) },
    ),
)
