package io.github.beppe2880.opencodemobile.feature.settings.update

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.DownloadedUpdate
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.text.formatFileSize
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_check
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_check_checking
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_check_failed
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_check_latest
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_check_rate_limited
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_check_rate_limited_later
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_downloaded
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_ready_install
import io.github.beppe2880.opencodemobile.feature.settings.resources.update_sheet_versions_description
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import kotlin.time.Clock

/**
 * "Check for updates" under the update notice choice in Settings; null where it cannot work, such
 * as previews and the live demo's options, which then show the choice alone.
 */
internal val LocalUpdateCheck = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

/** The ViewModel of the updates in Settings: it never looks or opens the sheet on its own. */
@Composable
private fun settingsUpdates(): UpdateNoticeViewModel = koinViewModel { parametersOf(false) }

/**
 * Hosts Settings' update sheet, opened by "Check for updates", and provides that button to the
 * pages under [content]. Outside the pages, so leaving the Updates page keeps the sheet.
 */
@Composable
fun UpdateCheckHost(content: @Composable () -> Unit) {
    val viewModel = settingsUpdates()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is UpdateNoticeEffect.OpenUrl -> runCatching { uriHandler.openUri(effect.url) }
        }
    }
    CompositionLocalProvider(LocalUpdateCheck provides UpdateCheckSlot) {
        content()
    }
    if (state.sheetVisible) UpdateSheet(state, viewModel::onEvent)
}

/** One instance, so providing it never recomposes the pages. */
private val UpdateCheckSlot: @Composable () -> Unit = { UpdateCheckRoute() }

@Composable
private fun UpdateCheckRoute() {
    val viewModel = settingsUpdates()
    val state by viewModel.state.collectAsStateWithLifecycle()
    UpdateCheckRow(
        check = state.check,
        installedVersion = state.installedVersion,
        onCheck = { viewModel.onEvent(UpdateNoticeEvent.CheckNow) },
        downloaded = state.downloaded,
        onInstall = { viewModel.onEvent(UpdateNoticeEvent.Install) },
    )
}

/**
 * The button, a spinner in it while GitHub is asked, then the result under it. A newer version
 * already [downloaded] comes first, with Install.
 */
@Composable
internal fun UpdateCheckRow(
    check: UpdateCheck,
    installedVersion: String,
    onCheck: () -> Unit,
    modifier: Modifier = Modifier,
    downloaded: DownloadedUpdate? = null,
    onInstall: () -> Unit = {},
) {
    val c = OcTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(start = OcSpacing.lg, end = OcSpacing.lg, bottom = OcSpacing.md),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        if (downloaded != null) DownloadedRow(downloaded, installedVersion, onInstall)
        OcButton(
            text = stringResource(Res.string.update_check),
            onClick = onCheck,
            variant = OcButtonVariant.Secondary,
            loading = check == UpdateCheck.Checking,
            modifier = Modifier.fillMaxWidth().testTag("settings_update_check_button"),
        )
        val result = when (check) {
            UpdateCheck.Idle -> null
            UpdateCheck.Checking -> stringResource(Res.string.update_check_checking)
            UpdateCheck.UpToDate -> stringResource(Res.string.update_check_latest, installedVersion)
            UpdateCheck.Failed -> stringResource(Res.string.update_check_failed)
            is UpdateCheck.RateLimited -> rateLimitedText(check.retryAtMillis)
        }
        if (result != null) {
            Text(
                result,
                style = MaterialTheme.typography.bodySmall,
                color = if (check == UpdateCheck.Failed || check is UpdateCheck.RateLimited) c.danger.fg else c.textMuted,
                // Read out when it changes, since the focus stays on the button.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("settings_update_check_result"),
            )
        }
    }
}

/**
 * Why GitHub refused the check, with the minutes left until it accepts requests again (rounded
 * up, at least one); without a time when GitHub did not say or it is already over.
 */
@Composable
private fun rateLimitedText(retryAtMillis: Long?): String {
    val left = retryAtMillis?.minus(Clock.System.now().toEpochMilliseconds())
    if (left == null || left <= 0) return stringResource(Res.string.update_check_rate_limited_later)
    val minutes = ((left + MINUTE_MS - 1) / MINUTE_MS).toInt().coerceAtLeast(1)
    return pluralStringResource(Res.plurals.update_check_rate_limited, minutes, minutes)
}

private const val MINUTE_MS = 60_000L

/** "Version x is downloaded", the versions and size, and Install. */
@Composable
private fun DownloadedRow(downloaded: DownloadedUpdate, installedVersion: String, onInstall: () -> Unit) {
    val c = OcTheme.colors
    val description = stringResource(Res.string.update_sheet_versions_description, installedVersion, downloaded.version)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(OcRadius.md))
            .background(c.layer01)
            .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.md))
            .padding(start = OcSpacing.md, end = OcSpacing.sm, top = OcSpacing.sm, bottom = OcSpacing.sm)
            .testTag("settings_update_downloaded"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = c.success.fg, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.update_downloaded, downloaded.version),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = c.textBase,
            )
            Text(
                // Versions read left to right in every language.
                "$installedVersion → ${downloaded.version} · ${formatFileSize(downloaded.size)}",
                style = OcTheme.mono.codeSmall.copy(textDirection = TextDirection.Ltr),
                color = c.textMuted,
                modifier = Modifier.padding(top = OcSpacing.xxs).clearAndSetSemantics { contentDescription = description },
            )
        }
        OcButton(
            text = stringResource(Res.string.update_ready_install),
            onClick = onInstall,
            compact = true,
            modifier = Modifier.testTag("settings_update_install_button"),
        )
    }
}

@PreviewLightDark
@Composable
private fun UpdateCheckRowPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        Column {
            UpdateCheckRow(UpdateCheck.UpToDate, "1.3.0", onCheck = {})
            UpdateCheckRow(UpdateCheck.Idle, "1.3.0", onCheck = {}, downloaded = DownloadedUpdate("1.4.0", 8_544_396))
        }
    }
}
