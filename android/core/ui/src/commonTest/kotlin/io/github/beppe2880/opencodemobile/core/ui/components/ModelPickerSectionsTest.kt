package io.github.beppe2880.opencodemobile.core.ui.components

import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModelPickerSectionsTest {
    private val haiku = model("claude-haiku-5", "Claude Haiku 5", "anthropic", "Anthropic")
    private val sonnet = model("claude-sonnet-5", "Claude Sonnet 5", "anthropic", "Anthropic")
    private val gpt = model("gpt-astra", "GPT Astra", "openai", "OpenAI")
    private val mini = model("gpt-astra-mini", "GPT Astra Mini", "openai", "OpenAI")
    private val off = model("old", "Old Model", "openai", "OpenAI", enabled = false)
    private val models = listOf(haiku, sonnet, gpt, mini, off)

    private fun keys(sections: List<ModelSection>) = sections.map { section -> section.key to section.models.map { it.ref.id } }

    @Test
    fun favoritesComeFirstThenRecentNotStarredThenProvidersByName() {
        val sections = modelSections(
            models,
            favorites = listOf(gpt.ref, sonnet.ref.copy(variant = "high")),
            recent = listOf(sonnet.ref, haiku.ref.copy(variant = "low")),
            query = "",
            filter = ModelFilter.All,
        )
        assertEquals(
            listOf(
                "favorites" to listOf("gpt-astra", "claude-sonnet-5"),
                "recent" to listOf("claude-haiku-5"),
                "p:anthropic" to listOf("claude-haiku-5", "claude-sonnet-5"),
                "p:openai" to listOf("gpt-astra", "gpt-astra-mini"),
            ),
            keys(sections),
        )
    }

    @Test
    fun unavailableFavoritesAndDisabledModelsAreNotListed() {
        val sections = modelSections(models, listOf(off.ref, ModelRef("gone", "x")), emptyList(), "", ModelFilter.All)
        assertEquals(listOf("p:anthropic", "p:openai"), sections.map { it.key })
        assertTrue(sections.none { section -> section.models.any { it.ref.id == "old" } })
    }

    @Test
    fun searchMatchesEveryWordIgnoringCaseSpacesAndPunctuation() {
        assertEquals(listOf("results" to listOf("claude-sonnet-5")), keys(modelSections(models, emptyList(), emptyList(), "SONNET5", ModelFilter.All)))
        assertEquals(listOf("results" to listOf("gpt-astra-mini")), keys(modelSections(models, emptyList(), emptyList(), "openai mini", ModelFilter.All)))
        assertEquals(emptyList(), modelSections(models, emptyList(), emptyList(), "nothing here", ModelFilter.All))
    }

    @Test
    fun searchRanksStarredThenRecentThenNamePrefix() {
        val sections = modelSections(models, favorites = listOf(mini.ref), recent = listOf(haiku.ref), query = "a", filter = ModelFilter.All)
        assertEquals(listOf("gpt-astra-mini", "claude-haiku-5", "claude-sonnet-5", "gpt-astra"), sections.single().models.map { it.ref.id })
        assertEquals("gpt-astra-mini", sections.firstModel()?.ref?.id)
    }

    @Test
    fun filtersNarrowToFavoritesOrOneProvider() {
        assertEquals(
            listOf("favorites" to listOf("gpt-astra")),
            keys(modelSections(models, listOf(gpt.ref), listOf(haiku.ref), "", ModelFilter.Favorites)),
        )
        assertEquals(emptyList(), modelSections(models, emptyList(), emptyList(), "", ModelFilter.Favorites))
        assertEquals(
            listOf("p:openai" to listOf("gpt-astra", "gpt-astra-mini")),
            keys(modelSections(models, listOf(haiku.ref), listOf(haiku.ref), "", ModelFilter.Provider("openai"))),
        )
        assertEquals(
            listOf("results" to listOf("gpt-astra-mini")),
            keys(modelSections(models, emptyList(), emptyList(), "mini", ModelFilter.Provider("openai"))),
        )
    }

    @Test
    fun providersNamedLikeTheOtherSectionsKeepDistinctKeys() {
        val clash = listOf(
            model("a", "A", "favorites", "favorites"),
            model("b", "B", "recent", "recent"),
            model("c", "C", "results", "results"),
        )
        val sections = modelSections(clash, listOf(clash[0].ref), listOf(clash[1].ref), "", ModelFilter.All)
        val keys = sections.map { it.key }
        assertEquals(keys.distinct(), keys)
        assertEquals(listOf("favorites", "recent", "p:favorites", "p:recent", "p:results"), keys)
    }

    @Test
    fun providersCountOnlyEnabledModels() {
        assertEquals(
            listOf(ModelProvider("anthropic", "Anthropic", 2), ModelProvider("openai", "OpenAI", 2)),
            modelProviders(models),
        )
    }

    private fun model(id: String, name: String, provider: String, providerName: String, enabled: Boolean = true) =
        ModelInfo(ModelRef(id, provider), name, provider, null, 200_000, true, emptyList(), 0, enabled, "active", providerName)
}
