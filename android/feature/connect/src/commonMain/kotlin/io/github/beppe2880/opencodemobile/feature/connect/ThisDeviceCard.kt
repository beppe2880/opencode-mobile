package io.github.beppe2880.opencodemobile.feature.connect

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ThisDevice
import io.github.beppe2880.opencodemobile.core.ui.components.OcBadge
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.connect.resources.Res
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_beta
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_check
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_checking
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_connect
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_download
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_failed
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_missing
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_no_answer
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_offer_body
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_offer_enable
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_offer_title
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_running
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_start
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_starting
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_stop
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_stopped
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_stopping
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_title
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_unavailable
import io.github.beppe2880.opencodemobile.feature.connect.resources.connect_this_device_unsupported
import org.jetbrains.compose.resources.stringResource

/**
 * The server the companion app runs on this phone: what it reports and the one action that fits,
 * started and stopped only from here.
 */
@Composable
internal fun ThisDeviceCard(state: ThisDeviceState, enabled: Boolean, onEvent: (ConnectEvent) -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val name = stringResource(Res.string.connect_this_device_title)
    val actionsEnabled = enabled && !state.busy
    OcCard(modifier = modifier.fillMaxWidth().testTag("connect_this_device")) {
        Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                OcBadge(stringResource(Res.string.connect_this_device_beta), c.warning)
            }
            val transient = state.status in setOf(ThisDeviceStatus.Checking, ThisDeviceStatus.Starting, ThisDeviceStatus.Stopping)
            Row(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("connect_this_device_status"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                if (transient && state.busy) OcSpinner()
                Text(statusText(state), style = MaterialTheme.typography.bodySmall, color = statusColor(state.status))
            }
            state.error?.let {
                Text(
                    it.resolve(),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.danger.fg,
                    modifier = Modifier.testTag("connect_this_device_error"),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                when (state.status) {
                    ThisDeviceStatus.Checking -> Unit
                    ThisDeviceStatus.Missing -> {
                        val uriHandler = LocalUriHandler.current
                        OcButton(
                            text = stringResource(Res.string.connect_this_device_download),
                            onClick = { runCatching { uriHandler.openUri(ThisDevice.DOWNLOAD_URL) } },
                            enabled = actionsEnabled,
                            compact = true,
                            modifier = Modifier.testTag("connect_this_device_download"),
                        )
                        CheckAgainButton(actionsEnabled, onEvent)
                    }
                    ThisDeviceStatus.Stopped, ThisDeviceStatus.Failed -> OcButton(
                        text = stringResource(Res.string.connect_this_device_start),
                        onClick = { onEvent(ConnectEvent.StartThisDevice(name)) },
                        enabled = actionsEnabled,
                        compact = true,
                        modifier = Modifier.testTag("connect_this_device_start"),
                    )
                    ThisDeviceStatus.Running -> {
                        OcButton(
                            text = stringResource(Res.string.connect_this_device_connect),
                            onClick = { onEvent(ConnectEvent.ConnectThisDevice(name)) },
                            enabled = actionsEnabled,
                            loading = state.busy,
                            compact = true,
                            modifier = Modifier.testTag("connect_this_device_connect"),
                        )
                        OcButton(
                            text = stringResource(Res.string.connect_this_device_stop),
                            onClick = { onEvent(ConnectEvent.StopThisDevice) },
                            enabled = actionsEnabled,
                            variant = OcButtonVariant.Secondary,
                            compact = true,
                            modifier = Modifier.testTag("connect_this_device_stop"),
                        )
                    }
                    else -> CheckAgainButton(actionsEnabled, onEvent)
                }
            }
        }
    }
}

@Composable
private fun CheckAgainButton(enabled: Boolean, onEvent: (ConnectEvent) -> Unit) {
    OcButton(
        text = stringResource(Res.string.connect_this_device_check),
        onClick = { onEvent(ConnectEvent.RefreshThisDevice) },
        enabled = enabled,
        variant = OcButtonVariant.Secondary,
        compact = true,
        modifier = Modifier.testTag("connect_this_device_check"),
    )
}

/** Offers the beta to people without a server too, who cannot reach its switch in Settings. */
@Composable
internal fun ThisDeviceOffer(onEnable: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    OcCard(modifier = modifier.fillMaxWidth().testTag("connect_this_device_offer")) {
        Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(Res.string.connect_this_device_offer_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textBase,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                OcBadge(stringResource(Res.string.connect_this_device_beta), c.warning)
            }
            Text(stringResource(Res.string.connect_this_device_offer_body), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            OcButton(
                text = stringResource(Res.string.connect_this_device_offer_enable),
                onClick = onEnable,
                enabled = enabled,
                variant = OcButtonVariant.Secondary,
                compact = true,
                modifier = Modifier.testTag("connect_this_device_enable"),
            )
        }
    }
}

@Composable
private fun statusText(state: ThisDeviceState): String = when (state.status) {
    ThisDeviceStatus.Checking -> stringResource(Res.string.connect_this_device_checking)
    ThisDeviceStatus.Missing -> stringResource(Res.string.connect_this_device_missing)
    ThisDeviceStatus.Unsupported -> stringResource(Res.string.connect_this_device_unsupported)
    ThisDeviceStatus.NoAnswer -> stringResource(Res.string.connect_this_device_no_answer)
    ThisDeviceStatus.Unavailable -> stringResource(Res.string.connect_this_device_unavailable)
    ThisDeviceStatus.Stopped -> stringResource(Res.string.connect_this_device_stopped)
    ThisDeviceStatus.Starting -> stringResource(Res.string.connect_this_device_starting)
    ThisDeviceStatus.Running -> stringResource(Res.string.connect_this_device_running, state.port ?: 0)
    ThisDeviceStatus.Stopping -> stringResource(Res.string.connect_this_device_stopping)
    ThisDeviceStatus.Failed -> stringResource(Res.string.connect_this_device_failed)
}

@Composable
private fun statusColor(status: ThisDeviceStatus) = when (status) {
    ThisDeviceStatus.Running -> OcTheme.colors.success.fg
    ThisDeviceStatus.Failed, ThisDeviceStatus.Unsupported -> OcTheme.colors.danger.fg
    else -> OcTheme.colors.textMuted
}

@PreviewLightDark
@Composable
private fun ThisDeviceCardPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        ThisDeviceCard(ThisDeviceState(ThisDeviceStatus.Running, port = 41_873), enabled = true, onEvent = {})
    }
}
