package io.github.beppe2880.opencodemobile.feature.settings.notice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.RemoteAccessNoticeRepository
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.isThisDevice
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.remote_access_banner_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.remote_access_banner_command
import io.github.beppe2880.opencodemobile.feature.settings.resources.remote_access_banner_dismiss
import io.github.beppe2880.opencodemobile.feature.settings.resources.remote_access_banner_title
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

sealed interface RemoteAccessNoticeEvent {
    /** The X: the notice goes away; it was shown once already. */
    data object Dismiss : RemoteAccessNoticeEvent
}

/** Shows the remote access notice once ([RemoteAccessNoticeRepository]); opening it checks whether it is due. */
class RemoteAccessNoticeViewModel(
    private val repository: RemoteAccessNoticeRepository,
    /** Hides the notice while the server on this phone is active: it is never reached remotely. */
    private val servers: ServerRepository? = null,
) : BaseViewModel<Boolean, RemoteAccessNoticeEvent, Nothing>(repository.visible.value && servers?.activeServer?.value?.isThisDevice != true) {

    init {
        viewModelScope.launch {
            val onThisDevice = servers?.activeServer?.map { it?.isThisDevice == true } ?: flowOf(false)
            combine(repository.visible, onThisDevice) { visible, local -> visible && !local }.collect { visible -> updateState { visible } }
        }
        viewModelScope.launch { repository.check() }
    }

    override fun onEvent(event: RemoteAccessNoticeEvent) {
        when (event) {
            RemoteAccessNoticeEvent.Dismiss -> viewModelScope.launch { repository.dismiss() }
        }
    }
}

/** Above the sessions: the one-time notice that a VPN is no longer needed. Draws nothing otherwise. */
@Composable
fun RemoteAccessBannerRoute(modifier: Modifier = Modifier) {
    val viewModel: RemoteAccessNoticeViewModel = koinViewModel()
    val visible by viewModel.state.collectAsStateWithLifecycle()
    if (visible) RemoteAccessBanner(onDismiss = { viewModel.onEvent(RemoteAccessNoticeEvent.Dismiss) }, modifier = modifier)
}

/** Stands in for the command in remote_access_banner_body, which gets its own line. */
private const val COMMAND_SLOT = "\u0000"

@Composable
fun RemoteAccessBanner(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    val command = stringResource(Res.string.remote_access_banner_command)
    val (before, after) = stringResource(Res.string.remote_access_banner_body, COMMAND_SLOT).split(COMMAND_SLOT, limit = 2)
        .let { it.first().trim() to it.getOrElse(1) { "" }.trim() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.layer01)
            .border(1.dp, c.info.border, shape)
            .testTag("remote_access_banner"),
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = OcSpacing.md, top = OcSpacing.md, bottom = OcSpacing.md)
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(c.info.bg).border(1.dp, c.info.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Public, contentDescription = null, tint = c.info.fg, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                Text(
                    stringResource(Res.string.remote_access_banner_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textBase,
                )
                if (before.isNotEmpty()) BodyText(before)
                CommandLine(command)
                if (after.isNotEmpty()) BodyText(after)
            }
        }
        OcIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(Res.string.remote_access_banner_dismiss),
            onClick = onDismiss,
            tint = c.iconMuted,
            iconSize = 18.dp,
            modifier = Modifier.testTag("remote_access_banner_dismiss"),
        )
    }
}

@Composable
private fun BodyText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
}

/**
 * The command in a code area of its own. Each argument stays whole: a narrow pane wraps only
 * between arguments, which keep their left-to-right order in RTL locales too.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommandLine(command: String) {
    val c = OcTheme.colors
    val style = MaterialTheme.typography.bodySmall.copy(fontFamily = OcTheme.mono.code.fontFamily, fontWeight = FontWeight.Medium)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(OcRadius.sm))
                .background(c.layer02)
                .padding(horizontal = OcSpacing.sm, vertical = OcSpacing.xs)
                .clearAndSetSemantics { contentDescription = command }
                .testTag("remote_access_banner_command"),
            // About the width of a space in the code font.
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            command.split(' ').filter { it.isNotEmpty() }.forEach { argument ->
                Text(argument, style = style, color = c.textAccent, softWrap = false, overflow = TextOverflow.Clip)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun RemoteAccessBannerPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        RemoteAccessBanner(onDismiss = {}, modifier = Modifier.padding(OcSpacing.gutter))
    }
}
