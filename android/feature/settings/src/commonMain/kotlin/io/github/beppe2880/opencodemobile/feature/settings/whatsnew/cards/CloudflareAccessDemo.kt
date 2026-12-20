package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_access_blocked_title
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_client_id
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_client_secret
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_access_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_cloudflare_access_connected
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

private enum class AccessStep { Blocked, Token, Connected }

/** A server behind Cloudflare Access: blocked at first, then the service token is added and it connects. */
@Composable
internal fun CloudflareAccessDemo(active: Boolean) {
    val c = OcTheme.colors
    var step by remember { mutableStateOf(AccessStep.Connected) }
    DemoLoop(active, finalFrame = { step = AccessStep.Connected }) {
        step = AccessStep.Blocked
        delay(2200)
        step = AccessStep.Token
        delay(2000)
        step = AccessStep.Connected
        delay(2600)
    }
    Box(Modifier.fillMaxSize().background(c.bgDeep).padding(OcSpacing.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
            DemoField(null, "https://opencode.example.com")
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(c.layer01, RoundedCornerShape(OcRadius.lg))
                    .padding(OcSpacing.md),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(18.dp))
                    Text(stringResource(Res.string.settings_access_title), style = MaterialTheme.typography.titleSmall, color = c.textBase)
                }
                AnimatedVisibility(step != AccessStep.Blocked) {
                    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                        DemoField(stringResource(Res.string.settings_access_client_id), "4f2a…e1.access")
                        DemoField(stringResource(Res.string.settings_access_client_secret), "••••••••••••••••")
                    }
                }
            }
            when (step) {
                AccessStep.Blocked -> DemoStatus(Icons.Outlined.ErrorOutline, stringResource(UiRes.string.oc_access_blocked_title), c.danger.fg)
                AccessStep.Token -> Unit
                AccessStep.Connected -> DemoStatus(Icons.Outlined.CheckCircle, stringResource(Res.string.tips_cloudflare_access_connected), c.success.fg)
            }
        }
    }
}

@Composable
private fun DemoField(label: String?, value: String) {
    val c = OcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
        if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        Text(
            value,
            style = OcTheme.mono.code,
            color = c.textBase,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.md))
                .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
        )
    }
}

@Composable
private fun DemoStatus(icon: ImageVector, text: String, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}
