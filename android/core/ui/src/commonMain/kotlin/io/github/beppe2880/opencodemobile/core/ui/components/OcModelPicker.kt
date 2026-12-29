package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_back
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_done
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_empty
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_none
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_recent
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_search
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_title
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_variant
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_models_variant_default
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_agent
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_all
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_favorite_add
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_favorite_remove
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_favorites
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_favorites_empty
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_images
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_providers
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_picker_title_agent_model
import io.github.beppe2880.opencodemobile.core.ui.text.formatTokens
import io.github.beppe2880.opencodemobile.core.ui.text.shortModelName
import io.github.beppe2880.opencodemobile.core.ui.text.variantLabel
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.jetbrains.compose.resources.stringResource

/**
 * One picker for what the next prompt runs with: the agent (when [onSelectAgent] is given), the
 * model and its reasoning level. Models are searchable word by word; the list starts with the
 * starred [favorites] and the [recent] ones, then every provider. Filters narrow it to the
 * favorites or one provider: chips above the list on phones, a side rail when the sheet is wide.
 * Enter in the search field picks the first result. Search text and filter are local UI state.
 * With a [providerMark] (provider id, provider name) each row starts with it and shows the short
 * model name ([shortModelName]), plus the selected variant.
 */
@Composable
fun OcModelPicker(
    models: List<ModelInfo>,
    selected: ModelRef?,
    recent: List<ModelRef>,
    onSelect: (ModelRef) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onSelectVariant: ((String?) -> Unit)? = null,
    providerMark: (@Composable (providerId: String, providerName: String) -> Unit)? = null,
    /** Only dismisses the picker; selections already take effect through their callbacks. */
    onDone: (() -> Unit)? = null,
    /** Starred models of this server; a star on each row toggles them when [onToggleFavorite] is set. */
    favorites: List<ModelRef> = emptyList(),
    onToggleFavorite: ((ModelRef) -> Unit)? = null,
    agents: List<Agent> = emptyList(),
    selectedAgent: String? = null,
    onSelectAgent: ((String) -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterKey by rememberSaveable { mutableStateOf(FILTER_ALL) }
    val providers = remember(models) { modelProviders(models) }
    val filter = remember(filterKey, providers) { filterOf(filterKey, providers) }
    val sections = remember(models, favorites, recent, query, filter) { modelSections(models, favorites, recent, query, filter) }
    val favoriteKeys = remember(favorites) { favorites.mapTo(HashSet()) { it.key } }
    val variants = selected?.let { ref -> models.firstOrNull { it.ref.key == ref.key }?.variants }.orEmpty()
    // While searching, the agent and reasoning rows give their room to the results above the keyboard.
    val searching = query.isNotBlank()
    val showAgents = onSelectAgent != null && agents.size > 1
    val showFilters = providers.size > 1 || favorites.isNotEmpty() || onToggleFavorite != null
    Column(modifier = modifier.fillMaxWidth().imePadding()) {
        PickerHeader(
            title = stringResource(if (showAgents) Res.string.oc_picker_title_agent_model else Res.string.oc_models_title),
            onBack = onBack,
            onDone = onDone,
        )
        if (showAgents && !searching) {
            PickerLabel(stringResource(Res.string.oc_picker_agent))
            OcAgentChips(
                agents = agents,
                selected = selectedAgent,
                onSelect = { onSelectAgent?.invoke(it) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = OcSpacing.lg),
                testTagPrefix = "model_picker_agent",
            )
        }
        if (onSelectVariant != null && variants.isNotEmpty() && !searching) {
            VariantRow(variants, selected?.variant, onSelectVariant)
        }
        OcSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(Res.string.oc_models_search),
            keyboardActions = KeyboardActions(onSearch = { sections.firstModel()?.let { onSelect(it.ref) } }),
            clearTestTag = "model_picker_search_clear",
            modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.sm).testTag("model_picker_search_field"),
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val list: @Composable (Modifier) -> Unit = { listModifier ->
                ModelList(
                    sections = sections,
                    noModels = models.isEmpty(),
                    filter = filter,
                    selected = selected,
                    favoriteKeys = favoriteKeys,
                    providerMark = providerMark,
                    onSelect = onSelect,
                    onToggleFavorite = onToggleFavorite,
                    modifier = listModifier,
                )
            }
            if (showFilters && maxWidth >= WIDE_PICKER) {
                Row(Modifier.fillMaxWidth()) {
                    FilterRail(providers, filter, favorites.isNotEmpty() || onToggleFavorite != null, providerMark) { filterKey = it }
                    list(Modifier.weight(1f))
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    if (showFilters) FilterChips(providers, filter, favorites.isNotEmpty() || onToggleFavorite != null) { filterKey = it }
                    list(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun PickerHeader(title: String, onBack: (() -> Unit)?, onDone: (() -> Unit)?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = OcSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            OcIconButton(
                Icons.AutoMirrored.Outlined.ArrowBack,
                stringResource(Res.string.oc_back),
                onBack,
                modifier = Modifier.testTag("model_picker_back_button"),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = OcTheme.colors.textBase,
            modifier = Modifier.weight(1f).padding(start = if (onBack == null) OcSpacing.sm else 0.dp),
        )
        if (onDone != null) {
            OcButton(
                text = stringResource(Res.string.oc_models_done),
                onClick = onDone,
                variant = OcButtonVariant.Ghost,
                modifier = Modifier.heightIn(min = 48.dp).testTag("model_picker_done_button"),
            )
        }
    }
}

@Composable
private fun PickerLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = OcTheme.colors.textMuted,
        modifier = Modifier.padding(start = OcSpacing.lg, end = OcSpacing.lg, top = OcSpacing.xs, bottom = OcSpacing.xs),
    )
}

/** Reasoning level of the selected model; null is the model's default. */
@Composable
private fun VariantRow(variants: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Column(Modifier.padding(top = OcSpacing.xs)) {
        PickerLabel(stringResource(Res.string.oc_models_variant))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup()
                .padding(horizontal = OcSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            (listOf<String?>(null) + variants).forEach { variant ->
                val isSelected = variant == selected
                OcChip(
                    text = variant?.let(::variantLabel) ?: stringResource(Res.string.oc_models_variant_default),
                    onClick = { onSelect(variant) },
                    selected = isSelected,
                    leadingIcon = if (isSelected) Icons.Outlined.Check else null,
                    choiceRole = Role.RadioButton,
                    // Bounded width: OcChip's label is weighted and collapses inside a horizontal scroll.
                    modifier = Modifier.widthIn(max = 160.dp).testTag("model_variant_${variant ?: "default"}"),
                )
            }
        }
    }
}

@Composable
private fun FilterChips(providers: List<ModelProvider>, filter: ModelFilter, favorites: Boolean, onFilter: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .selectableGroup()
            .padding(horizontal = OcSpacing.lg)
            .padding(bottom = OcSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        OcChip(
            text = stringResource(Res.string.oc_picker_all),
            onClick = { onFilter(FILTER_ALL) },
            selected = filter == ModelFilter.All,
            choiceRole = Role.Tab,
            modifier = Modifier.widthIn(max = 160.dp).testTag("model_filter_all"),
        )
        if (favorites) {
            OcChip(
                text = stringResource(Res.string.oc_picker_favorites),
                onClick = { onFilter(FILTER_FAVORITES) },
                selected = filter == ModelFilter.Favorites,
                leadingIcon = Icons.Filled.Star,
                choiceRole = Role.Tab,
                modifier = Modifier.widthIn(max = 160.dp).testTag("model_filter_favorites"),
            )
        }
        if (providers.size > 1) {
            providers.forEach { provider ->
                OcChip(
                    text = provider.name,
                    onClick = { onFilter(FILTER_PROVIDER + provider.id) },
                    selected = filter == ModelFilter.Provider(provider.id),
                    secondaryText = provider.count.toString(),
                    choiceRole = Role.Tab,
                    modifier = Modifier.widthIn(max = 200.dp).testTag("model_filter_provider_${provider.id}"),
                )
            }
        }
    }
}

/** The filters as a side list, for sheets wide enough for two panes. */
@Composable
private fun FilterRail(
    providers: List<ModelProvider>,
    filter: ModelFilter,
    favorites: Boolean,
    providerMark: (@Composable (providerId: String, providerName: String) -> Unit)?,
    onFilter: (String) -> Unit,
) {
    LazyColumn(Modifier.width(RAIL_WIDTH).heightIn(max = LIST_MAX_HEIGHT).testTag("model_filter_rail")) {
        item("all") { RailRow(stringResource(Res.string.oc_picker_all), null, filter == ModelFilter.All, "model_filter_all", { onFilter(FILTER_ALL) }) }
        if (favorites) {
            item("favorites") {
                RailRow(
                    text = stringResource(Res.string.oc_picker_favorites),
                    count = null,
                    selected = filter == ModelFilter.Favorites,
                    tag = "model_filter_favorites",
                    onClick = { onFilter(FILTER_FAVORITES) },
                    leading = { Icon(Icons.Filled.Star, null, tint = OcTheme.colors.textAccent, modifier = Modifier.size(18.dp)) },
                )
            }
        }
        if (providers.size > 1) {
            item("providers") { OcSectionHeader(stringResource(Res.string.oc_picker_providers)) }
            items(providers, key = { "p-${it.id}" }) { provider ->
                RailRow(
                    text = provider.name,
                    count = provider.count,
                    selected = filter == ModelFilter.Provider(provider.id),
                    tag = "model_filter_provider_${provider.id}",
                    onClick = { onFilter(FILTER_PROVIDER + provider.id) },
                    leading = providerMark?.let { mark -> { mark(provider.id, provider.name) } },
                )
            }
        }
    }
}

@Composable
private fun RailRow(
    text: String,
    count: Int?,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val c = OcTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        leading?.invoke()
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) c.textAccent else c.textBase,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count != null) Text(count.toString(), style = OcTheme.mono.codeSmall, color = c.textFaint)
    }
}

@Composable
private fun ModelList(
    sections: List<ModelSection>,
    noModels: Boolean,
    filter: ModelFilter,
    selected: ModelRef?,
    favoriteKeys: Set<String>,
    providerMark: (@Composable (providerId: String, providerName: String) -> Unit)?,
    onSelect: (ModelRef) -> Unit,
    onToggleFavorite: ((ModelRef) -> Unit)?,
    modifier: Modifier,
) {
    val c = OcTheme.colors
    val listState = rememberLazyListState()
    // The list keeps the tallest height it had, so a shorter filter or search does not shrink the
    // sheet and move the chips under the finger; the keyboard still makes it smaller.
    val density = LocalDensity.current
    var minHeight by remember { mutableStateOf(0.dp) }
    // A list shown from its top stays there when sections change (a first favorite, a search):
    // otherwise the list keeps its first row and what was added above it is out of view. A list
    // scrolled down keeps its place.
    remember(sections) {
        Snapshot.withoutReadObservation {
            if (listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0) listState.requestScrollToItem(0)
        }
    }
    val favoritesLabel = stringResource(Res.string.oc_picker_favorites)
    val recentLabel = stringResource(Res.string.oc_models_recent)
    LazyColumn(
        state = listState,
        modifier = modifier
            .heightIn(min = minHeight, max = LIST_MAX_HEIGHT)
            .onSizeChanged { size -> with(density) { size.height.toDp() }.let { if (it > minHeight) minHeight = it } }
            .testTag("model_picker_list"),
    ) {
        if (sections.isEmpty()) {
            item("empty") {
                Text(
                    stringResource(
                        when {
                            noModels -> Res.string.oc_models_none
                            filter == ModelFilter.Favorites -> Res.string.oc_picker_favorites_empty
                            else -> Res.string.oc_models_empty
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(OcSpacing.lg).testTag("model_picker_empty"),
                )
            }
        }
        sections.forEach { section ->
            val title = when (section.kind) {
                ModelSectionKind.Favorites -> favoritesLabel
                ModelSectionKind.Recent -> recentLabel
                ModelSectionKind.Provider -> section.title
                ModelSectionKind.Results -> null
            }
            if (title != null) item(key = "h-${section.key}") { OcSectionHeader(title) }
            items(section.models, key = { "${section.key}-${it.ref.key}" }) { model ->
                val isSelected = model.ref.key == selected?.key
                ModelRow(
                    model = model,
                    selected = isSelected,
                    variant = selected?.variant?.takeIf { isSelected },
                    favorite = model.ref.key in favoriteKeys,
                    mark = providerMark,
                    onClick = { onSelect(model.ref) },
                    onToggleFavorite = onToggleFavorite?.let { toggle -> { toggle(model.ref) } },
                )
            }
        }
    }
}

@Composable
private fun ModelRow(
    model: ModelInfo,
    selected: Boolean,
    variant: String?,
    favorite: Boolean,
    mark: (@Composable (providerId: String, providerName: String) -> Unit)?,
    onClick: () -> Unit,
    onToggleFavorite: (() -> Unit)?,
) {
    val c = OcTheme.colors
    val imagesLabel = stringResource(Res.string.oc_picker_images)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(start = OcSpacing.lg, end = if (onToggleFavorite != null) OcSpacing.xs else OcSpacing.lg, top = OcSpacing.sm, bottom = OcSpacing.sm)
            .testTag("model_option_${model.ref.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
    ) {
        if (mark != null) mark(model.providerId, model.providerName)
        Column(modifier = Modifier.weight(1f)) {
            if (mark == null) {
                Text(model.name, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                OcModelName(name = shortModelName(model.name, model.providerId), variant = variant?.let(::variantLabel))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                Text(
                    text = "${model.providerName} · ${model.ref.id} · ${formatTokens(model.contextLimit)}",
                    style = OcTheme.mono.codeSmall,
                    color = c.textFaint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (model.supportsImages) {
                    Icon(
                        Icons.Outlined.Image,
                        contentDescription = null,
                        tint = c.iconMuted,
                        modifier = Modifier.size(14.dp).semantics { contentDescription = imagesLabel },
                    )
                }
            }
        }
        if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(18.dp))
        if (onToggleFavorite != null) {
            val name = shortModelName(model.name, model.providerId)
            OcIconButton(
                icon = if (favorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = if (favorite) {
                    stringResource(Res.string.oc_picker_favorite_remove, name)
                } else {
                    stringResource(Res.string.oc_picker_favorite_add, name)
                },
                onClick = onToggleFavorite,
                tint = if (favorite) c.textAccent else c.iconMuted,
                iconSize = 20.dp,
                modifier = Modifier.testTag("model_favorite_${model.ref.key}"),
            )
        }
    }
}

private fun filterOf(key: String, providers: List<ModelProvider>): ModelFilter = when {
    key == FILTER_FAVORITES -> ModelFilter.Favorites
    key.startsWith(FILTER_PROVIDER) -> key.removePrefix(FILTER_PROVIDER)
        .takeIf { id -> providers.any { it.id == id } }
        ?.let(ModelFilter::Provider) ?: ModelFilter.All
    else -> ModelFilter.All
}

private const val FILTER_ALL = "all"
private const val FILTER_FAVORITES = "favorites"
private const val FILTER_PROVIDER = "provider:"

/** Sheets at least this wide list the filters in a side rail next to the models. */
private val WIDE_PICKER = 560.dp
private val RAIL_WIDTH = 200.dp
private val LIST_MAX_HEIGHT = 560.dp
