package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_about
import org.jetbrains.compose.resources.stringResource

private val LocalExpandedInfo = compositionLocalOf<MutableState<String?>?> { null }

@Composable
internal fun SettingsInfoScope(page: Any?, content: @Composable () -> Unit) {
    val expanded = rememberSaveable(page) { mutableStateOf<String?>(null) }
    CompositionLocalProvider(LocalExpandedInfo provides expanded, content = content)
}

@Composable
internal fun SettingInfo(
    title: String,
    description: String?,
    tag: String,
    inset: Boolean = true,
    content: @Composable (button: (@Composable () -> Unit)?) -> Unit,
) {
    // Standalone examples in Tips do not have a settings page.
    var expanded by LocalExpandedInfo.current ?: rememberSaveable { mutableStateOf<String?>(null) }
    val open = expanded == tag
    val button: @Composable () -> Unit = {
        OcIconButton(
            icon = Icons.Outlined.Info,
            contentDescription = "${stringResource(Res.string.settings_about)}: $title",
            onClick = { expanded = if (open) null else tag },
            modifier = Modifier.testTag("${tag}_info").semantics {
                if (open) collapse { expanded = null; true } else expand { expanded = tag; true }
            },
            tint = if (open) OcTheme.colors.textAccent else OcTheme.colors.iconMuted,
            iconSize = 18.dp,
        )
    }
    Column {
        content(if (description == null) null else button)
        if (description != null) {
            AnimatedVisibility(visible = open, enter = OcTheme.motion.expand(Alignment.Top), exit = OcTheme.motion.collapse(Alignment.Top)) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = OcTheme.colors.textMuted,
                    modifier = Modifier.padding(horizontal = if (inset) OcSpacing.lg else 0.dp)
                        .padding(bottom = OcSpacing.sm).testTag("${tag}_details"),
                )
            }
        }
    }
}

@Composable
internal fun SettingTitle(title: String, description: String?, tag: String) {
    SettingInfo(title, description, tag, inset = false) { button ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textBase)
            button?.invoke()
        }
    }
}
