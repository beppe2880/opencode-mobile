package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcModelName
import io.github.beppe2880.opencodemobile.core.ui.components.OcSearchField
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.provider_anthropic
import io.github.beppe2880.opencodemobile.feature.settings.resources.provider_google
import io.github.beppe2880.opencodemobile.feature.settings.resources.provider_openai
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_all
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_default
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_favorites
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_reasoning
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_recent
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_results
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_search
import io.github.beppe2880.opencodemobile.feature.settings.resources.tips_picker_sheet_title
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoTargets
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private class PickerModel(val key: String, val provider: String, val name: String, val id: String)

private val opusModel = PickerModel("opus", "Anthropic", "Opus 5.5", "claude-opus-5-5")
private val haikuModel = PickerModel("haiku", "Anthropic", "Haiku 5.5", "claude-haiku-5-5")
private val gptModel = PickerModel("gpt", "OpenAI", "GPT-5.2", "gpt-5.2")
private val geminiModel = PickerModel("gemini", "Google", "Gemini 3 Pro", "gemini-3-pro")
private val pickerModels = listOf(opusModel, haikuModel, gptModel, geminiModel)

/** The provider chips, with the number of models each offers, as the picker labels them. */
private val pickerProviders = listOf("Anthropic", "Google", "OpenAI").map { provider ->
    "$provider · ${pickerModels.count { it.provider == provider }}"
}
private val pickerVariants = listOf("low", "medium", "high")
private const val PICKER_QUERY = "gpt"

/** Below this height (the tiles of the Tips page) the scene drops the title and shrinks the search. */
private val PICKER_COMPACT_HEIGHT = 230.dp

/** Bounds every chip in the scrolling rows, so their weighted labels get room to draw. */
private val PICKER_CHIP_MAX_WIDTH = 160.dp

private enum class PickerFilter { All, Favorites }

/** The same provider logos the chat draws next to a model (copied from feature:chat, which settings cannot depend on). */
private fun pickerMark(provider: String): DrawableResource = when (provider) {
    "Anthropic" -> Res.drawable.provider_anthropic
    "Google" -> Res.drawable.provider_google
    else -> Res.drawable.provider_openai
}

/**
 * The agent and model sheet: the search finds GPT-5.2, its star keeps it in Favorites, the
 * Favorites chip lists it alone, and picking it shows its reasoning levels.
 */
@Composable
internal fun PickerFavoritesDemo(active: Boolean) {
    var query by remember { mutableStateOf("") }
    var starred by remember { mutableStateOf(true) }
    var filter by remember { mutableStateOf(PickerFilter.Favorites) }
    var selected by remember { mutableStateOf(gptModel.key) }
    var variant by remember { mutableStateOf<String?>("high") }
    val starScale = remember { Animatable(1f) }
    val finger = remember { DemoFinger() }
    val targets = remember { DemoTargets() }
    DemoLoop(active, finalFrame = {
        query = ""
        starred = true
        filter = PickerFilter.Favorites
        selected = gptModel.key
        variant = "high"
        finger.hide()
    }) {
        query = ""
        starred = false
        filter = PickerFilter.All
        selected = opusModel.key
        variant = null
        delay(1200)
        // Search: a few letters are enough.
        finger.show(targets.center("search") + Offset(0f, 120f))
        finger.moveTo(targets.center("search"))
        finger.tap()
        for (length in 1..PICKER_QUERY.length) {
            query = PICKER_QUERY.take(length)
            delay(220)
        }
        delay(600)
        // The star keeps the model in Favorites.
        finger.moveTo(targets.center("star_gpt"))
        finger.tap()
        starred = true
        starScale.snapTo(1.5f)
        starScale.animateTo(1f, spring(dampingRatio = 0.4f))
        delay(700)
        // Back to the whole list, then only the favorites.
        query = ""
        delay(500)
        finger.moveTo(targets.center("chip_favorites"))
        finger.tap()
        filter = PickerFilter.Favorites
        delay(900)
        // Picking it shows its reasoning levels.
        finger.moveTo(targets.center("row_gpt"))
        finger.tap()
        selected = gptModel.key
        delay(900)
        finger.moveTo(targets.center("variant_high"))
        finger.tap()
        variant = "high"
        delay(400)
        finger.hide()
        delay(2600)
    }

    val sections: List<Pair<String, List<PickerModel>>> = when {
        query.isNotEmpty() -> listOf(stringResource(Res.string.tips_picker_results) to listOf(gptModel))
        filter == PickerFilter.Favorites -> listOf(stringResource(Res.string.tips_picker_favorites) to listOf(gptModel))
        else -> listOf(
            stringResource(Res.string.tips_picker_recent) to listOf(opusModel),
            "Anthropic" to listOf(haikuModel, opusModel),
            "Google" to listOf(geminiModel),
            "OpenAI" to listOf(gptModel),
        )
    }
    val showReasoning = selected == gptModel.key && query.isEmpty() && filter == PickerFilter.Favorites

    // The chips draw at their own 32 dp: nothing in a demo is touched, so no 48 dp touch targets.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        PickerScene(query, starred, filter, selected, variant, starScale.value, sections, showReasoning, finger, targets)
    }
}

@Composable
private fun PickerScene(
    query: String,
    starred: Boolean,
    filter: PickerFilter,
    selected: String,
    variant: String?,
    starScale: Float,
    sections: List<Pair<String, List<PickerModel>>>,
    showReasoning: Boolean,
    finger: DemoFinger,
    targets: DemoTargets,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < PICKER_COMPACT_HEIGHT
        val c = OcTheme.colors
        Box(Modifier.fillMaxSize().then(targets.root()).background(c.bgBase)) {
            Column(
                Modifier.fillMaxSize().padding(top = OcSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(if (compact) OcSpacing.xs else 0.dp),
            ) {
                if (compact) {
                    // One row for the search and the agents: the tile has no room for the title.
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    ) {
                        CompactSearch(query, Modifier.weight(1f).then(targets.target("search")))
                        AgentChips()
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    ) {
                        Text(
                            stringResource(Res.string.tips_picker_sheet_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textBase,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        AgentChips()
                    }
                }
                AnimatedVisibility(
                    visible = showReasoning,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    FavoriteReasoningRow(variant, compact, targets)
                }
                if (!compact) {
                    OcSearchField(
                        value = query,
                        onValueChange = {},
                        placeholder = stringResource(Res.string.tips_picker_search),
                        modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs).then(targets.target("search")),
                    )
                }
                // The chips keep their width and run off the edge, as the picker's scrolling row does. OcChip's label is
                // weighted and collapses in a horizontal scroll without a bounded width, hence PICKER_CHIP_MAX_WIDTH.
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), enabled = false).padding(horizontal = OcSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                ) {
                    OcChip(
                        stringResource(Res.string.tips_picker_all),
                        onClick = {},
                        selected = filter == PickerFilter.All,
                        modifier = Modifier.widthIn(max = PICKER_CHIP_MAX_WIDTH),
                    )
                    OcChip(
                        stringResource(Res.string.tips_picker_favorites),
                        onClick = {},
                        selected = filter == PickerFilter.Favorites,
                        leadingIcon = Icons.Filled.Star,
                        modifier = Modifier.widthIn(max = PICKER_CHIP_MAX_WIDTH).then(targets.target("chip_favorites")),
                    )
                    pickerProviders.forEach { provider -> OcChip(provider, onClick = {}, modifier = Modifier.widthIn(max = PICKER_CHIP_MAX_WIDTH)) }
                }
                Column(Modifier.weight(1f).fillMaxWidth().clipToBounds().animateContentSize()) {
                    sections.forEach { (title, models) ->
                        key(title) {
                            if (compact) {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.textMuted,
                                    modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.xxs),
                                )
                            } else {
                                OcSectionHeader(title)
                            }
                            models.forEach { model ->
                                key(title, model.key) {
                                    val isSelected = model.key == selected && query.isEmpty()
                                    FavoritePickerRow(
                                        model = model,
                                        selected = isSelected,
                                        variant = variant.takeIf { isSelected },
                                        starred = starred && model.key == gptModel.key,
                                        starScale = if (model.key == gptModel.key) starScale else 1f,
                                        rowHeight = if (compact) 44.dp else 48.dp,
                                        targets = targets,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            finger.Draw()
        }
    }
}

@Composable
private fun AgentChips() {
    val c = OcTheme.colors
    OcChip("Build", onClick = {}, selected = true, dotColor = c.agents.forAgent("build"))
    OcChip("Plan", onClick = {}, dotColor = c.agents.forAgent("plan"))
}

/** The search field of the picker at the height of a chip, for the tiles. */
@Composable
private fun CompactSearch(query: String, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    Row(
        modifier
            .height(32.dp)
            .clip(shape)
            .background(c.layer02)
            .border(1.dp, if (query.isEmpty()) c.layer02 else c.borderFocus, shape)
            .padding(horizontal = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
        Text(
            query.ifEmpty { stringResource(Res.string.tips_picker_search) },
            style = MaterialTheme.typography.bodySmall,
            color = if (query.isEmpty()) c.textFaint else c.textBase,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (query.isNotEmpty()) Icon(Icons.Outlined.Close, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(16.dp))
    }
}

/** The reasoning levels of the selected model; null is its default. Compact puts the label on the same line. */
@Composable
private fun FavoriteReasoningRow(selected: String?, compact: Boolean, targets: DemoTargets) {
    val c = OcTheme.colors
    val label = @Composable {
        Text(
            stringResource(Res.string.tips_picker_reasoning),
            style = MaterialTheme.typography.labelMedium,
            color = c.textMuted,
            maxLines = 1,
        )
    }
    val chips = @Composable {
        (listOf<String?>(null) + pickerVariants).forEach { level ->
            val isSelected = level == selected
            OcChip(
                text = level?.replaceFirstChar { it.titlecase() } ?: stringResource(Res.string.tips_picker_default),
                onClick = {},
                selected = isSelected,
                leadingIcon = if (isSelected) Icons.Outlined.Check else null,
                modifier = Modifier.widthIn(max = PICKER_CHIP_MAX_WIDTH).then(if (level != null) targets.target("variant_$level") else Modifier),
            )
        }
    }
    if (compact) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), enabled = false).padding(horizontal = OcSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            label()
            chips()
        }
    } else {
        Column(Modifier.padding(top = OcSpacing.xs), verticalArrangement = Arrangement.spacedBy(OcSpacing.xxs)) {
            Box(Modifier.padding(horizontal = OcSpacing.md)) { label() }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState(), enabled = false).padding(horizontal = OcSpacing.md),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            ) {
                chips()
            }
        }
    }
}

@Composable
private fun FavoritePickerRow(
    model: PickerModel,
    selected: Boolean,
    variant: String?,
    starred: Boolean,
    starScale: Float,
    rowHeight: Dp,
    targets: DemoTargets,
) {
    val c = OcTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = rowHeight)
            .then(if (model.key == gptModel.key) targets.target("row_gpt") else Modifier)
            .padding(start = OcSpacing.md, end = OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        Icon(painterResource(pickerMark(model.provider)), contentDescription = null, tint = c.iconBase, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            OcModelName(name = model.name, variant = variant?.replaceFirstChar { it.titlecase() })
            Text(
                "${model.provider} · ${model.id}",
                style = OcTheme.mono.codeSmall,
                color = c.textFaint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(18.dp))
        Box(
            Modifier.size(40.dp).then(if (model.key == gptModel.key) targets.target("star_gpt") else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (starred) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (starred) c.textAccent else c.iconMuted,
                modifier = Modifier.size(20.dp).scale(starScale),
            )
        }
    }
}
