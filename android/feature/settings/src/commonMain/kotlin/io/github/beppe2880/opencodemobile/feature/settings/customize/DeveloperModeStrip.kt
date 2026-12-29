package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.SettingsArea
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.SettingInfo
import io.github.beppe2880.opencodemobile.feature.settings.SettingsEvent
import io.github.beppe2880.opencodemobile.feature.settings.SettingsState
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_more
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_developer_mode_on
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Developer mode at the top of the page of [area], with what it opens in [content]; nothing when the page has no advanced option. */
@Composable
internal fun AreaDeveloperMode(
    area: SettingsArea,
    state: SettingsState,
    screen: ScreenCapabilities,
    onEvent: (SettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val advanced = advancedOptions(area, state.settings, state.notificationsOn, screen)
    if (advanced.isEmpty()) return
    DeveloperModeStrip(
        on = state.settings.developerMode,
        options = advanced,
        onChange = { onEvent(SettingsEvent.DeveloperModeChanged(it)) },
        modifier = modifier,
        content = content,
    )
}

/**
 * Developer mode as a prompt with the number of advanced options and help on demand.
 */
@Composable
internal fun DeveloperModeStrip(
    on: Boolean,
    options: List<SettingOption>,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val c = OcTheme.colors
    val name = stringResource(Res.string.settings_developer_mode)
    OcCard(modifier, color = c.layer01) {
        Column(
            Modifier
                .fillMaxWidth()
                .testTag("settings_area_developer_mode")
                .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs),
        ) {
            SettingInfo(
                name,
                if (on) stringResource(Res.string.settings_developer_mode_on)
                else pluralStringResource(Res.plurals.settings_developer_mode_more, options.size, options.size),
                "settings_area_developer_mode",
                inset = false,
            ) { info ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
                    Box(Modifier.weight(1f)) { Prompt(name, on) }
                    info?.invoke()
                    Text(options.size.toString(), style = MaterialTheme.typography.labelMedium, color = c.textMuted)
                    Icon(
                        if (on) Icons.Outlined.UnfoldLess else Icons.Outlined.UnfoldMore,
                        contentDescription = null,
                        tint = if (on) c.iconMuted else c.textAccent,
                    )
                }
            }
        }
        content()
    }
}

/** "› Developer mode" and a caret: typed when it appears, then the caret blinks a few times and rests. */
@Composable
private fun Prompt(name: String, on: Boolean) {
    val c = OcTheme.colors
    val still = rememberReducedMotion() || on
    var typed by remember(name, still) { mutableIntStateOf(if (still) name.length else 0) }
    var caret by remember { mutableStateOf(true) }
    LaunchedEffect(name, still) {
        if (still) return@LaunchedEffect
        delay(TYPE_START_MS)
        while (typed < name.length) {
            typed++
            delay(TYPE_MS)
        }
        repeat(BLINKS * 2) {
            delay(BLINK_MS)
            caret = !caret
        }
    }
    val style = OcTheme.mono.code
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = name },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Text("›", style = style, color = c.textAccent)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name.take(typed), style = style, color = if (on) c.textAccent else c.textBase, modifier = Modifier.weight(1f, fill = false))
            if (!on) Box(Modifier.padding(start = 2.dp).size(width = 7.dp, height = 15.dp).alpha(if (caret) 1f else 0f).background(c.textAccent))
        }
    }
}

private const val TYPE_START_MS = 250L
private const val TYPE_MS = 45L
private const val BLINK_MS = 500L
private const val BLINKS = 4
