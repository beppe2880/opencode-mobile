package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.ui.components.OcAgentChips
import io.github.beppe2880.opencodemobile.core.ui.components.selectablePrimary
import io.github.beppe2880.opencodemobile.core.ui.sample.SampleData
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ModelPickerUiTest {
    @get:Rule val compose = createComposeRule()
    private val events = mutableListOf<ChatEvent>()

    private fun showPicker(autoClose: Boolean, favorites: List<ModelRef> = emptyList()) {
        compose.setContent {
            OcTheme {
                ChatScreen(
                    state = ChatState(
                        loading = false,
                        modelSheetOpen = true,
                        closeModelPickerOnSelect = autoClose,
                        models = SampleData.models,
                        model = SampleData.gpt,
                        favoriteModels = favorites,
                        agents = SampleData.agents.selectablePrimary(),
                        agent = SampleData.agents.first().id,
                    ),
                    onEvent = { events += it },
                    onCopy = {},
                )
            }
        }
    }

    @Test
    fun manualModeOffersDoneAndSeparateReasoningSelection() {
        showPicker(autoClose = false)
        compose.onNodeWithTag("model_picker_done_button").assertIsDisplayed()
        compose.onNodeWithTag("model_variant_medium").performClick()
        assertEquals(listOf(ChatEvent.SelectVariant("medium")), events)
        compose.onNodeWithTag("model_picker_done_button").performClick()
        assertEquals(ChatEvent.ModelSheet(false), events.last())
    }

    @Test
    fun automaticModeDoesNotAddAConfirmationStep() {
        showPicker(autoClose = true)
        compose.onNodeWithTag("chat_model_sheet").assertIsDisplayed()
        compose.onNodeWithTag("model_picker_done_button").assertDoesNotExist()
        compose.onNodeWithTag("model_option_${SampleData.sonnet.key}").performClick()
        assertEquals(listOf(ChatEvent.SelectModel(SampleData.sonnet)), events)
    }

    @Test
    fun starringAModelDoesNotSelectIt() {
        showPicker(autoClose = true)
        compose.onNodeWithTag("model_favorite_${SampleData.sonnet.key}").performClick()
        assertEquals(listOf(ChatEvent.ToggleFavoriteModel(SampleData.sonnet)), events)
        compose.onNodeWithTag("chat_model_sheet").assertIsDisplayed()
    }

    @Test
    fun favoritesFilterListsOnlyStarredModels() {
        showPicker(autoClose = true, favorites = listOf(SampleData.sonnet))
        compose.onNodeWithTag("model_filter_favorites").performClick()
        compose.onNodeWithTag("model_option_${SampleData.sonnet.key}").assertIsDisplayed()
        compose.onNodeWithTag("model_option_${SampleData.gpt.key}").assertDoesNotExist()
    }

    @Test
    fun theAgentCanBeSwitchedFromThePicker() {
        showPicker(autoClose = true)
        val other = SampleData.agents.selectablePrimary()[1].id
        compose.onNodeWithTag("model_picker_agent_$other").performClick()
        assertEquals(listOf(ChatEvent.SelectAgent(other)), events)
    }

    private fun assertChoice(tag: String, selected: Boolean, role: Role) {
        val chip = compose.onNodeWithTag(tag)
        chip.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, role))
        if (selected) chip.assertIsSelected() else chip.assertIsNotSelected()
    }

    @Test
    fun theChosenChipsAreAnnouncedAsSelected() {
        showPicker(autoClose = false, favorites = listOf(SampleData.sonnet))
        val (first, second) = SampleData.agents.selectablePrimary().map { it.id }
        assertChoice("model_picker_agent_$first", selected = true, Role.RadioButton)
        assertChoice("model_picker_agent_$second", selected = false, Role.RadioButton)
        assertChoice("model_variant_${SampleData.gpt.variant ?: "default"}", selected = true, Role.RadioButton)
        assertChoice("model_variant_medium", selected = false, Role.RadioButton)
        assertChoice("model_filter_all", selected = true, Role.Tab)
        assertChoice("model_filter_favorites", selected = false, Role.Tab)

        compose.onNodeWithTag("model_filter_favorites").performClick()
        assertChoice("model_filter_all", selected = false, Role.Tab)
        assertChoice("model_filter_favorites", selected = true, Role.Tab)
    }

    /** The chips of the New session sheet. */
    @Test
    fun theChosenAgentOfANewSessionIsAnnouncedAsSelected() {
        val agents = SampleData.agents.selectablePrimary()
        compose.setContent {
            OcTheme { OcAgentChips(agents, selected = agents[1].id, onSelect = {}, testTagPrefix = "sessions_new_agent") }
        }
        assertChoice("sessions_new_agent_${agents[0].id}", selected = false, Role.RadioButton)
        assertChoice("sessions_new_agent_${agents[1].id}", selected = true, Role.RadioButton)
    }
}
