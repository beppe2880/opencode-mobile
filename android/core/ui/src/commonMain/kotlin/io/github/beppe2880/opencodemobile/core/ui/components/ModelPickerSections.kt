package io.github.beppe2880.opencodemobile.core.ui.components

import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef

/** Which models the picker lists: all of them, the starred ones, or one provider's. */
sealed interface ModelFilter {
    data object All : ModelFilter
    data object Favorites : ModelFilter
    data class Provider(val id: String) : ModelFilter
}

internal enum class ModelSectionKind { Favorites, Recent, Provider, Results }

/**
 * [title] is the provider display name for [ModelSectionKind.Provider], null for the localized
 * ones. Provider keys start with `p:`, so a provider called `favorites` or `recent` cannot reuse
 * the key of those sections in the list.
 */
internal data class ModelSection(val key: String, val kind: ModelSectionKind, val title: String?, val models: List<ModelInfo>)

/** A provider offering enabled models, for the filter chips and the side rail. */
internal data class ModelProvider(val id: String, val name: String, val count: Int)

internal fun modelProviders(models: List<ModelInfo>): List<ModelProvider> =
    models.filter { it.enabled }
        .groupBy { it.providerId }
        .map { (id, list) -> ModelProvider(id, list.first().providerName, list.size) }
        .sortedBy { it.name.lowercase() }

/**
 * The sections of the picker. Without a [query] the [ModelFilter.All] list starts with the
 * starred models, then the recent ones not starred, then every provider. A query searches
 * names, ids and providers word by word, ignoring case, spaces and punctuation ("sonnet5"
 * finds "Claude Sonnet 5"), and lists one ranked section: starred, recent, names starting
 * with the query, then the rest in the server's order.
 */
internal fun modelSections(
    models: List<ModelInfo>,
    favorites: List<ModelRef>,
    recent: List<ModelRef>,
    query: String,
    filter: ModelFilter,
): List<ModelSection> {
    val favoriteKeys = favorites.map { it.key }.distinct()
    val recentKeys = recent.map { it.key }.distinct()
    val enabled = models.filter { it.enabled }
    val scoped = when (filter) {
        ModelFilter.All -> enabled
        ModelFilter.Favorites -> favoriteKeys.mapNotNull { key -> enabled.firstOrNull { it.ref.key == key } }
        is ModelFilter.Provider -> enabled.filter { it.providerId == filter.id }
    }
    val tokens = query.trim().lowercase().split(' ').map(::normalize).filter { it.isNotEmpty() }
    if (tokens.isNotEmpty()) {
        val matches = scoped.filter { model -> tokens.all { it in model.haystack() } }
        if (matches.isEmpty()) return emptyList()
        val first = normalize(tokens.first())
        val ranked = matches.withIndex().sortedWith(
            compareBy<IndexedValue<ModelInfo>>(
                { favoriteKeys.indexOf(it.value.ref.key).let { i -> if (i < 0) Int.MAX_VALUE else i } },
                { recentKeys.indexOf(it.value.ref.key).let { i -> if (i < 0) Int.MAX_VALUE else i } },
                { if (normalize(it.value.name).startsWith(first) || normalize(it.value.ref.id).startsWith(first)) 0 else 1 },
                { it.index },
            ),
        ).map { it.value }
        return listOf(ModelSection("results", ModelSectionKind.Results, null, ranked))
    }
    return when (filter) {
        ModelFilter.Favorites -> listOfNotNull(scoped.takeIf { it.isNotEmpty() }?.let { ModelSection("favorites", ModelSectionKind.Favorites, null, it) })
        is ModelFilter.Provider -> listOfNotNull(
            scoped.takeIf { it.isNotEmpty() }?.let { ModelSection(providerKey(filter.id), ModelSectionKind.Provider, it.first().providerName, it) },
        )
        ModelFilter.All -> buildList {
            val starred = favoriteKeys.mapNotNull { key -> enabled.firstOrNull { it.ref.key == key } }
            if (starred.isNotEmpty()) add(ModelSection("favorites", ModelSectionKind.Favorites, null, starred))
            val recentModels = recentKeys.filter { it !in favoriteKeys }.mapNotNull { key -> enabled.firstOrNull { it.ref.key == key } }
            if (recentModels.isNotEmpty()) add(ModelSection("recent", ModelSectionKind.Recent, null, recentModels))
            enabled.groupBy { it.providerId }.entries
                .sortedBy { it.value.first().providerName.lowercase() }
                .forEach { (provider, list) -> add(ModelSection(providerKey(provider), ModelSectionKind.Provider, list.first().providerName, list)) }
        }
    }
}

/** The model Enter picks in the search field: the first one listed. */
internal fun List<ModelSection>.firstModel(): ModelInfo? = firstOrNull()?.models?.firstOrNull()

private fun providerKey(id: String) = "p:$id"

private fun ModelInfo.haystack(): String = normalize("$name ${ref.id} $providerName $providerId")

private fun normalize(text: String): String = text.lowercase().filter { it.isLetterOrDigit() }
