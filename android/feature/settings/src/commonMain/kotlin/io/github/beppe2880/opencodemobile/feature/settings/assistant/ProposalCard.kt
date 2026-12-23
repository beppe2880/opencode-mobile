package io.github.beppe2880.opencodemobile.feature.settings.assistant

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcDivider
import io.github.beppe2880.opencodemobile.core.ui.components.OcThumbnail
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberScreenCapabilities
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.customize.AreaPreviewContent
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.customize.titleRes
import io.github.beppe2880.opencodemobile.feature.settings.notificationsSupported
import io.github.beppe2880.opencodemobile.feature.settings.rememberNotificationAccess
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_applied
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_apply
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_card_applied
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_card_invalid
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_card_preparing
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_card_review
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_card_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_no_changes
import io.github.beppe2880.opencodemobile.feature.settings.resources.assistant_undo
import io.github.beppe2880.opencodemobile.feature.settings.text
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * The block an agent answers with ([SETTINGS_FENCE]), as a card in the chat that builds itself
 * while the agent writes: each change enters once it is complete, and the miniature above takes
 * its effect. It is checked like any answer and changes nothing until the user applies it here or
 * in the review ([onReview]); then it shows what changed, with Undo.
 */
@Composable
fun SettingsProposalCard(
    source: String,
    closed: Boolean,
    preview: AreaPreviewContent,
    onReview: (source: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val applied = koinInject<AppliedProposals>()
    val settings by koinInject<SettingsRepository>().settings.collectAsStateWithLifecycle()
    val record = applied.applied.collectAsStateWithLifecycle().value[source]
    val updateTarget = koinInject<AppInfo>().updateTarget
    val screen = rememberScreenCapabilities()
    val notifications = rememberNotificationAccess { }
    val scope = rememberCoroutineScope()
    val before = record?.before ?: settings
    val draft = remember(source, closed) { if (closed) parseDraft(source) else parsePartialDraft(source) }
    val proposal = remember(draft, before, screen) {
        draft?.validated(before, SettingsDevice(screen, notificationsSupported, notifications.allowed(), updateTarget.updatedByStore))
    }
    val order = remember(draft) { draft?.changes.orEmpty().map { it.setting } }
    val changes = proposal?.changes.orEmpty()
        .filter { record == null || it.option in record.options }
        // As they were written, so new ones enter at the end; those the app added go before what needs them.
        .sortedBy { change -> order.indexOf((change.neededBy?.takeIf { change.reason == null } ?: change.option).name) }
    val stage = when {
        !closed -> CardStage.Building
        draft == null -> CardStage.Invalid
        record != null -> CardStage.Applied
        changes.isNotEmpty() -> CardStage.Ready
        proposal?.discarded.orEmpty().any { it.reason == DiscardReason.Unchanged } -> CardStage.Set
        else -> CardStage.Nothing
    }
    ProposalCard(
        stage = stage,
        changes = changes,
        already = if (stage == CardStage.Set) proposal?.discarded.orEmpty().filter {
            it.reason == DiscardReason.Unchanged
        }.mapNotNull { it.option } else emptyList(),
        before = before,
        preview = preview,
        updateTarget = updateTarget,
        onApply = { proposal?.let { scope.launch { applied.apply(it, source) } } },
        onUndo = { record?.let { scope.launch { applied.undo(it) } } },
        onReview = { onReview(source) },
        modifier = modifier,
    )
}

private enum class CardStage {
    /** The agent is still writing. */
    Building,
    Ready,

    /** Applied in this run of the app: what changed, and Undo. */
    Applied,

    /** The settings already are what it proposes, for example applied before the app restarted. */
    Set,
    Nothing,
    Invalid,
}

@Composable
private fun ProposalCard(
    stage: CardStage,
    changes: List<ProposedChange>,
    already: List<SettingOption>,
    before: AppSettings,
    preview: AreaPreviewContent,
    updateTarget: UpdateTarget,
    onApply: () -> Unit,
    onUndo: () -> Unit,
    onReview: () -> Unit,
    modifier: Modifier,
) {
    val c = OcTheme.colors
    // A card seen while it was written plays to its end, however fast the agent is; one from the history is just there.
    val live = remember { stage == CardStage.Building }
    val shown = rememberReveal(changes.size, animate = live)
    val building = stage == CardStage.Building || shown < changes.size
    val done = stage == CardStage.Applied || stage == CardStage.Set
    OcCard(
        modifier.fillMaxWidth().padding(vertical = OcSpacing.xs).testTag("settings_proposal_card"),
        borderColor = if (done) c.success.border else if (building) c.info.border else c.borderBase,
    ) {
        Header(stage, building, changes.size)
        BuildingLine(building)
        val visible = changes.take(shown)
        val focus = visible.lastOrNull()?.option
        if (focus != null && !done) {
            val after = SettingsProposal("", visible).applyTo(before)
            OcThumbnail(PREVIEW_SCALE, Modifier.fillMaxWidth().height(PreviewHeight)) {
                SettingsPreviewPane(focus, after, preview, updateTarget, Modifier.fillMaxSize(), still = true)
            }
        }
        Column(Modifier.animateContentSize()) {
            changes.forEachIndexed { i, change ->
                key(change.option) {
                    Revealed(i < shown, animate = live) {
                        OcDivider()
                        ChangeLine(change, before, pop = live)
                    }
                }
            }
            already.forEach { option ->
                OcDivider()
                val access = option.editable ?: return@forEach
                Line(stringResource(option.titleRes), null, access.label(access.read(before)).map { it.text() }.joinToString(", "))
            }
        }
        if (building) return@OcCard
        when (stage) {
            CardStage.Ready -> {
                OcDivider()
                Column(Modifier.padding(OcSpacing.md), verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                    OcButton(
                        text = pluralStringResource(Res.plurals.assistant_apply, changes.size, changes.size),
                        onClick = onApply,
                        modifier = Modifier.fillMaxWidth().testTag("settings_proposal_apply"),
                    )
                    OcButton(
                        text = stringResource(Res.string.assistant_card_review),
                        onClick = onReview,
                        variant = OcButtonVariant.Secondary,
                        modifier = Modifier.fillMaxWidth().testTag("settings_proposal_review"),
                    )
                }
            }
            CardStage.Applied -> {
                OcDivider()
                OcButton(
                    text = stringResource(Res.string.assistant_undo),
                    onClick = onUndo,
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                    modifier = Modifier.fillMaxWidth().padding(OcSpacing.md).testTag("settings_proposal_undo"),
                )
            }
            CardStage.Nothing, CardStage.Invalid -> Text(
                stringResource(if (stage == CardStage.Invalid) Res.string.assistant_card_invalid else Res.string.assistant_no_changes),
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(start = OcSpacing.md, end = OcSpacing.md, bottom = OcSpacing.md),
            )
            CardStage.Building, CardStage.Set -> Unit
        }
    }
}

private const val PREVIEW_SCALE = 0.72f
private val PreviewHeight = 150.dp

@Composable
private fun Header(stage: CardStage, building: Boolean, count: Int) {
    val c = OcTheme.colors
    val title = when {
        building -> stringResource(Res.string.assistant_card_preparing)
        stage == CardStage.Applied -> pluralStringResource(Res.plurals.assistant_applied, count, count)
        stage == CardStage.Set -> stringResource(Res.string.assistant_card_applied)
        else -> stringResource(Res.string.assistant_card_title)
    }
    val done = stage == CardStage.Applied || stage == CardStage.Set
    Row(
        Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        Icon(
            if (done) Icons.Outlined.CheckCircle else Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = if (done) c.success.fg else c.textAccent,
            modifier = Modifier.size(18.dp),
        )
        AnimatedContent(title, label = "proposal_title") { Text(it, style = MaterialTheme.typography.titleSmall, color = c.textBase) }
    }
}

/** A light running along the top of the card while it is built; still with reduced motion. */
@Composable
private fun BuildingLine(building: Boolean) {
    val accent = OcTheme.colors.textAccent
    val track = OcTheme.colors.borderMuted
    val still = rememberReducedMotion()
    val position = remember { Animatable(0f) }
    LaunchedEffect(building, still) {
        if (building && !still) position.animateTo(1f, infiniteRepeatable(tween(1_100, easing = LinearEasing))) else position.snapTo(0f)
    }
    Box(
        Modifier.fillMaxWidth().height(2.dp).drawBehind {
            drawRect(track)
            if (!building) return@drawBehind
            val width = size.width * 0.4f
            val x = if (still) 0f else (size.width + width) * position.value - width
            drawRect(
                Brush.horizontalGradient(listOf(Color.Transparent, accent, Color.Transparent), startX = x, endX = x + width),
                topLeft = Offset(x, 0f),
                size = Size(width, size.height),
            )
        },
    )
}

/** How many of [count] rows to show: one more at a time with [animate], unless motion is reduced. */
@Composable
internal fun rememberReveal(count: Int, animate: Boolean): Int {
    val still = rememberReducedMotion()
    var shown by remember { mutableIntStateOf(if (animate) 0 else count) }
    if (!animate || still) return count
    LaunchedEffect(count) {
        while (shown < count) {
            delay(REVEAL_MS)
            shown++
        }
    }
    return minOf(shown, count)
}

private const val REVEAL_MS = 320L

@Composable
internal fun Revealed(visible: Boolean, animate: Boolean = true, content: @Composable () -> Unit) {
    if (!animate) {
        if (visible) Column { content() }
        return
    }
    AnimatedVisibility(visible, enter = expandVertically(tween(260)) + fadeIn(tween(260))) { Column { content() } }
}

@Composable
internal fun ChangeLine(change: ProposedChange, before: AppSettings, pop: Boolean = false) {
    val access = change.option.editable ?: return
    Line(
        stringResource(change.option.titleRes),
        access.label(access.read(before)).map { it.text() }.joinToString(", "),
        access.label(change.value).map { it.text() }.joinToString(", "),
        pop,
    )
}

/** A setting with its new value, and the one before when it is known; with [pop] the new one lands with a bounce. */
@Composable
private fun Line(title: String, from: String?, to: String, pop: Boolean = false) {
    val c = OcTheme.colors
    val style = MaterialTheme.typography.bodySmall
    val still = rememberReducedMotion()
    val scale = remember { Animatable(if (pop && !still) 0.4f else 1f) }
    LaunchedEffect(Unit) { scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Text(title, style = style, color = c.textBase, modifier = Modifier.weight(1f))
        if (from != null) {
            Text(from, style = style, color = c.textMuted)
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(12.dp))
        }
        Text(to, style = style, fontWeight = FontWeight.Medium, color = c.textAccent, modifier = Modifier.scale(scale.value))
    }
}
