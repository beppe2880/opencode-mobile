package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_git_status_deleted
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_n_git_status_new
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** Browse files with Git's marks: a dot on a folder with changes, then the changed, new and deleted files inside it. */
@Composable
internal fun GitStatusDemo(active: Boolean) {
    var inside by remember { mutableIntStateOf(0) }
    DemoLoop(active, finalFrame = { inside = 1 }) {
        inside = 0
        delay(2000)
        inside = 1
        delay(2600)
    }
    val newFile = stringResource(Res.string.tips_n_git_status_new)
    val deleted = stringResource(Res.string.tips_n_git_status_deleted)
    Column(Modifier.fillMaxWidth()) {
        DemoTopBar(title = stringResource(UiRes.string.oc_browse_files), subtitle = if (inside == 0) "shop" else "shop/src")
        if (inside == 0) {
            DemoGitRow(Icons.Outlined.Folder, "src", folderDot = true)
            DemoGitRow(Icons.AutoMirrored.Outlined.Article, "README.md", stats = 3 to 1)
        } else {
            DemoGitRow(Icons.Outlined.Code, "Cart.kt", stats = 12 to 4)
            DemoGitRow(Icons.Outlined.Code, "Coupon.kt", stats = 18 to 0, label = newFile)
            DemoGitRow(Icons.Outlined.Code, "Legacy.kt", stats = 0 to 40, label = deleted, struck = true)
        }
    }
}

@Composable
internal fun DemoGitRow(
    icon: ImageVector,
    name: String,
    stats: Pair<Int, Int>? = null,
    label: String? = null,
    folderDot: Boolean = false,
    struck: Boolean = false,
) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(icon, contentDescription = null, tint = if (folderDot) c.iconBase else c.iconMuted)
        Text(
            name,
            Modifier.weight(1f).padding(start = OcSpacing.xs),
            style = MaterialTheme.typography.bodyMedium.copy(textDecoration = if (struck) TextDecoration.LineThrough else null),
            color = if (struck) c.textFaint else c.textBase,
        )
        label?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = c.textFaint) }
        stats?.let { (added, removed) ->
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = c.success.fg)) { append("+$added") }
                    append(" ")
                    withStyle(SpanStyle(color = c.danger.fg)) { append("−$removed") }
                },
                style = OcTheme.mono.codeSmall,
            )
        }
        if (folderDot) {
            Box(Modifier.size(8.dp).background(c.warning.fg, CircleShape))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted)
        }
    }
    OcDivider()
}
