package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegmentedControl
import io.github.beppe2880.opencodemobile.core.ui.components.PartPreview
import io.github.beppe2880.opencodemobile.core.ui.text.label
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.isDark
import io.github.beppe2880.opencodemobile.core.ui.theme.ocText
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreview
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.area
import io.github.beppe2880.opencodemobile.feature.settings.customize.group
import io.github.beppe2880.opencodemobile.feature.settings.customize.options
import io.github.beppe2880.opencodemobile.feature.settings.customize.shownWith
import io.github.beppe2880.opencodemobile.feature.settings.customize.titleRes
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_accept_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_after
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_before
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_change_values
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_changes
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discard_conflict
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discard_invalid
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discard_protected
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discard_unavailable
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discard_unchanged
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discard_unknown
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_discarded
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_needed_by
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_no_changes
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_preview
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_reject_all
import io.github.beppe2880.opencodemobile.feature.settings.text
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/*
 * The review of a proposal: what it does, a live preview and every change to accept or reject.
 * It only knows [SettingsProposal], not who made it.
 */

internal fun LazyListScope.review(stage: AssistantStage.Review, state: AssistantState, onEvent: (AssistantEvent) -> Unit, preview: AreaPreviewContent) {
    val proposal = stage.proposal
    item(key = "summary") {
        Text(
            proposal.summary.ifBlank { stringResource(Res.string.assistant_no_changes) },
            style = MaterialTheme.typography.bodyMedium,
            color = OcTheme.colors.textBase,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("assistant_summary"),
        )
    }
    if (proposal.changes.isNotEmpty()) {
        stage.focus?.let { focus ->
            item(key = "preview") { ProposalPreview(focus, state.settings, proposal.applyTo(state.settings), preview, state.updateTarget) }
        }
        item(key = "changes") {
            ProposedChanges(
                proposal = proposal,
                settings = state.settings,
                focus = stage.focus,
                onFocus = { onEvent(AssistantEvent.Focus(it)) },
                onAccept = { option, accepted -> onEvent(AssistantEvent.Accept(option, accepted)) },
                onAcceptAll = { onEvent(AssistantEvent.AcceptAll(it)) },
                animate = !state.fromChat,
            )
        }
    }
    if (proposal.discarded.isNotEmpty()) item(key = "discarded") { DiscardedChanges(proposal.discarded) }
}

/** The screen the [focus] change is about, drawn by its real components with the settings [before] and [after] the accepted changes. */
@Composable
internal fun ProposalPreview(
    focus: SettingOption,
    before: AppSettings,
    after: AppSettings,
    content: AreaPreviewContent,
    updateTarget: UpdateTarget,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    // Not saved: a new proposal starts from its result.
    var showAfter by remember { mutableStateOf(true) }
    val settings = if (showAfter) after else before
    OcCard(modifier.testTag("assistant_preview")) {
        Row(
            Modifier.fillMaxWidth().padding(start = OcSpacing.lg, end = OcSpacing.sm, top = OcSpacing.sm, bottom = OcSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            Text(focus.area.label(), style = MaterialTheme.typography.labelMedium, color = c.textMuted, modifier = Modifier.weight(1f))
            OcSegmentedControl(
                segments = listOf(
                    OcSegment(false, stringResource(Res.string.assistant_before), "assistant_preview_before"),
                    OcSegment(true, stringResource(Res.string.assistant_after), "assistant_preview_after"),
                ),
                selected = showAfter,
                onSelect = { showAfter = it },
                modifier = Modifier.width(180.dp),
            )
        }
        OcDivider()
        SettingsPreviewPane(focus, settings, content, updateTarget, Modifier.fillMaxWidth().height(PreviewHeight))
    }
}

/**
 * The screen [focus] is about with [settings], scrolled to the part it changes. In its own theme:
 * the colors and the text sizes are part of what changes. Its scrolling stays inside.
 */
@Composable
internal fun SettingsPreviewPane(
    focus: SettingOption,
    settings: AppSettings,
    content: AreaPreviewContent,
    updateTarget: UpdateTarget,
    modifier: Modifier = Modifier,
    /** For a card in a chat: nothing moves by itself. */
    still: Boolean = false,
) {
    val area = focus.area
    val part = SettingsPart.of(area).filter { focus in it.options }.let { parts -> parts.firstOrNull { it.shownWith(settings) } ?: parts.firstOrNull() }
    OcTheme(darkTheme = settings.theme.isDark(), openCodeTheme = settings.openCodeTheme, text = settings.ocText()) {
        val description = stringResource(Res.string.assistant_preview)
        Box(
            modifier
                .clipToBounds()
                .background(OcTheme.colors.bgBase)
                .clearAndSetSemantics { contentDescription = description }
                .then(KeepScrollInside),
        ) {
            key(area) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = OcSpacing.sm)) {
                    val preview = PartPreview(settings, marks = false, selected = part, still = still, pencil = false)
                    AreaPreview(area, preview, content, updateTarget = updateTarget)
                }
            }
        }
    }
}

/** The preview scrolls to its selected part; the page or chat around it stays where it is. */
private object KeepScrollInside : ModifierNodeElement<KeepScrollInsideNode>() {
    override fun create() = KeepScrollInsideNode()
    override fun update(node: KeepScrollInsideNode) = Unit
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 0
}

private class KeepScrollInsideNode :
    Modifier.Node(),
    BringIntoViewModifierNode {
    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) = Unit
}

private val PreviewHeight = 240.dp

@Composable
internal fun ProposedChanges(
    proposal: SettingsProposal,
    settings: AppSettings,
    focus: SettingOption?,
    onFocus: (SettingOption) -> Unit,
    onAccept: (SettingOption, Boolean) -> Unit,
    onAcceptAll: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** The rows enter one after the other; not when a chat already showed them. */
    animate: Boolean = true,
) {
    val c = OcTheme.colors
    val count = proposal.changes.size
    val all = proposal.changes.all { it.accepted }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pluralStringResource(Res.plurals.assistant_changes, count, count),
                style = MaterialTheme.typography.labelMedium,
                color = c.textMuted,
                modifier = Modifier.weight(1f).padding(start = OcSpacing.xs).semantics { heading() },
            )
            if (count > 1) {
                OcButton(
                    text = stringResource(if (all) Res.string.assistant_reject_all else Res.string.assistant_accept_all),
                    onClick = { onAcceptAll(!all) },
                    variant = OcButtonVariant.Ghost,
                    compact = true,
                    modifier = Modifier.testTag("assistant_all_button"),
                )
            }
        }
        OcCard {
            val shown = rememberReveal(proposal.changes.size, animate)
            proposal.changes.forEachIndexed { i, change ->
                key(change.option) {
                    Revealed(i < shown, animate) {
                        if (i > 0) OcDivider()
                        ChangeRow(change, settings, focused = change.option == focus, { onFocus(change.option) }) { onAccept(change.option, it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangeRow(change: ProposedChange, settings: AppSettings, focused: Boolean, onFocus: () -> Unit, onAccept: (Boolean) -> Unit) {
    val c = OcTheme.colors
    val access = change.option.editable ?: return
    val title = stringResource(change.option.titleRes)
    val from = access.label(access.read(settings)).map { it.text() }.joinToString(", ")
    val to = access.label(change.value).map { it.text() }.joinToString(", ")
    val values = stringResource(Res.string.assistant_change_values, from, to)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (focused) c.layer01 else c.bgBase)
            .clickable(onClick = onFocus)
            .semantics { selected = focused }
            .padding(start = OcSpacing.lg, end = OcSpacing.xs, top = OcSpacing.md, bottom = OcSpacing.md)
            .testTag("assistant_change_${change.option.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).alpha(if (change.accepted) 1f else 0.55f), verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
            Column {
                // Some names only say enough under their section: "Chat" is a text size.
                val place = listOfNotNull(change.option.area.label(), change.option.group.title?.let { stringResource(it) }).distinct()
                Text(place.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = c.textFaint)
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = c.textBase)
            }
            FlowRow(
                modifier = Modifier.clearAndSetSemantics { contentDescription = values },
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(from, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(14.dp))
                Text(
                    to,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = c.textAccent,
                    textDecoration = if (change.accepted) null else TextDecoration.LineThrough,
                )
            }
            val why = change.reason ?: change.neededBy?.let { stringResource(Res.string.assistant_needed_by, stringResource(it.titleRes)) }
            if (!why.isNullOrBlank()) Text(why, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        Checkbox(
            checked = change.accepted,
            onCheckedChange = onAccept,
            colors = CheckboxDefaults.colors(checkedColor = c.bgAccent, checkmarkColor = c.onAccent, uncheckedColor = c.borderStrong),
            modifier = Modifier.size(48.dp).semantics { contentDescription = title }.testTag("assistant_accept_${change.option.name.lowercase()}"),
        )
    }
}

/** What the model proposed and the app left out, folded: it says why without getting in the way. */
@Composable
internal fun DiscardedChanges(discarded: List<DiscardedChange>, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    OcCard(modifier.testTag("assistant_discarded")) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.heightIn(min = 48.dp).padding(horizontal = OcSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                pluralStringResource(Res.plurals.assistant_discarded, discarded.size, discarded.size),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.weight(1f),
            )
            val arrow = if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore
            Icon(arrow, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(18.dp))
        }
        if (open) {
            discarded.forEach { change ->
                OcDivider()
                Column(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm)) {
                    Text(change.option?.let { stringResource(it.titleRes) } ?: change.setting, style = MaterialTheme.typography.bodyMedium, color = c.textBase)
                    Text(change.explanation(), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                }
            }
        }
    }
}

@Composable
private fun DiscardedChange.explanation(): String = when (reason) {
    DiscardReason.Unknown -> stringResource(Res.string.assistant_discard_unknown)
    DiscardReason.Protected -> stringResource(Res.string.assistant_discard_protected)
    DiscardReason.Unavailable -> stringResource(Res.string.assistant_discard_unavailable)
    DiscardReason.InvalidValue -> stringResource(Res.string.assistant_discard_invalid, value)
    DiscardReason.Unchanged -> stringResource(Res.string.assistant_discard_unchanged)
    DiscardReason.Conflict -> stringResource(Res.string.assistant_discard_conflict)
}
