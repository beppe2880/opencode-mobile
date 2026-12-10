package io.github.beppe2880.opencodemobile.feature.settings.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.AppRelease
import io.github.beppe2880.opencodemobile.core.domain.ReleaseNote
import io.github.beppe2880.opencodemobile.core.domain.ReleaseSection
import io.github.beppe2880.opencodemobile.core.domain.ReleaseSectionKind
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_cancel
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_progress_description
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_download_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_downloading_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_failed_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_failed_retry
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_failed_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_notes_breaking
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_notes_features
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_notes_fixes
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_open_release_page
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_permission_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_permission_open
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_permission_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_ready_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_ready_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_ready_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_release_notes
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_hide_changelog
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_later
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_skip
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_version
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_versions_description
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_view_changelog
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_whats_new
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The sheet announcing a newer release: on its own once per app start when the update notice is
 * a window, or when the banner is tapped; draws nothing otherwise. Shares its ViewModel with
 * [UpdateNoticeRoute] in the same screen.
 */
@Composable
fun UpdateSheetRoute() {
    val viewModel: UpdateNoticeViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is UpdateNoticeEffect.OpenUrl -> runCatching { uriHandler.openUri(effect.url) }
        }
    }
    if (state.sheetVisible) UpdateSheet(state, viewModel::onEvent)
}

@Composable
fun UpdateSheet(state: UpdateNoticeState, onEvent: (UpdateNoticeEvent) -> Unit) {
    // Swiping it away, Back or a tap outside count as Later.
    // Back from the system settings: the app may be allowed to install apps now.
    LifecycleResumeEffect(Unit) {
        onEvent(UpdateNoticeEvent.Resumed)
        onPauseOrDispose { }
    }
    OcBottomSheet(onDismiss = { onEvent(UpdateNoticeEvent.Later) }, testTag = "update_sheet") {
        UpdateSheetContent(
            state = state,
            onEvent = onEvent,
            // The sheet already pads its content for the navigation bar: this adds only what it left,
            // not a second bar-high gap under the buttons.
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
        )
    }
}

/**
 * Title, versions, "What's new" while [UpdateNoticeState.changelogVisible], and the actions:
 * update, show or hide the changelog (when there are notes), later, skip. Also drawn by the
 * Settings preview. With [scrollNotes] the notes scroll between the title and the actions, which
 * stay in sight.
 */
@Composable
fun UpdateSheetContent(
    state: UpdateNoticeState,
    onEvent: (UpdateNoticeEvent) -> Unit,
    modifier: Modifier = Modifier,
    scrollNotes: Boolean = true,
) {
    val release = state.release ?: return
    val action = state.action ?: return
    val c = OcTheme.colors
    Column(modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg).padding(bottom = OcSpacing.lg)) {
        val download = state.download
        val (titleIcon, titleTint, title) = when (download) {
            null -> Triple(Icons.Outlined.NewReleases, c.textAccent, Res.string.update_sheet_title)
            UpdateDownload.NeedsPermission -> Triple(Icons.Outlined.VerifiedUser, c.textAccent, Res.string.update_permission_title)
            is UpdateDownload.Running -> Triple(Icons.Outlined.Download, c.textAccent, Res.string.update_downloading_title)
            is UpdateDownload.Ready -> Triple(Icons.Outlined.CheckCircle, c.success.fg, Res.string.update_ready_title)
            UpdateDownload.Failed -> Triple(Icons.Outlined.ErrorOutline, c.danger.fg, Res.string.update_failed_title)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Icon(titleIcon, contentDescription = null, tint = titleTint, modifier = Modifier.size(22.dp))
            Text(
                stringResource(title),
                style = MaterialTheme.typography.titleMedium,
                color = c.textBase,
                modifier = Modifier.semantics { heading() }.testTag("update_sheet_title"),
            )
        }
        if (state.installedVersion.isNotEmpty()) {
            val description = stringResource(Res.string.update_sheet_versions_description, state.installedVersion, release.version)
            Text(
                // Versions read left to right in every language.
                "${state.installedVersion} → ${release.version}",
                style = OcTheme.mono.codeSmall.copy(textDirection = TextDirection.Ltr),
                color = c.textMuted,
                modifier = Modifier
                    .padding(top = OcSpacing.xs)
                    .clearAndSetSemantics { contentDescription = description }
                    .testTag("update_sheet_versions"),
            )
        }
        if (download != null) {
            DownloadBody(download, onEvent)
        } else {
            val apk = release.apk
            if (action.kind == UpdateActionKind.DownloadAndInstall && apk != null) {
                Text(
                    stringResource(Res.string.update_download_size, formatFileSize(apk.size)),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(top = OcSpacing.md).testTag("update_sheet_download_size"),
                )
            }
            val hasChanges = state.changes.isNotEmpty()
            if (hasChanges && state.changelogVisible) {
                Text(
                    stringResource(Res.string.update_sheet_whats_new),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    modifier = Modifier.padding(top = OcSpacing.lg, bottom = OcSpacing.xs).semantics { heading() },
                )
                Column(
                    (if (scrollNotes) Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()) else Modifier)
                        .testTag("update_sheet_notes"),
                ) {
                    val several = state.changes.size > 1
                    state.changes.forEach { changes -> VersionNotes(changes, showVersion = several) }
                }
                // Marks where the notes scroll under the actions.
                OcDivider(Modifier.padding(top = OcSpacing.sm))
            }
            Column(Modifier.padding(top = OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                OcButton(
                    text = stringResource(
                        when (action.kind) {
                            UpdateActionKind.Download -> Res.string.update_download
                            UpdateActionKind.DownloadAndInstall -> Res.string.update_download_install
                            UpdateActionKind.ReleaseNotes -> Res.string.update_release_notes
                            UpdateActionKind.Store -> Res.string.update_install
                        },
                    ),
                    onClick = { onEvent(UpdateNoticeEvent.Open) },
                    leadingIcon = if (action.kind == UpdateActionKind.DownloadAndInstall) Icons.Outlined.Download else null,
                    modifier = Modifier.fillMaxWidth().testTag("update_sheet_open"),
                )
                if (hasChanges) {
                    OcButton(
                        text = stringResource(if (state.changelogVisible) Res.string.update_sheet_hide_changelog else Res.string.update_sheet_view_changelog),
                        onClick = { onEvent(UpdateNoticeEvent.ToggleChangelog) },
                        variant = OcButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth().testTag("update_sheet_changelog"),
                    )
                }
                OcButton(
                    text = stringResource(Res.string.update_sheet_later),
                    onClick = { onEvent(UpdateNoticeEvent.Later) },
                    variant = OcButtonVariant.Secondary,
                    modifier = Modifier.fillMaxWidth().testTag("update_sheet_later"),
                )
                OcButton(
                    text = stringResource(Res.string.update_sheet_skip),
                    onClick = { onEvent(UpdateNoticeEvent.Dismiss) },
                    variant = OcButtonVariant.Ghost,
                    modifier = Modifier.fillMaxWidth().testTag("update_sheet_skip"),
                )
            }
        }
    }
}

/**
 * The sheet while the update is downloaded inside the app: the install permission, the filling
 * circle with the bytes so far, the downloaded APK ready to install, or the failure.
 */
@Composable
private fun DownloadBody(download: UpdateDownload, onEvent: (UpdateNoticeEvent) -> Unit) {
    val c = OcTheme.colors
    Column(Modifier.fillMaxWidth().padding(top = OcSpacing.md), horizontalAlignment = Alignment.CenterHorizontally) {
        when (download) {
            UpdateDownload.NeedsPermission -> {
                Message(stringResource(Res.string.update_permission_message), centered = false)
                Actions {
                    OcButton(
                        text = stringResource(Res.string.update_permission_open),
                        onClick = { onEvent(UpdateNoticeEvent.OpenInstallSettings) },
                        modifier = Modifier.fillMaxWidth().testTag("update_download_settings"),
                    )
                    ReleasePageButton(onEvent)
                }
            }
            is UpdateDownload.Running -> {
                val downloaded = formatFileSize(download.downloaded)
                val total = formatFileSize(download.total)
                val description = stringResource(Res.string.update_download_progress_description, downloaded, total)
                DownloadCircle(
                    fraction = download.fraction,
                    fillColor = c.bgAccent,
                    contentColor = c.onAccent,
                    percent = true,
                    modifier = Modifier
                        .clearAndSetSemantics {
                            contentDescription = description
                            progressBarRangeInfo = ProgressBarRangeInfo(download.fraction, 0f..1f)
                        }
                        .testTag("update_download_circle"),
                )
                Text(
                    buildAnnotatedString {
                        append(downloaded)
                        withStyle(SpanStyle(color = c.textFaint)) { append(" / $total") }
                    },
                    style = OcTheme.mono.codeSmall.copy(textDirection = TextDirection.Ltr),
                    color = c.textBase,
                    modifier = Modifier.padding(top = OcSpacing.sm).clearAndSetSemantics { },
                )
                // Blank until the speed is known, so the button below does not move.
                Text(
                    if (download.bytesPerSecond > 0) "${formatFileSize(download.bytesPerSecond)}/s" else "",
                    style = OcTheme.mono.label.copy(textDirection = TextDirection.Ltr),
                    color = c.textFaint,
                    modifier = Modifier.padding(top = OcSpacing.xxs).clearAndSetSemantics { },
                )
                Actions {
                    OcButton(
                        text = stringResource(Res.string.update_download_cancel),
                        onClick = { onEvent(UpdateNoticeEvent.CancelDownload) },
                        variant = OcButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth().testTag("update_download_cancel"),
                    )
                }
            }
            is UpdateDownload.Ready -> {
                DownloadCircle(
                    fraction = 1f,
                    fillColor = c.bgAccent,
                    contentColor = c.onAccent,
                    icon = Icons.Outlined.Check,
                    modifier = Modifier.clearAndSetSemantics { }.testTag("update_download_circle"),
                )
                Text(
                    stringResource(Res.string.update_ready_size, formatFileSize(download.size)),
                    style = OcTheme.mono.codeSmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(top = OcSpacing.sm),
                )
                Actions {
                    OcButton(
                        text = stringResource(Res.string.update_ready_install),
                        onClick = { onEvent(UpdateNoticeEvent.Install) },
                        modifier = Modifier.fillMaxWidth().testTag("update_download_install"),
                    )
                    OcButton(
                        text = stringResource(Res.string.update_sheet_later),
                        onClick = { onEvent(UpdateNoticeEvent.Later) },
                        variant = OcButtonVariant.Ghost,
                        modifier = Modifier.fillMaxWidth().testTag("update_download_later"),
                    )
                }
            }
            UpdateDownload.Failed -> {
                DownloadCircle(
                    fraction = 1f,
                    fillColor = c.danger.bg,
                    contentColor = c.danger.fg,
                    icon = Icons.Outlined.Close,
                    modifier = Modifier.clearAndSetSemantics { }.testTag("update_download_circle"),
                )
                Message(stringResource(Res.string.update_failed_message), centered = true)
                Actions {
                    OcButton(
                        text = stringResource(Res.string.update_failed_retry),
                        onClick = { onEvent(UpdateNoticeEvent.RetryDownload) },
                        modifier = Modifier.fillMaxWidth().testTag("update_download_retry"),
                    )
                    ReleasePageButton(onEvent)
                }
            }
        }
    }
}

@Composable
private fun Message(text: String, centered: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = OcTheme.colors.textMuted,
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth().padding(top = OcSpacing.sm),
    )
}

@Composable
private fun Actions(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = OcSpacing.lg), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) { content() }
}

@Composable
private fun ReleasePageButton(onEvent: (UpdateNoticeEvent) -> Unit) {
    OcButton(
        text = stringResource(Res.string.update_open_release_page),
        onClick = { onEvent(UpdateNoticeEvent.OpenReleasePage) },
        variant = OcButtonVariant.Ghost,
        modifier = Modifier.fillMaxWidth().testTag("update_download_release_page"),
    )
}

@Composable
private fun VersionNotes(changes: VersionChanges, showVersion: Boolean) {
    val c = OcTheme.colors
    if (showVersion) {
        Text(
            stringResource(Res.string.update_sheet_version, changes.version),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = c.textBase,
            modifier = Modifier.padding(top = OcSpacing.md).semantics { heading() },
        )
    }
    changes.sections.forEach { section ->
        val title = section.label()
        if (title.isNotEmpty()) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                modifier = Modifier.padding(top = OcSpacing.sm, bottom = OcSpacing.xxs).semantics { heading() },
            )
        }
        section.items.forEach { NoteRow(it) }
    }
}

@Composable
private fun NoteRow(note: ReleaseNote) {
    val c = OcTheme.colors
    Row(Modifier.fillMaxWidth().padding(vertical = OcSpacing.xxs), horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Text("•", style = MaterialTheme.typography.bodyMedium, color = c.textMuted, modifier = Modifier.clearAndSetSemantics { })
        Text(
            buildAnnotatedString {
                note.scope?.let { scope ->
                    withStyle(SpanStyle(color = c.textMuted, fontWeight = FontWeight.Medium)) { append(scope) }
                    append("  ")
                }
                append(note.text)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = c.textBase,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The heading of a group of notes: translated when it is a known one, as published otherwise. */
@Composable
private fun ReleaseSection.label(): String = when (kind) {
    ReleaseSectionKind.Features -> stringResource(Res.string.update_notes_features)
    ReleaseSectionKind.Fixes -> stringResource(Res.string.update_notes_fixes)
    ReleaseSectionKind.Breaking -> stringResource(Res.string.update_notes_breaking)
    ReleaseSectionKind.Other -> title
}

@PreviewLightDark
@Composable
private fun UpdateSheetContentPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        val release = AppRelease("0.9.0", "https://github.com/beppe2880/opencode-mobile/releases/tag/v0.9.0")
        UpdateSheetContent(
            state = UpdateNoticeState(
                release = release,
                action = UpdateTarget.Android.actionFor(release),
                installedVersion = "0.8.0",
                changelogVisible = true,
                changes = listOf(
                    VersionChanges(
                        "0.9.0",
                        listOf(
                            ReleaseSection(ReleaseSectionKind.Features, "Features", listOf(ReleaseNote("Follow the agent's work live", "chat"))),
                            ReleaseSection(ReleaseSectionKind.Fixes, "Bug fixes", listOf(ReleaseNote("Restore touch scrolling in the terminal", "terminal"))),
                        ),
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun DownloadPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        val release = AppRelease("0.24.0", "https://github.com/beppe2880/opencode-mobile/releases/tag/v0.24.0")
        Column {
            listOf(
                UpdateDownload.Running(downloaded = 3_600_000, total = 8_544_396, bytesPerSecond = 1_200_000),
                UpdateDownload.Ready(size = 8_544_396),
                UpdateDownload.Failed,
            ).forEach { download ->
                UpdateSheetContent(
                    state = UpdateNoticeState(
                        release = release,
                        action = UpdateAction(UpdateActionKind.DownloadAndInstall, release.url),
                        installedVersion = "0.23.0",
                        download = download,
                    ),
                    onEvent = {},
                )
            }
        }
    }
}
