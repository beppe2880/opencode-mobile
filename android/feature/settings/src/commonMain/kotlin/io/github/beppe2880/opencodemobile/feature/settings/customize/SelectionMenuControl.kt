package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionMenuItem
import io.github.beppe2880.opencodemobile.core.domain.atHand
import io.github.beppe2880.opencodemobile.core.domain.onDevice
import io.github.beppe2880.opencodemobile.core.domain.swapped
import io.github.beppe2880.opencodemobile.core.domain.underMore
import io.github.beppe2880.opencodemobile.core.domain.withOneAtHand
import io.github.beppe2880.opencodemobile.core.domain.without
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.selection.LocalSelectionMenu
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_menu_ask
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_menu_dots
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_menu_empty
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_menu_more
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_selection_menu_settings
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_reset
import org.jetbrains.compose.resources.stringResource

/** The actions of the menu over selected text, their order and how the menu looks with them. */
@Composable
internal fun SelectionMenuControl(
    title: String,
    subtitle: String,
    items: List<SelectionMenuItem>,
    /** Shows the actions at once: the page was opened for them. */
    open: Boolean,
    onChange: (List<SelectionMenuItem>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(open) }
    Column {
        OcListRow(
            title = title,
            subtitle = subtitle,
            titleMaxLines = Int.MAX_VALUE,
            subtitleMaxLines = Int.MAX_VALUE,
            modifier = modifier,
            onClick = { expanded = !expanded },
            trailing = { Icon(if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null) },
        )
        val menu = LocalSelectionMenu.current
        if (expanded && menu != null) {
            val apps = menu.apps.map { it.action }
            // Without the three dots every action is in sight: they can always be put before some.
            val chosen = (if (SelectionAction.More in items) items else items + SelectionAction.More).withOneAtHand()
            val shown = chosen.onDevice(menu.actions, apps).withOneAtHand()
            val hidden = menu.actions - SelectionAction.OtherApps + apps - shown.toSet()
            SelectionMenuPreview(
                labels = shown.atHand().map(menu::label),
                more = shown.underMore().map(menu::label),
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm),
            )
            (shown + hidden).forEach { item ->
                key(item.id) {
                    val index = shown.indexOf(item)
                    // The first entry and the three dots under it stay in their order.
                    val fixed = shown.getOrNull(1) == SelectionAction.More
                    OrderedSwitchRow(
                        title = menu.label(item),
                        checked = if (item == SelectionAction.More) null else index >= 0,
                        onCheckedChange = { onChange(if (it) chosen + item else chosen.without(item, apps)) },
                        tag = "settings_selection_menu_${item.id.lowercase()}",
                        subtitle = when (item) {
                            SelectionAction.Ask -> stringResource(Res.string.settings_selection_menu_ask)
                            SelectionAction.More -> stringResource(Res.string.settings_selection_menu_dots)
                            SelectionAction.Settings -> stringResource(Res.string.settings_selection_menu_settings)
                            is AppTextAction -> menu.apps.firstOrNull { it.action == item }?.let { app -> app.appName.takeIf { it != app.label } }
                            else -> null
                        },
                        ordered = index >= 0 && shown.size > 1,
                        onUp = shown.getOrNull(index - 1)?.takeUnless { fixed && index == 1 }?.let { above -> { onChange(chosen.swapped(item, above, apps)) } },
                        onDown = shown.getOrNull(index + 1)?.takeUnless {
                            fixed && index == 0
                        }?.let { below -> { onChange(chosen.swapped(item, below, apps)) } },
                        modifier = if (item == SelectionAction.More) Modifier.background(OcTheme.colors.layer02) else Modifier,
                    )
                }
            }
            if (items != SelectionAction.defaults) {
                OcButton(
                    text = stringResource(Res.string.settings_text_reset),
                    onClick = { onChange(SelectionAction.defaults) },
                    variant = OcButtonVariant.Ghost,
                    modifier = Modifier.padding(horizontal = OcSpacing.sm).testTag("settings_selection_menu_reset"),
                )
            }
        }
    }
}

private val ItemPadding = 12.dp
private val MoreWidth = 40.dp

/** The menu as the system draws it: the [labels] in sight that fit side by side, and under them what opens from the three dots. */
@Composable
internal fun SelectionMenuPreview(labels: List<String>, more: List<String>, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val style = MaterialTheme.typography.labelLarge
    if (labels.isEmpty() && more.isEmpty()) {
        Text(
            stringResource(Res.string.settings_selection_menu_empty),
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
            modifier = modifier.testTag("settings_selection_menu_preview"),
        )
        return
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().testTag("settings_selection_menu_preview"), contentAlignment = Alignment.Center) {
        val room = maxWidth
        val fitting = remember(labels, more, style, density, room) {
            val widths = labels.map { with(density) { measurer.measure(it, style).size.width.toDp() } + ItemPadding * 2 }
            fittingItems(widths.map { it.value }, room.value, MoreWidth.value, always = more.isNotEmpty())
        }
        val under = labels.drop(fitting) + more
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            Row(
                Modifier.background(c.layer02, RoundedCornerShape(OcRadius.lg)).border(1.dp, c.borderBase, RoundedCornerShape(OcRadius.lg)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                labels.take(fitting).forEach {
                    Text(it, style = style, color = c.textBase, maxLines = 1, modifier = Modifier.padding(horizontal = ItemPadding, vertical = 10.dp))
                }
                if (under.isNotEmpty()) {
                    Box(Modifier.size(MoreWidth), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = null, tint = c.iconBase, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (under.isNotEmpty()) {
                Text(
                    stringResource(Res.string.settings_selection_menu_more, under.joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** How many items of these [widths] show in [room], leaving [more] for the three dots when not all do, or [always]. */
internal fun fittingItems(widths: List<Float>, room: Float, more: Float, always: Boolean = false): Int {
    if (!always && widths.sum() <= room) return widths.size
    var used = more
    return widths.takeWhile { width ->
        used += width
        used <= room
    }.size
}
