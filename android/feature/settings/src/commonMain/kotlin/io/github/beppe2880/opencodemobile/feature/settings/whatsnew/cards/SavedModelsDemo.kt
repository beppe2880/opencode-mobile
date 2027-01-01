package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PhoneAndroid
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcModelName
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_title
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.provider_anthropic
import io.github.beppe2880.opencodemobile.feature.settings.resources.provider_google
import io.github.beppe2880.opencodemobile.feature.settings.resources.provider_openai
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_saved_models_saved
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_saved_models_updated
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/** The model list opens with the saved models; the server's answer then adds one in its place. */
@Composable
internal fun SavedModelsDemo(active: Boolean) {
    var updated by remember { mutableStateOf(true) }
    DemoLoop(active, finalFrame = { updated = true }) {
        updated = false
        delay(2200)
        updated = true
        delay(2800)
    }
    val c = OcTheme.colors
    Column(Modifier.fillMaxSize().background(c.bgBase).padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)) {
        Text(stringResource(UiRes.string.oc_models_title), style = MaterialTheme.typography.titleSmall, color = c.textBase)
        Row(
            Modifier.padding(top = OcSpacing.xxs, bottom = OcSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            Icon(
                if (updated) Icons.Outlined.Check else Icons.Outlined.PhoneAndroid,
                contentDescription = null,
                tint = if (updated) c.textAccent else c.iconMuted,
                modifier = Modifier.size(14.dp),
            )
            Text(
                stringResource(if (updated) Res.string.tips_saved_models_updated else Res.string.tips_saved_models_saved),
                style = MaterialTheme.typography.labelSmall,
                color = if (updated) c.textAccent else c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SavedModelRow(Res.drawable.provider_anthropic, "Opus 5.5", "claude-opus-5-5")
        AnimatedVisibility(updated, enter = expandVertically() + fadeIn()) {
            SavedModelRow(Res.drawable.provider_google, "Gemini 3 Pro", "gemini-3-pro")
        }
        SavedModelRow(Res.drawable.provider_openai, "GPT-5.2", "gpt-5.2")
    }
}

@Composable
private fun SavedModelRow(mark: DrawableResource, name: String, id: String) {
    val c = OcTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(vertical = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(painterResource(mark), contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            OcModelName(name = name, variant = null)
            Text(id, style = OcTheme.mono.codeSmall, color = c.textFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
