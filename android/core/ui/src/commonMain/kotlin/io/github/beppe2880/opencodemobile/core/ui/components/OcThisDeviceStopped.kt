package io.github.beppe2880.opencodemobile.core.ui.components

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
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_this_device_open
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_this_device_starting
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_this_device_stopped_message
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_this_device_stopped_title
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.jetbrains.compose.resources.stringResource

/** The server on this phone is starting on its own: provided by the app shell. */
val LocalThisDeviceStarting = compositionLocalOf { false }

/**
 * In place of [OcSignInExpired] for the server on this phone: it has no password to renew, its
 * server is just not running (or not asked yet). [onOpen] leads to its status, Start and Stop, and
 * to the other saved servers. While [LocalThisDeviceStarting] it only says so.
 */
@Composable
fun OcThisDeviceStopped(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    if (LocalThisDeviceStarting.current) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.bgBase)
                .border(1.dp, c.borderBase, shape)
                .padding(OcSpacing.md)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("this_device_starting"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            OcSpinner()
            Text(stringResource(Res.string.oc_this_device_starting), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.warning.bg)
            .border(1.dp, c.warning.border, shape)
            .padding(OcSpacing.md)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("this_device_stopped"),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = c.warning.fg, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
                Text(
                    stringResource(Res.string.oc_this_device_stopped_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textBase,
                )
                Text(
                    stringResource(Res.string.oc_this_device_stopped_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
        }
        OcButton(
            text = stringResource(Res.string.oc_this_device_open),
            onClick = onOpen,
            leadingIcon = Icons.Outlined.PhoneAndroid,
            compact = true,
            modifier = Modifier.align(Alignment.End).testTag("this_device_open"),
        )
    }
}

@PreviewLightDark
@Composable
private fun OcThisDeviceStoppedPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        OcThisDeviceStopped(onOpen = {}, modifier = Modifier.padding(OcSpacing.gutter))
    }
}
