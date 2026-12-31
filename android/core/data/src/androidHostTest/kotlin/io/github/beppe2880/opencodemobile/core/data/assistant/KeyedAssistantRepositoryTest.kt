package io.github.beppe2880.opencodemobile.core.data.assistant

import com.russhwolf.settings.MapSettings
import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import io.github.beppe2880.opencodemobile.core.domain.AssistantSetup
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.network.AssistantClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyedAssistantRepositoryTest {

    private val server = MockWebServer().apply { start() }
    private val keys = MapSettings()
    private val prefs = MapSettings()
    private val dictation = MutableStateFlow<Set<SttProvider>>(emptySet())
    private fun repository() =
        KeyedAssistantRepository(keys, prefs, AssistantClient({ server.url("/v1").toString() }), dictation, CoroutineScope(Dispatchers.Unconfined))

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `upgrade deletes only assistant keys and keeps dictation and agent consent`() {
        for (provider in AiProvider.entries) keys.putString(KeyedAssistantRepository.keyName(provider), "old")
        keys.putString("key_openai", "voice")
        keys.putString("key_openrouter", "voice")
        prefs.putBoolean("assistant_agent_agreed", true)
        prefs.putString("assistant_source", "ApiKey")
        repeat(2) { removeAssistantKeys(keys, prefs) }
        assertEquals(setOf("key_openai", "key_openrouter"), keys.keys)
        assertEquals("voice", keys.getStringOrNull("key_openai"))
        assertEquals("voice", keys.getStringOrNull("key_openrouter"))
        assertEquals(setOf("assistant_agent_agreed"), prefs.keys)
    }

    @Test
    fun `the setup survives a restart and keys stay in the secure store`() = runBlocking {
        val repository = repository()
        assertEquals(AssistantSetup(), repository.setup.value)
        repository.selectProvider(AiProvider.Anthropic)
        repository.saveKey(AiProvider.Anthropic, "  sk-secret ")
        repository.selectModel(AiProvider.Anthropic, AiModel("c", "C"))
        repository.agree(AiProvider.Anthropic)

        val setup = repository().setup.value
        assertEquals(repository.setup.value, setup)
        assertTrue(setup.ready)
        assertEquals(setOf(AiProvider.Anthropic), setup.agreed)
        assertEquals("sk-secret", keys.getStringOrNull("assistant_key_anthropic"))
        assertFalse(prefs.keys.any { "sk-secret" in prefs.getString(it, "") })

        repository.saveKey(AiProvider.Anthropic, " ")
        assertTrue(keys.keys.isEmpty())
        assertFalse(repository.setup.value.ready)
    }

    @Test
    fun `a dictation key is only offered until the user agrees`() = runBlocking {
        keys.putString("key_openai", "sk-dictation")
        dictation.value = setOf(SttProvider.OpenAI, SttProvider.Groq)
        val repository = repository()
        repository.selectProvider(AiProvider.OpenAI)
        assertEquals(setOf(AiProvider.OpenAI), repository.setup.value.dictationKeys)
        assertFalse(repository.setup.value.hasKey)
        assertTrue(repository.models(AiProvider.OpenAI).exceptionOrNull() is AssistantError.NoKey)
        assertEquals(0, server.requestCount)

        repository.useDictationKey(AiProvider.OpenAI)
        assertTrue(repository.setup.value.hasKey)
        assertEquals(emptySet<AiProvider>(), repository.setup.value.dictationKeys)

        // Removed here, it stays for dictation, and is offered again.
        repository.removeKey(AiProvider.OpenAI)
        assertEquals("sk-dictation", keys.getStringOrNull("key_openai"))
        assertEquals(setOf(AiProvider.OpenAI), repository.setup.value.dictationKeys)
        dictation.value = emptySet()
        assertEquals(emptySet<AiProvider>(), repository.setup.value.dictationKeys)
    }

    @Test
    fun `asking needs a key and a model`() = runBlocking {
        val repository = repository()
        val request = AiRequest("", emptyList(), "{}")
        assertTrue(repository.ask(AiProvider.OpenRouter, request).exceptionOrNull() is AssistantError.NoKey)
        repository.saveKey(AiProvider.OpenRouter, "k")
        assertTrue(repository.ask(AiProvider.OpenRouter, request).exceptionOrNull() is AssistantError.NoModel)
        assertEquals(0, server.requestCount)

        repository.selectModel(AiProvider.OpenRouter, AiModel("a/b", "B"))
        server.enqueue(MockResponse().setBody("""{"choices":[{"finish_reason":"stop","message":{"content":"{}"}}]}"""))
        assertEquals("{}", repository.ask(AiProvider.OpenRouter, request).getOrNull())
        assertEquals("Bearer k", server.takeRequest().getHeader("Authorization"))
    }
}
