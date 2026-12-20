package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.ServerProfile
import io.github.beppe2880.opencodemobile.core.ui.components.OcPasswordField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextField
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_cancel
import io.github.beppe2880.opencodemobile.core.ui.text.UiText
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_client_id
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_client_secret
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_remove
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_saved
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_save
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/**
 * Sets, replaces or removes the Cloudflare Access service token of a saved server. A saved token is
 * never shown again: the fields start empty, and the server checks a new one before it is kept.
 */
@Composable
internal fun ServerAccessDialog(
    server: ServerProfile,
    saving: Boolean,
    error: UiText?,
    onSave: (clientId: String, clientSecret: String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = OcTheme.colors
    var clientId by rememberSaveable(server.id) { mutableStateOf("") }
    var clientSecret by rememberSaveable(server.id) { mutableStateOf("") }
    val valid = clientId.isNotBlank() && clientSecret.isNotBlank() && !saving
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.exposeTestTags().testTag("settings_access_dialog"),
        containerColor = c.bgBase,
        titleContentColor = c.textBase,
        shape = RoundedCornerShape(OcRadius.xl),
        title = { Text(stringResource(Res.string.settings_access_title), style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                Text(stringResource(Res.string.settings_access_message, server.name), color = c.textMuted, style = MaterialTheme.typography.bodyMedium)
                if (server.usesCloudflareAccess) {
                    Text(
                        stringResource(Res.string.settings_access_saved),
                        color = c.textBase,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("settings_access_saved"),
                    )
                }
                OcTextField(
                    value = clientId,
                    onValueChange = { clientId = it.trim() },
                    label = stringResource(Res.string.settings_access_client_id),
                    mono = true,
                    enabled = !saving,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.testTag("settings_access_client_id"),
                )
                OcPasswordField(
                    value = clientSecret,
                    onValueChange = { clientSecret = it.trim() },
                    label = stringResource(Res.string.settings_access_client_secret),
                    modifier = Modifier.testTag("settings_access_client_secret"),
                )
                if (saving) OcSpinner()
                if (error != null) {
                    Text(
                        error.resolve(),
                        color = c.danger.fg,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("settings_access_error"),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(clientId, clientSecret) }, enabled = valid, modifier = Modifier.testTag("settings_access_save")) {
                Text(stringResource(Res.string.settings_save), color = if (valid) c.textAccent else c.textFaint)
            }
        },
        dismissButton = {
            if (server.usesCloudflareAccess) {
                TextButton(onClick = onRemove, enabled = !saving, modifier = Modifier.testTag("settings_access_remove")) {
                    Text(stringResource(Res.string.settings_access_remove), color = c.danger.fg)
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("settings_access_cancel")) {
                Text(stringResource(UiRes.string.oc_cancel), color = c.textMuted)
            }
        },
    )
}
