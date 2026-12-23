package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.AgentMode
import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AiRole
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import io.github.beppe2880.opencodemobile.core.domain.AssistantSetup
import io.github.beppe2880.opencodemobile.core.domain.AssistantSource
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.OpenCodeError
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
        assistant.setup.update { it.copy(agreed = emptySet()) }
        val vm = vm()
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        val shown = vm.state.value.consent!!.text
        assertTrue(assistant.requests.isEmpty())

        vm.onEvent(AssistantEvent.DismissConsent)
        advanceUntilIdle()
        assertTrue(assistant.requests.isEmpty())
        assertEquals("no costs", vm.state.value.input)

        vm.onEvent(AssistantEvent.Send())
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.Agree)
        advanceUntilIdle()
        val sent = assistant.requests.single()
        // Exactly what was shown.
        assertEquals(shown, sent.instructions + "\n\n" + sent.messages.single().text)
        assertNull(vm.state.value.consent)
        assertEquals(setOf(AiProvider.OpenRouter), assistant.setup.value.agreed)

        // Another provider is another company: it asks again.
        vm.onEvent(AssistantEvent.ProviderSelected(AiProvider.OpenAI))
        vm.onEvent(AssistantEvent.Send("smaller"))
        advanceUntilIdle()
        assertEquals(AiProvider.OpenAI, vm.state.value.consent?.provider)
        assertEquals(1, assistant.requests.size)
    }

    @Test
    fun `an agent gets the request in a chat once the user agrees`() = runTest(main.testDispatcher) {
        val agents = FakeAgentChats()
        val vm = vm(agents = agents)
        advanceUntilIdle()
        assertEquals(AssistantSource.Agent, vm.state.value.source)
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        val consent = vm.state.value.consent!!
        assertNull(consent.provider)
        assertTrue(agents.started.isEmpty())

        vm.onEvent(AssistantEvent.Agree)
        advanceUntilIdle()
        val (words, context) = agents.started.single()
        assertEquals("no costs", words)
        assertEquals(consent.text, "$words\n\n$context")
        assertTrue("```$SETTINGS_FENCE" in context)
        assertEquals(AssistantEffect.OpenChat("ses_1"), vm.effect.first())
        // Nothing goes to a provider, and nothing changed yet.
        assertTrue(assistant.requests.isEmpty())
        assertEquals(AppSettings(), settings.settings.value)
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
    fun `without a server or in the demo only the API key is left`() = runTest(main.testDispatcher) {
        val none = vm(agents = FakeAgentChats(name = null))
        val demo = vm(agents = FakeAgentChats(), start = AssistantStart(demo = true))
        advanceUntilIdle()
        assertEquals(AssistantSource.ApiKey, none.state.value.source)
        assertEquals(AssistantSource.ApiKey, demo.state.value.source)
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
        val vm = vm()
        assistant.propose("ShowCost" to "false", "ChatTextSize" to "120", "LiveReads" to "true", "AppLock" to "true")
        vm.onEvent(AssistantEvent.Send("change things"))
        advanceUntilIdle()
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
        val vm = vm()
        vm.onEvent(AssistantEvent.Send("x"))
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.AcceptAll(false))
        vm.onEvent(AssistantEvent.Apply)
        advanceUntilIdle()
        assertTrue(vm.state.value.stage is AssistantStage.Review)
        vm.onEvent(AssistantEvent.Discard)
        advanceUntilIdle()
        assertEquals(AssistantStage.Idle, vm.state.value.stage)
        assertEquals(AppSettings(), settings.settings.value)
    }

    @Test
    fun `an adjustment continues the conversation and a new request starts another`() = runTest(main.testDispatcher) {
        val vm = vm()
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.Send("and smaller"))
        advanceUntilIdle()
        assertEquals(listOf(AiRole.User, AiRole.Assistant, AiRole.User), assistant.requests.last().messages.map { it.role })
        assertEquals(listOf("no costs", "and smaller"), vm.state.value.asked)

        vm.onEvent(AssistantEvent.Apply)
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.Send("something else"))
        advanceUntilIdle()
        assertEquals(listOf("something else"), assistant.requests.last().messages.map { it.text })
    }

    @Test
    fun `a failure keeps the proposal and can be tried again`() = runTest(main.testDispatcher) {
        val vm = vm()
        assistant.answer = { Result.failure(AssistantError.Network()) }
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        assertTrue(vm.state.value.error is AssistantError.Network)
        assertEquals(AssistantStage.Idle, vm.state.value.stage)

        assistant.propose("ShowCost" to "false")
        vm.onEvent(AssistantEvent.Retry)
        advanceUntilIdle()
        assertNull(vm.state.value.error)
        assertEquals(listOf("no costs"), vm.state.value.asked)
        val proposal = vm.review.proposal

        assistant.answer = { Result.success("I cannot do that") }
        vm.onEvent(AssistantEvent.Send("smaller"))
        advanceUntilIdle()
        assertTrue(vm.state.value.error is AssistantError.Unusable)
        assertEquals(proposal, vm.review.proposal)
    }

    @Test
    fun `stopping gives the words back`() = runTest(main.testDispatcher) {
        val vm = vm()
        val answer = CompletableDeferred<Result<String>>()
        assistant.answer = { answer.await() }
        vm.onEvent(AssistantEvent.Send("no costs"))
        advanceUntilIdle()
        assertEquals(AssistantStage.Asking, vm.state.value.stage)
        vm.onEvent(AssistantEvent.Stop)
        answer.complete(Result.success("{}"))
        advanceUntilIdle()
        assertEquals(AssistantStage.Idle, vm.state.value.stage)
        assertEquals("no costs", vm.state.value.input)
        assertTrue(vm.state.value.asked.isEmpty())
    }

    @Test
    fun `without a key or a model the words wait for the setup`() = runTest(main.testDispatcher) {
        assistant.setup.value = AssistantSetup()
        val vm = vm("bigger text")
        assertEquals("bigger text", vm.state.value.input)
        vm.onEvent(AssistantEvent.Send())
        advanceUntilIdle()
        assertTrue(vm.state.value.configuring)
        assertEquals("bigger text", vm.state.value.input)
        assertTrue(assistant.requests.isEmpty())
    }

    @Test
    fun `models are read when the picker opens and again after an error`() = runTest(main.testDispatcher) {
        assistant.modelsResult = Result.failure(AssistantError.Unauthorized())
        val vm = vm()
        vm.onEvent(AssistantEvent.PickModel(true))
        advanceUntilIdle()
        assertTrue(vm.state.value.models.getValue(AiProvider.OpenRouter).error is AssistantError.Unauthorized)

        assistant.modelsResult = Result.success(listOf(AiModel("a/b", "B")))
        vm.onEvent(AssistantEvent.PickModel(true))
        advanceUntilIdle()
        vm.onEvent(AssistantEvent.ModelSelected(vm.state.value.models.getValue(AiProvider.OpenRouter).models.single()))
        advanceUntilIdle()
        assertFalse(vm.state.value.pickingModel)
        assertEquals("a/b", vm.state.value.setup.model?.id)
    }
}

private class FakeAgentChats(name: String? = "Home") : AgentChats {
    override val server = MutableStateFlow(name)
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
    override suspend fun start(choices: AgentChoices, words: String, context: String): Result<String> {
        picked += choices
        started += words to context
        return result
    }
}

private class FakeAssistantRepository : AssistantRepository {
    private val model = AiModel("m", "Model")
    override val setup = MutableStateFlow(
        AssistantSetup(models = AiProvider.entries.associateWith { model }, keys = AiProvider.entries.toSet(), agreed = setOf(AiProvider.OpenRouter)),
    )
    val requests = mutableListOf<AiRequest>()
    var modelsResult: Result<List<AiModel>> = Result.success(listOf(model))
    var answer: suspend () -> Result<String> = { Result.success(json("ShowCost" to "false")) }

    fun propose(vararg changes: Pair<String, String>) {
        answer = { Result.success(json(*changes)) }
    }

    private fun json(vararg changes: Pair<String, String>) =
        """{"summary":"S","changes":[${changes.joinToString(",") { """{"setting":"${it.first}","value":"${it.second}","reason":"r"}""" }}]}"""

    override suspend fun selectSource(source: AssistantSource) = setup.update { it.copy(source = source) }
    override suspend fun agreeAgent() = setup.update { it.copy(agentAgreed = true) }
    override suspend fun hideShortcut() = setup.update { it.copy(shortcutHidden = true) }
    override suspend fun selectProvider(provider: AiProvider) = setup.update { it.copy(provider = provider) }
    override suspend fun selectModel(provider: AiProvider, model: AiModel) = setup.update { it.copy(models = it.models + (provider to model)) }
    override suspend fun saveKey(provider: AiProvider, key: String) = setup.update { it.copy(keys = it.keys + provider) }
    override suspend fun removeKey(provider: AiProvider) = setup.update { it.copy(keys = it.keys - provider) }
    override suspend fun useDictationKey(provider: AiProvider) = saveKey(provider, "")
    override suspend fun agree(provider: AiProvider) = setup.update { it.copy(agreed = it.agreed + provider) }
    override suspend fun models(provider: AiProvider) = modelsResult
    override suspend fun ask(provider: AiProvider, request: AiRequest): Result<String> {
        requests += request
        return answer()
    }
}
