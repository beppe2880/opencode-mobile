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
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_access_blocked_message
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_access_blocked_title
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_access_enter_token
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_sign_in_again
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_sign_in_expired_message
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_sign_in_expired_title
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.jetbrains.compose.resources.stringResource

/**
 * The server rejected the saved pairing token or password: says so and offers to sign in again,
 * the way out of this state. Only for a rejected sign-in, never for an offline server. With
 * [accessBlocked] it is Cloudflare Access that refused the request: the way out is its service token.
 */
@Composable
fun OcSignInExpired(onSignInAgain: () -> Unit, modifier: Modifier = Modifier, accessBlocked: Boolean = false) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.lg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.danger.bg)
            .border(1.dp, c.danger.border, shape)
            .padding(OcSpacing.md)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("sign_in_expired"),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Row(
            modifier = Modifier.semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        ) {
            Icon(Icons.Outlined.LockOpen, contentDescription = null, tint = c.danger.fg, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
                Text(
                    stringResource(if (accessBlocked) Res.string.oc_access_blocked_title else Res.string.oc_sign_in_expired_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textBase,
                )
                Text(
                    stringResource(if (accessBlocked) Res.string.oc_access_blocked_message else Res.string.oc_sign_in_expired_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
        }
        OcButton(
            text = stringResource(if (accessBlocked) Res.string.oc_access_enter_token else Res.string.oc_sign_in_again),
            onClick = onSignInAgain,
            leadingIcon = Icons.Outlined.Key,
            compact = true,
            modifier = Modifier.align(Alignment.End).testTag("sign_in_again"),
        )
    }
}

@PreviewLightDark
@Composable
private fun OcSignInExpiredPreview() {
    OcTheme(darkTheme = androidx.compose.foundation.isSystemInDarkTheme()) {
        OcSignInExpired(onSignInAgain = {}, modifier = Modifier.padding(OcSpacing.gutter))
    }
}
