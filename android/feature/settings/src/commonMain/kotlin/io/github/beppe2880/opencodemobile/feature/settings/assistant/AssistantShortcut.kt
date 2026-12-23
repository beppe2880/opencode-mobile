package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_shortcut
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_shortcut_hide
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** "Personalize with your AI" above the session list, beside What's New; its X hides it for good, Settings keeps an entry. */
@Composable
fun AssistantShortcutRoute(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val settings = koinInject<SettingsRepository>()
    val current by settings.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    if (current.assistantButton) {
        AssistantShortcut(onOpen, onHide = { scope.launch { settings.update { it.copy(assistantButton = false) } } }, modifier)
    }
}

@Composable
private fun AssistantShortcut(onOpen: () -> Unit, onHide: () -> Unit, modifier: Modifier) {
    val c = OcTheme.colors
    Surface(modifier, shape = RoundedCornerShape(OcRadius.md), color = c.bgBase, contentColor = c.textBase, border = BorderStroke(1.dp, c.borderBase)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onOpen)
                    .heightIn(min = 36.dp)
                    .padding(start = 10.dp, end = OcSpacing.xs)
                    .testTag("sessions_assistant_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(16.dp))
                Text(
                    stringResource(Res.string.assistant_shortcut),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Box(
                Modifier.clickable(role = Role.Button, onClick = onHide).size(36.dp).testTag("sessions_assistant_hide"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.assistant_shortcut_hide),
                    tint = c.iconMuted,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
