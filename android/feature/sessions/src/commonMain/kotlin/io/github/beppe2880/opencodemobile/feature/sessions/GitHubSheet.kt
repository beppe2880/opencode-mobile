package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.GitHubProject
import io.github.beppe2880.opencodemobile.core.domain.GitHubSignIn
import io.github.beppe2880.opencodemobile.core.domain.GitHubStatus
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextClipboard
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_cancel
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_clone_typed
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_cloned_into
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_cloning
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_code_label
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_connect
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_connected_as
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_empty
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_missing
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_missing_this_device
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_open
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_private
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_retry
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_search
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_sign_out
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_step
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_subtitle
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_title
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_waiting
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Connects GitHub and clones a repository; [onCloned] gets the folder of the clone. */
@Composable
internal fun GitHubSheet(directory: String, onDismiss: () -> Unit, onCloned: (String) -> Unit) {
    val viewModel: GitHubViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    DisposableEffect(viewModel) {
        viewModel.onEvent(GitHubEvent.Open(directory))
        onDispose { viewModel.onEvent(GitHubEvent.Close) }
    }
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is GitHubEffect.Cloned -> onCloned(effect.path)
        }
    }
    OcBottomSheet(onDismiss = onDismiss, testTag = "github_sheet") {
        GitHubContent(state, viewModel::onEvent, Modifier.imePadding().windowInsetsPadding(WindowInsets.navigationBars))
    }
}

@Composable
internal fun GitHubContent(state: GitHubState, onEvent: (GitHubEvent) -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg).padding(bottom = OcSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            Icon(Icons.Outlined.Source, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(24.dp))
            Text(stringResource(Res.string.github_title), style = MaterialTheme.typography.titleMedium, color = c.textBase)
        }
        val status = state.status
        when {
            state.cloning != null -> Cloning(state.cloning, state.parent)
            state.signingIn -> SigningIn(state.code, onEvent)
            status == GitHubStatus.Missing -> Muted(
                stringResource(if (state.onThisDevice) Res.string.github_missing_this_device else Res.string.github_missing),
            )
            status == GitHubStatus.SignedOut -> {
                Muted(stringResource(Res.string.github_subtitle))
                OcButton(
                    stringResource(Res.string.github_connect),
                    { onEvent(GitHubEvent.SignIn) },
                    Modifier.fillMaxWidth().testTag("github_connect"),
                )
            }
            status is GitHubStatus.SignedIn -> Projects(state, status, onEvent)
            state.error == null -> Waiting(null)
        }
        state.error?.let { error ->
            Text(
                error.resolve(),
                style = MaterialTheme.typography.bodySmall,
                color = c.danger.fg,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("github_error"),
            )
            if (status == null) {
                OcButton(
                    stringResource(Res.string.github_retry),
                    { onEvent(GitHubEvent.Retry) },
                    Modifier.testTag("github_retry"),
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun Muted(text: String) = Text(text, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textMuted)

@Composable
private fun Waiting(text: String?) = Row(
    Modifier.heightIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
) {
    OcSpinner()
    if (text != null) Muted(text)
}

/** The code to confirm: one button copies it and opens GitHub, and the sheet goes on by itself. */
@Composable
private fun SigningIn(code: GitHubSignIn.Code?, onEvent: (GitHubEvent) -> Unit) {
    val c = OcTheme.colors
    val clipboard = rememberTextClipboard()
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    if (code == null) {
        Waiting(null)
    } else {
        Muted(stringResource(Res.string.github_step))
        OcCard(Modifier.fillMaxWidth(), color = c.layer01) {
            Column(
                Modifier.fillMaxWidth().padding(OcSpacing.lg).semantics(mergeDescendants = true) {},
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                Text(stringResource(Res.string.github_code_label), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
                Text(
                    code.code,
                    style = OcTheme.mono.code.copy(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp),
                    color = c.textBase,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("github_code"),
                )
            }
        }
        OcButton(
            stringResource(Res.string.github_open),
            {
                scope.launch {
                    clipboard.setText(code.code)
                    runCatching { uriHandler.openUri(code.url) }
                }
            },
            Modifier.fillMaxWidth().testTag("github_open"),
            leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
        )
        Waiting(stringResource(Res.string.github_waiting))
    }
    OcButton(
        stringResource(Res.string.github_cancel),
        { onEvent(GitHubEvent.CancelSignIn) },
        Modifier.fillMaxWidth().testTag("github_cancel"),
        variant = OcButtonVariant.Ghost,
    )
}

@Composable
private fun Cloning(name: String, parent: String?) {
    val c = OcTheme.colors
    Column(Modifier.testTag("github_cloning"), verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
        Waiting(stringResource(Res.string.github_cloning, name))
        LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.bgAccent, trackColor = c.layer03)
        parent?.let { Destination(it) }
    }
}

@Composable
private fun Destination(parent: String) = Text(
    stringResource(Res.string.github_cloned_into, parent),
    style = MaterialTheme.typography.bodySmall,
    color = OcTheme.colors.textFaint,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun Projects(state: GitHubState, status: GitHubStatus.SignedIn, onEvent: (GitHubEvent) -> Unit) {
    val c = OcTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = c.success.fg, modifier = Modifier.size(20.dp))
        Text(
            stringResource(Res.string.github_connected_as, status.login),
            style = MaterialTheme.typography.bodyMedium,
            color = c.textBase,
            modifier = Modifier.weight(1f).testTag("github_account"),
        )
        OcButton(
            stringResource(Res.string.github_sign_out),
            { onEvent(GitHubEvent.SignOut) },
            Modifier.testTag("github_sign_out"),
            variant = OcButtonVariant.Ghost,
            compact = true,
        )
    }
    OcSearchField(
        value = state.query,
        onValueChange = { onEvent(GitHubEvent.Query(it)) },
        placeholder = stringResource(Res.string.github_search),
        modifier = Modifier.fillMaxWidth().testTag("github_search"),
    )
    if (state.projects == null) {
        Waiting(null)
        return
    }
    LazyColumn(Modifier.fillMaxWidth().heightIn(min = 200.dp, max = 420.dp).testTag("github_projects")) {
        state.typed?.let { name ->
            item("typed") {
                ProjectRow(stringResource(Res.string.github_clone_typed, name), null, Icons.Outlined.CloudDownload, "github_clone_typed") {
                    onEvent(GitHubEvent.Clone(name))
                }
            }
        }
        items(state.shown, key = GitHubProject::fullName) { project ->
            ProjectRow(
                project.fullName,
                project.description,
                if (project.private) Icons.Outlined.Lock else Icons.Outlined.Source,
                "github_project_${project.fullName}",
                iconDescription = if (project.private) stringResource(Res.string.github_private) else null,
            ) { onEvent(GitHubEvent.Clone(project.fullName)) }
        }
        if (state.shown.isEmpty() && state.typed == null) item("empty") { Muted(stringResource(Res.string.github_empty)) }
    }
    state.parent?.let { Destination(it) }
}

@Composable
private fun ProjectRow(title: String, subtitle: String?, icon: ImageVector, tag: String, iconDescription: String? = null, onClick: () -> Unit) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(vertical = OcSpacing.sm).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(icon, contentDescription = iconDescription, tint = c.iconMuted, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
