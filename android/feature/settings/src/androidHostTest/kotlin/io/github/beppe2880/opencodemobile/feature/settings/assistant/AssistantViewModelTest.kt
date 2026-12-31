package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import io.github.beppe2880.opencodemobile.core.domain.AssistantSetup
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.testing.MainDispatcherRule
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.feature.settings.AppInfo
import io.github.beppe2880.opencodemobile.feature.settings.FakeSettings
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import io.github.beppe2880.opencodemobile.feature.settings.update.UpdateTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AssistantViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val settings = FakeSettings()
    private val assistant = FakeAssistantRepository()
    private val phone = SettingsDevice(ScreenCapabilities.Phone, notifications = true, notificationsAllowed = true, updatedByStore = false)
    private fun vm(request: String? = null, agents: AgentChats? = null, start: AssistantStart = AssistantStart(request)) =
        AssistantViewModel(assistant, settings, AppInfo("1.0", "2.0.27", UpdateTarget.Android), start, agents) { it.toString() }
            .also { it.onEvent(AssistantEvent.DeviceChanged(phone)) }

    private val AssistantViewModel.review get() = state.value.stage as AssistantStage.Review

    @Test
    fun `nothing is sent before the user sees it and agrees`() = runTest(main.testDispatcher) {
        val agents = FakeAgentChats()
        val vm = vm(agents = agents)
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        val shown = vm.state.value.consent!!
        vm.onEvent(AssistantEvent.DismissConsent)
        advanceUntilIdle()
        assertTrue(agents.started.isEmpty())
        assertEquals("no costs", vm.state.value.input)
        vm.onEvent(AssistantEvent.Send())
        advanceUntilIdle()
        assertEquals(shown, vm.state.value.consent)
        assertTrue(assistant.requests.isEmpty())
    }

    @Test
    fun `an agent gets the request in a chat once the user agrees`() = runTest(main.testDispatcher) {
        val agents = FakeAgentChats()
        val vm = vm(agents = agents)
        advanceUntilIdle()
        assertEquals("Home", vm.state.value.server)
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        val consent = vm.state.value.consent!!
        assertTrue(agents.started.isEmpty())

        vm.onEvent(AssistantEvent.Agree)
        advanceUntilIdle()
        val (words, context) = agents.started.single()
        assertEquals("no costs", words)
        assertEquals(consent, "$words\n\n$context")
        assertTrue("```$SETTINGS_FENCE" in context)
        assertEquals(AssistantEffect.OpenChat("ses_1"), vm.effect.first())
        // Nothing goes to a provider, and nothing changed yet.
        assertTrue(assistant.requests.isEmpty())
        assertEquals(AppSettings(), settings.settings.value)
    }

    @Test
    fun `an attachment alone waits for consent and goes to the server unchanged`() = runTest(main.testDispatcher) {
        val agents = FakeAgentChats()
        val vm = vm(agents = agents)
        val file = PromptAttachment("data:,example", "example.txt", "text/plain")
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.Send("", listOf(file)))
        advanceUntilIdle()
        assertTrue(vm.state.value.consent!!.contains(file.name))
        assertTrue(agents.started.isEmpty())
        vm.onEvent(AssistantEvent.Agree)
        advanceUntilIdle()
        assertEquals(listOf(file), agents.files)
        assertEquals(AssistantEffect.OpenChat("ses_1"), vm.effect.first())
    }

    @Test
    fun `the chat starts with the agent and model picked`() = runTest(main.testDispatcher) {
        assistant.agreeAgent()
        val agents = FakeAgentChats()
        val vm = vm(agents = agents)
        advanceUntilIdle()
        assertEquals("build" to "a", vm.state.value.choices!!.let { it.agent to it.model?.id })
        // The model configured for an agent comes with it.
        vm.onEvent(AssistantEvent.AgentSelected("plan"))
        assertEquals("own", vm.state.value.choices?.model?.id)
        vm.onEvent(AssistantEvent.AgentModelSelected(ModelRef("a", "p", "high")))
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        assertEquals("plan" to ModelRef("a", "p", "high"), agents.picked.single().let { it.agent to it.model })
    }

    @Test
    fun `a chat that cannot start gives the words back and can be tried again`() = runTest(main.testDispatcher) {
        assistant.agreeAgent()
        val agents = FakeAgentChats().apply { result = Result.failure(OpenCodeError.Unreachable("down")) }
        val vm = vm(agents = agents)
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        assertTrue(vm.state.value.agentError != null)
        assertEquals("no costs", vm.state.value.input)
        agents.result = Result.success("ses_2")
        vm.onEvent(AssistantEvent.Retry)
        advanceUntilIdle()
        assertNull(vm.state.value.agentError)
        assertEquals(AssistantEffect.OpenChat("ses_2"), vm.effect.first())
    }

    @Test
    fun `saved provider credentials never enable sending without a server or in the demo`() = runTest(main.testDispatcher) {
        val agents = FakeAgentChats(name = null)
        val demoAgents = FakeAgentChats()
        val none = vm(agents = agents)
        val demo = vm(agents = demoAgents, start = AssistantStart(demo = true))
        advanceUntilIdle()
        for (vm in listOf(none, demo)) {
            vm.onEvent(AssistantEvent.Send("bigger text"))
            advanceUntilIdle()
            assertEquals("bigger text", vm.state.value.input)
            assertNull(vm.state.value.consent)
        }
        assertTrue(assistant.requests.isEmpty())
        assertTrue(agents.started.isEmpty())
        assertTrue(demoAgents.started.isEmpty())
        agents.server.value = "Home"
        advanceUntilIdle()
        none.onEvent(AssistantEvent.Send())
        advanceUntilIdle()
        assertTrue(none.state.value.consent!!.startsWith("bigger text"))
        assertNull(demo.state.value.server)
    }

    @Test
    fun `the answer of an agent is checked and changes nothing until applied`() = runTest(main.testDispatcher) {
        val block = """{"summary":"S","changes":[{"setting":"ShowCost","value":"false","reason":"r"},{"setting":"AppLock","value":"false","reason":"r"}]}"""
        val vm = vm(start = AssistantStart(proposal = block, device = phone))
        // From the first frame: the page to ask never shows before it.
        assertEquals(listOf(SettingOption.ShowCost), vm.review.proposal.changes.map { it.option })
        assertEquals(DiscardReason.Protected, vm.review.proposal.discarded.single().reason)
        assertEquals(AppSettings(), settings.settings.value)
        vm.onEvent(AssistantEvent.Apply)
        advanceUntilIdle()
        assertEquals(AppSettings(showCost = false), settings.settings.value)
    }

    @Test
    fun `only accepted changes are applied and undo brings back the exact settings`() = runTest(main.testDispatcher) {
        val before = AppSettings(chatTextScale = 0.8123f)
        settings.settings.value = before
        val block = proposal("ShowCost" to "false", "ChatTextSize" to "120", "LiveReads" to "true", "AppLock" to "true")
        val vm = vm(start = AssistantStart(proposal = block, device = phone))
        assertEquals(before, settings.settings.value)
        assertEquals(3, vm.review.proposal.changes.size)
        assertEquals(DiscardReason.Protected, vm.review.proposal.discarded.single().reason)

        vm.onEvent(AssistantEvent.Accept(SettingOption.LiveReads, false))
        vm.onEvent(AssistantEvent.Apply)
        advanceUntilIdle()
        assertEquals(before.copy(showCost = false, chatTextScale = 1.2f), settings.settings.value)

        vm.onEvent(AssistantEvent.Undo)
        advanceUntilIdle()
        assertEquals(before, settings.settings.value)
        assertTrue((vm.state.value.stage as AssistantStage.Applied).undone)
    }

    @Test
    fun `rejecting everything or discarding changes nothing`() = runTest(main.testDispatcher) {
        val vm = vm(start = AssistantStart(proposal = proposal("ShowCost" to "false"), device = phone))
        vm.onEvent(AssistantEvent.AcceptAll(false))
        vm.onEvent(AssistantEvent.Apply)
        advanceUntilIdle()
        assertTrue(vm.state.value.stage is AssistantStage.Review)
        vm.onEvent(AssistantEvent.Discard)
        advanceUntilIdle()
        assertEquals(AssistantEffect.NavigateBack, vm.effect.first())
        assertEquals(AppSettings(), settings.settings.value)
    }

    @Test
    fun `stopping returns the draft and cancels the server request`() = runTest(main.testDispatcher) {
        assistant.agreeAgent()
        val gate = CompletableDeferred<Unit>()
        val agents = FakeAgentChats().apply { waitForStart = gate }
        val vm = vm(agents = agents)
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        assertEquals(AssistantStage.Asking, vm.state.value.stage)
        vm.onEvent(AssistantEvent.Stop)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(AssistantStage.Idle, vm.state.value.stage)
        assertEquals("no costs", vm.state.value.input)
        assertNull(vm.state.value.asked)
        assertTrue(agents.started.isEmpty())
    }

    @Test
    fun `server models are used even with a provider key and model saved`() = runTest(main.testDispatcher) {
        val vm = vm(agents = FakeAgentChats())
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.PickModel(true))
        advanceUntilIdle()
        assertTrue(vm.state.value.pickingModel)
        assertEquals(listOf("a", "own"), vm.state.value.choices!!.models.map { it.ref.id })
        vm.onEvent(AssistantEvent.PickModel(false))
        assertFalse(vm.state.value.pickingModel)
    }
}

private fun proposal(vararg changes: Pair<String, String>) =
    """{"summary":"S","changes":[${changes.joinToString(",") { """{"setting":"${it.first}","value":"${it.second}","reason":"r"}""" }}]}"""

private class FakeAgentChats(name: String? = "Home") : AgentChats {
    override val server = MutableStateFlow(name)
    var waitForStart: CompletableDeferred<Unit>? = null
    val files = mutableListOf<PromptAttachment>()
    val started = mutableListOf<Pair<String, String>>()
    var result: Result<String> = Result.success("ses_1")
    val picked = mutableListOf<AgentChoices>()
    override suspend fun choices() = Result.success(
        AgentChoices(
            directory = "/srv",
            agents = listOf(agent("build"), agent("plan", ModelRef("own", "p"))),
            models = listOf(model("a"), model("own")),
            agent = "build",
            model = ModelRef("a", "p"),
        ),
    )
    private fun agent(id: String, model: ModelRef? = null) = Agent(id, id, null, AgentMode.Primary, hidden = false, color = null, model = model)
    private fun model(id: String) = ModelInfo(ModelRef(id, "p"), id, "p", null, 0, false, emptyList(), 0, true, "active")
    override suspend fun start(choices: AgentChoices, request: AssistantRequest, context: String): Result<String> {
        waitForStart?.await()
        files += request.attachments
        picked += choices
        started += request.words to context
        return result
    }
}

private class FakeAssistantRepository : AssistantRepository {
    private val model = AiModel("m", "Model")
    override val setup = MutableStateFlow(
        AssistantSetup(models = AiProvider.entries.associateWith { model }, keys = AiProvider.entries.toSet(), agreed = setOf(AiProvider.OpenRouter)),
    )
    val requests = mutableListOf<AiRequest>()
    override suspend fun agreeAgent() = setup.update { it.copy(agentAgreed = true) }
    override suspend fun selectProvider(provider: AiProvider) = setup.update { it.copy(provider = provider) }
    override suspend fun selectModel(provider: AiProvider, model: AiModel) = setup.update { it.copy(models = it.models + (provider to model)) }
    override suspend fun saveKey(provider: AiProvider, key: String) = setup.update { it.copy(keys = it.keys + provider) }
    override suspend fun removeKey(provider: AiProvider) = setup.update { it.copy(keys = it.keys - provider) }
    override suspend fun useDictationKey(provider: AiProvider) = saveKey(provider, "")
    override suspend fun agree(provider: AiProvider) = setup.update { it.copy(agreed = it.agreed + provider) }
    override suspend fun models(provider: AiProvider) = error("Unexpected provider lookup")
    override suspend fun ask(provider: AiProvider, request: AiRequest): Result<String> {
        requests += request
        error("Unexpected provider request")
    }
}
