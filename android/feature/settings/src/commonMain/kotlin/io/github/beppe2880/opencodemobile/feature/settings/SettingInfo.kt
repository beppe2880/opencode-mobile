package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcInfoDialog
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_close
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_about
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
internal fun SettingInfo(title: String, description: String, tag: String) {
    var open by rememberSaveable(tag) { mutableStateOf(false) }
    OcIconButton(
        icon = Icons.Outlined.Info,
        contentDescription = "${stringResource(Res.string.settings_about)}: $title",
        onClick = { open = true },
        modifier = Modifier.testTag("${tag}_info"),
        tint = OcTheme.colors.iconMuted,
        iconSize = 18.dp,
    )
    if (open) OcInfoDialog(title, description, stringResource(UiRes.string.oc_close), { open = false }, "${tag}_info")
}

@Composable
internal fun SettingTitle(title: String, description: String?, tag: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textBase)
        if (description != null) SettingInfo(title, description, tag)
    }
}
