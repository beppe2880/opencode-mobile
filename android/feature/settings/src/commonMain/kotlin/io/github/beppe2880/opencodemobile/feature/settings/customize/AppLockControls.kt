package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import io.github.beppe2880.opencodemobile.core.domain.APP_LOCK_MAX_MINUTES
import io.github.beppe2880.opencodemobile.core.domain.APP_LOCK_MINUTE_CHOICES
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextInputDialog
import io.github.beppe2880.opencodemobile.core.ui.platform.DeviceAuthResult
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberDeviceAuthenticator
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberLocationPermission
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.SettingInfo
import io.github.beppe2880.opencodemobile.feature.settings.SettingTitle
import io.github.beppe2880.opencodemobile.feature.settings.SettingsEvent
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_after_hours
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_after_minutes
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_confirm_subtitle
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_confirm_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_custom
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_custom_label
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_custom_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_hours
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_immediately
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_minutes
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_never
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_unavailable
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_wifi_add
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_wifi_denied
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_wifi_missing
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_app_lock_wifi_remove
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_save
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The app lock switch. Turning it on asks for the system prompt first, so it can't be turned on
 * where it would not open; without any screen lock on the device it is off and says why (checked
 * again when the user comes back from setting one up).
 */
@Composable
internal fun AppLockControl(title: String, subtitle: String, enabled: Boolean, onEvent: (SettingsEvent) -> Unit, modifier: Modifier = Modifier) {
    val authenticator = rememberDeviceAuthenticator()
    val scope = rememberCoroutineScope()
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val available = remember(lifecycleState) { authenticator.isAvailable() }
    val confirmTitle = stringResource(Res.string.settings_app_lock_confirm_title)
    val confirmSubtitle = stringResource(Res.string.settings_app_lock_confirm_subtitle)
    var confirming by remember { mutableStateOf(false) }
    SettingInfo(title, subtitle.takeIf { available || enabled }, "settings_app_lock") { info ->
        OcSwitchRow(
            title = title,
            titleAction = info,
            subtitle = if (available || enabled) null else stringResource(Res.string.settings_app_lock_unavailable),
            checked = enabled,
            enabled = (available || enabled) && !confirming,
            onCheckedChange = { on ->
                if (!on) {
                    onEvent(SettingsEvent.AppLockChanged(false))
                } else {
                    confirming = true
                    scope.launch {
                        try {
                            if (authenticator.authenticate(confirmTitle, confirmSubtitle) == DeviceAuthResult.Success) {
                                onEvent(SettingsEvent.AppLockChanged(true))
                            }
                        } finally {
                            confirming = false
                        }
                    }
                }
            },
            modifier = modifier,
        )
    }
}

/**
 * When the lock asks again after one kind of absence: never, right away or after some minutes.
 * One row with the current value in a chip, like the screen lock settings of the phone; the
 * choices open in a menu, with a custom number of minutes from a dialog.
 */
@Composable
internal fun AppLockAgainControl(
    title: String,
    minutes: Int?,
    tag: String,
    modifier: Modifier = Modifier,
    onChange: (Int?) -> Unit,
) {
    val c = OcTheme.colors
    var open by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    val value = lockAfterLabel(minutes, short = true)
    OcListRow(
        title = title,
        titleMaxLines = Int.MAX_VALUE,
        onClick = { open = true },
        trailing = {
            OcChip(
                text = value,
                onClick = { open = true },
                selected = minutes != null,
                trailingIcon = Icons.Outlined.ExpandMore,
                modifier = Modifier.testTag("${tag}_value"),
            )
        },
        modifier = modifier.semantics { role = Role.DropdownList }.testTag(tag),
    )
    if (open) {
        // A sheet, like the session mute choices: a menu this long has no good place on the page.
        OcBottomSheet(onDismiss = { open = false }, testTag = "${tag}_sheet") {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = c.textBase,
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
            )
            val choices = (APP_LOCK_MINUTE_CHOICES + listOfNotNull(minutes)).distinct().sorted()
            choices.forEach { choice ->
                LockChoice(lockAfterLabel(choice, short = false), checked = choice == minutes, tag = "${tag}_$choice") {
                    open = false
                    onChange(choice)
                }
            }
            LockChoice(stringResource(Res.string.settings_app_lock_custom), checked = false, tag = "${tag}_custom") {
                open = false
                custom = true
            }
            OcDivider(Modifier.padding(vertical = OcSpacing.xs))
            LockChoice(stringResource(Res.string.settings_app_lock_never), checked = minutes == null, tag = "${tag}_never") {
                open = false
                onChange(null)
            }
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = OcSpacing.lg))
        }
    }
    if (custom) {
        OcTextInputDialog(
            title = stringResource(Res.string.settings_app_lock_custom_title),
            initialValue = minutes?.takeIf { it !in APP_LOCK_MINUTE_CHOICES }?.toString().orEmpty(),
            confirmLabel = stringResource(Res.string.settings_save),
            onConfirm = { text ->
                text.toIntOrNull()?.let(onChange)
                custom = false
            },
            onDismiss = { custom = false },
            testTagPrefix = "${tag}_custom",
            label = stringResource(Res.string.settings_app_lock_custom_label),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isValid = { it.toIntOrNull() in 1..APP_LOCK_MAX_MINUTES },
        )
    }
}

/** "Immediately", "5 min" / "After 5 minutes", "1 hour" / "After 1 hour", or "Never" for null. */
@Composable
private fun lockAfterLabel(minutes: Int?, short: Boolean): String = when {
    minutes == null -> stringResource(Res.string.settings_app_lock_never)
    minutes == 0 -> stringResource(Res.string.settings_app_lock_immediately)
    minutes % 60 == 0 && short -> pluralStringResource(Res.plurals.settings_app_lock_hours, minutes / 60, minutes / 60)
    minutes % 60 == 0 -> pluralStringResource(Res.plurals.settings_app_lock_after_hours, minutes / 60, minutes / 60)
    short -> stringResource(Res.string.settings_app_lock_minutes, minutes)
    else -> pluralStringResource(Res.plurals.settings_app_lock_after_minutes, minutes, minutes)
}

@Composable
private fun LockChoice(text: String, checked: Boolean, tag: String, onClick: () -> Unit) {
    val c = OcTheme.colors
    OcListRow(
        title = text,
        titleColor = if (checked) c.textAccent else c.textBase,
        onClick = onClick,
        trailing = if (checked) {
            { Icon(Icons.Outlined.Check, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(20.dp)) }
        } else {
            null
        },
        modifier = Modifier.testTag(tag).semantics { selected = checked },
    )
}

/**
 * The trusted Wi-Fi networks, each with a remove button, and a button that adds the current one.
 * Android only tells the network name with the location permission, asked here.
 */
@Composable
internal fun TrustedWifiControl(title: String, subtitle: String, networks: List<String>, nameMissing: Boolean, onEvent: (SettingsEvent) -> Unit) {
    val c = OcTheme.colors
    val permission = rememberLocationPermission()
    var denied by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        SettingTitle(title, subtitle, "settings_app_lock_wifi")
        networks.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Wifi, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(18.dp))
                Text(name, style = MaterialTheme.typography.bodyMedium, color = c.textBase, modifier = Modifier.weight(1f).padding(start = OcSpacing.sm))
                OcIconButton(
                    icon = Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.settings_app_lock_wifi_remove, name),
                    onClick = { onEvent(SettingsEvent.RemoveTrustedWifi(name)) },
                    modifier = Modifier.testTag("settings_app_lock_wifi_remove_$name"),
                )
            }
        }
        OcButton(
            text = stringResource(Res.string.settings_app_lock_wifi_add),
            onClick = {
                permission.request { granted ->
                    denied = !granted
                    if (granted) onEvent(SettingsEvent.AddCurrentWifi)
                }
            },
            variant = OcButtonVariant.Secondary,
            leadingIcon = Icons.Outlined.Add,
            modifier = Modifier.testTag("settings_app_lock_wifi_add"),
        )
        when {
            denied -> Res.string.settings_app_lock_wifi_denied
            nameMissing -> Res.string.settings_app_lock_wifi_missing
            else -> null
        }?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall, color = c.danger.fg) }
    }
}
