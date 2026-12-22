package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.text.label
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.feature.settings.DeveloperPrompt
import io.github.beppe2880.opencodemobile.feature.settings.SettingsEvent
import io.github.beppe2880.opencodemobile.feature.settings.SettingsState
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_ask_confirm
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_ask_text
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_ask_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_changed
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_area
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_area_hidden
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_area_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_area_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_reset_confirm
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** What [area] covers with these [settings]: while Developer mode hides some of its options, the names of the others. */
@Composable
internal fun areaDescription(area: SettingsArea, settings: AppSettings): String {
    val listed = area.options.filter { it.listedWith(settings) && it.supported }
    if (area.options.all { it.listedWith(settings) }) return stringResource(area.description)
    return listed.map { stringResource(it.titleRes) }.joinToString(" · ")
}

/** The Developer mode switch; while off it says how many hidden options were changed, as they keep working. */
@Composable
internal fun DeveloperModeCard(settings: AppSettings, screen: ScreenCapabilities, onEvent: (SettingsEvent) -> Unit, modifier: Modifier = Modifier) {
    val changed = if (settings.developerMode) 0 else changedAdvancedOptions(settings, screen).size
    val sub = stringResource(Res.string.settings_developer_mode_sub)
    OcCard(modifier) {
        OcSwitchRow(
            title = stringResource(Res.string.settings_developer_mode),
            subtitle = if (changed == 0) sub else sub + "\n" + pluralStringResource(Res.plurals.settings_developer_mode_changed, changed, changed),
            checked = settings.developerMode,
            onCheckedChange = { onEvent(SettingsEvent.DeveloperModeChanged(it)) },
            modifier = Modifier.testTag("settings_developer_mode_switch"),
        )
    }
}

/** Asks to turn Developer mode on to reach what was tapped. */
@Composable
internal fun DeveloperModeDialog(prompt: DeveloperPrompt, onEvent: (SettingsEvent) -> Unit) {
    val name = prompt.option?.let { stringResource(it.titleRes) } ?: prompt.part?.label() ?: prompt.area.label()
    OcConfirmDialog(
        title = stringResource(Res.string.settings_developer_mode_ask_title),
        text = stringResource(Res.string.settings_developer_mode_ask_text, name),
        confirmLabel = stringResource(Res.string.settings_developer_mode_ask_confirm),
        onConfirm = { onEvent(SettingsEvent.ConfirmDeveloperMode) },
        onDismiss = { onEvent(SettingsEvent.DismissDialog) },
        testTagPrefix = "settings_developer_mode",
    )
}

/** Puts the options of [area] back to their defaults; only there when one differs. */
@Composable
internal fun ResetAreaButton(area: SettingsArea, settings: AppSettings, screen: ScreenCapabilities, onEvent: (SettingsEvent) -> Unit) {
    if (changedOptions(area, settings, screen).isEmpty()) return
    OcButton(
        text = stringResource(Res.string.settings_reset_area),
        onClick = { onEvent(SettingsEvent.RequestResetArea(area)) },
        variant = OcButtonVariant.Secondary,
        modifier = Modifier.fillMaxWidth().padding(bottom = OcSpacing.lg).testTag("settings_reset_area_button"),
    )
}

@Composable
internal fun ResetAreaDialog(area: SettingsArea, state: SettingsState, screen: ScreenCapabilities, onEvent: (SettingsEvent) -> Unit) {
    val hidden = changedOptions(area, state.settings, screen).count { !it.listedWith(state.settings) }
    val message = stringResource(Res.string.settings_reset_area_message)
    OcConfirmDialog(
        title = stringResource(Res.string.settings_reset_area_title, area.label()),
        text = if (hidden == 0) message else message + "\n\n" + pluralStringResource(Res.plurals.settings_reset_area_hidden, hidden, hidden),
        confirmLabel = stringResource(Res.string.settings_reset_confirm),
        destructive = true,
        onConfirm = { onEvent(SettingsEvent.ConfirmResetArea) },
        onDismiss = { onEvent(SettingsEvent.DismissDialog) },
        testTagPrefix = "settings_reset_area",
    )
}
