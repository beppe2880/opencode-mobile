package io.github.beppe2880.opencodemobile.feature.settings.notice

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
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceNoticePreferences
import io.github.beppe2880.opencodemobile.core.domain.ThisDeviceServer
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.this_device_notice_body
import io.github.beppe2880.opencodemobile.feature.settings.resources.this_device_notice_hide
import io.github.beppe2880.opencodemobile.feature.settings.resources.this_device_notice_open
import io.github.beppe2880.opencodemobile.feature.settings.resources.this_device_notice_title
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

sealed interface ThisDeviceNoticeEvent {
    data object Open : ThisDeviceNoticeEvent

    /** The X: the notice never comes back. */
    data object Dismiss : ThisDeviceNoticeEvent
}

/** Opens the connect screen, where This device is set up. */
data object OpenThisDevice

/**
 * Tells people who connect to other servers that OpenCode can run on this phone too, until they set
 * it up or close the notice.
 */
class ThisDeviceNoticeViewModel(
    private val thisDevice: ThisDeviceServer,
    private val preferences: ThisDeviceNoticePreferences,
) : BaseViewModel<Boolean, ThisDeviceNoticeEvent, OpenThisDevice>(false) {

    private val dismissed = MutableStateFlow(preferences.dismissed)

    init {
        viewModelScope.launch {
            combine(thisDevice.unused, dismissed) { unused, closed -> unused && !closed }.collect { visible -> updateState { visible } }
        }
    }

    override fun onEvent(event: ThisDeviceNoticeEvent) {
        when (event) {
            ThisDeviceNoticeEvent.Open -> viewModelScope.launch {
                thisDevice.enableBeta()
                sendEffect(OpenThisDevice)
            }
            ThisDeviceNoticeEvent.Dismiss -> {
                preferences.dismissed = true
                dismissed.value = true
            }
        }
    }
}

/** Above the sessions. Draws nothing where this build cannot run a server on the phone. */
@Composable
fun ThisDeviceBannerRoute(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: ThisDeviceNoticeViewModel = koinViewModel()
    val visible by viewModel.state.collectAsStateWithLifecycle()
    CollectEffect(viewModel.effect) { onOpen() }
    if (visible) {
        ThisDeviceBanner(
            onOpen = { viewModel.onEvent(ThisDeviceNoticeEvent.Open) },
            onDismiss = { viewModel.onEvent(ThisDeviceNoticeEvent.Dismiss) },
            modifier = modifier,
        )
    }
}

@Composable
fun ThisDeviceBanner(onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    val open = stringResource(Res.string.this_device_notice_open)
    Row(
        modifier = modifier.fillMaxWidth().clip(shape).background(c.layer01).border(1.dp, c.info.border, shape).testTag("this_device_notice"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One element for screen readers: the texts are its label, opening its action.
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 64.dp)
                .clickable(onClickLabel = open, role = Role.Button, onClick = onOpen)
                .padding(start = OcSpacing.md, top = OcSpacing.sm, bottom = OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, tint = c.info.fg, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.this_device_notice_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textBase,
                )
                Text(stringResource(Res.string.this_device_notice_body), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
            OcButton(open, onOpen, compact = true, modifier = Modifier.testTag("this_device_notice_open"))
        }
        OcIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(Res.string.this_device_notice_hide),
            onClick = onDismiss,
            tint = c.iconMuted,
            iconSize = 18.dp,
            modifier = Modifier.testTag("this_device_notice_hide"),
        )
    }
}

@PreviewLightDark
@Composable
private fun ThisDeviceBannerPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        ThisDeviceBanner(onOpen = {}, onDismiss = {}, modifier = Modifier.padding(OcSpacing.gutter))
    }
}
