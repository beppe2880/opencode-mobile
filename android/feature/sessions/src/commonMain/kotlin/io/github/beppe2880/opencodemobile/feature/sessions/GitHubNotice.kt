package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.GitHubNoticePreferences
import io.github.beppe2880.opencodemobile.core.domain.GitHubRepository
import io.github.beppe2880.opencodemobile.core.domain.GitHubStatus
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_connect
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_notice_body
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_notice_connect
import io.github.beppe2880.opencodemobile.feature.sessions.resources.github_notice_hide
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

data class GitHubNoticeState(val visible: Boolean = false)

sealed interface GitHubNoticeEvent {
    /** The session list is on screen or left it. */
    data class Shown(val shown: Boolean) : GitHubNoticeEvent
    data object Dismiss : GitHubNoticeEvent
}

/**
 * Invites to connect GitHub above the sessions of the server on this device, whose projects have to
 * come from somewhere: only while it runs and nobody is signed in, until the user closes it. Its native
 * engine has no `gh`: the sheet then says to switch to Debian.
 */
class GitHubNoticeViewModel(
    private val gitHub: GitHubRepository,
    private val servers: ServerRepository,
    private val preferences: GitHubNoticePreferences,
) : BaseViewModel<GitHubNoticeState, GitHubNoticeEvent, Nothing>(GitHubNoticeState()) {

    private val shown = MutableStateFlow(false)
    private val dismissed = MutableStateFlow(preferences.dismissed)

    init {
        // Without its password that server is not running.
        val running = servers.activeServer.map { server -> server?.takeIf { it.isThisDevice && it.secret.isNotEmpty() }?.let(ServerProfile::id) }
        viewModelScope.launch {
            combine(running, gitHub.known, dismissed) { id, known, closed ->
                !closed && id != null && (known[id] == GitHubStatus.SignedOut || known[id] == GitHubStatus.Missing)
            }
                .collect { visible -> updateState { it.copy(visible = visible) } }
        }
        viewModelScope.launch {
            combine(running, shown, dismissed) { id, onScreen, closed -> id.takeIf { onScreen && !closed } }
                .distinctUntilChanged()
                // Asked again on each return, in case the user signed in from a terminal. A failure leaves things as they were.
                .collectLatest { id -> if (id != null && gitHub.known.value[id] !is GitHubStatus.SignedIn) gitHub.status() }
        }
    }

    override fun onEvent(event: GitHubNoticeEvent) {
        when (event) {
            is GitHubNoticeEvent.Shown -> shown.value = event.shown
            GitHubNoticeEvent.Dismiss -> {
                preferences.dismissed = true
                dismissed.value = true
            }
        }
    }
}

@Composable
internal fun GitHubNotice(onConnect: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    Row(
        modifier = modifier.fillMaxWidth().clip(shape).background(c.layer01).border(1.dp, c.info.border, shape).testTag("github_notice"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One element for screen readers: the texts are its label, connecting its action.
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 64.dp)
                .clickable(onClickLabel = stringResource(Res.string.github_notice_connect), role = Role.Button, onClick = onConnect)
                .padding(start = OcSpacing.md, top = OcSpacing.sm, bottom = OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = c.info.fg, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.github_connect),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textBase,
                )
                Text(stringResource(Res.string.github_notice_body), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
            OcButton(stringResource(Res.string.github_notice_connect), onConnect, compact = true, modifier = Modifier.testTag("github_notice_connect"))
        }
        OcIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(Res.string.github_notice_hide),
            onClick = onDismiss,
            tint = c.iconMuted,
            iconSize = 18.dp,
            modifier = Modifier.testTag("github_notice_hide"),
        )
    }
}
