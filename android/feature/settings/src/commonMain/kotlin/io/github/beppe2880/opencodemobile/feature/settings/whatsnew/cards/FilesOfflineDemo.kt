package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_browse_files
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_files_offline_banner
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTopBar
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** Browse files without a connection: the saved root listing under an offline label, then a saved subfolder. */
@Composable
internal fun FilesOfflineDemo(active: Boolean) {
    // 0: online at the root, 1: offline at the root, 2: offline in src.
    var frame by remember { mutableIntStateOf(0) }
    DemoLoop(active, finalFrame = { frame = 2 }) {
        frame = 0
        delay(1800)
        frame = 1
        delay(2000)
        frame = 2
        delay(2400)
    }
    Column(Modifier.fillMaxWidth()) {
        DemoTopBar(title = stringResource(UiRes.string.oc_browse_files), subtitle = if (frame < 2) "shop" else "shop/src")
        if (frame > 0) {
            Text(
                stringResource(Res.string.tips_files_offline_banner),
                Modifier.fillMaxWidth().background(OcTheme.colors.warning.bg).padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
                style = MaterialTheme.typography.bodySmall,
                color = OcTheme.colors.textBase,
            )
        }
        if (frame < 2) {
            DemoFileRow(Icons.Outlined.Folder, "src", folder = true)
            DemoFileRow(Icons.Outlined.Folder, "tests", folder = true)
            DemoFileRow(Icons.AutoMirrored.Outlined.Article, "README.md")
        } else {
            DemoFileRow(Icons.Outlined.Code, "Cart.kt")
            DemoFileRow(Icons.Outlined.Code, "Checkout.kt")
            DemoFileRow(Icons.Outlined.Code, "Coupon.kt")
        }
    }
}

@Composable
private fun DemoFileRow(icon: ImageVector, name: String, folder: Boolean = false) {
    val c = OcTheme.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.md), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = if (folder) c.iconBase else c.iconMuted)
        Text(name, Modifier.weight(1f).padding(horizontal = OcSpacing.md), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
        if (folder) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = c.iconMuted)
    }
    OcDivider()
}
