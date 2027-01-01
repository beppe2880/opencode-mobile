package io.github.beppe2880.opencodemobile.core.data.assistant

import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.Settings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantMigrationTest {
    private val dictation = mapOf("key_openai" to "voice", "key_openrouter" to "voice")
    private val keys = MapSettings().apply {
        listOf("openrouter", "openai", "anthropic").forEach { putString("assistant_key_$it", "old") }
        dictation.forEach { (key, value) -> putString(key, value) }
    }
    private val prefs = MapSettings().apply {
        putBoolean("assistant_agent_agreed", true)
        putString("assistant_source", "ApiKey")
        putString("assistant_provider", "OpenAI")
        putString("assistant_agreed", "OpenAI")
        putString("assistant_model_openai", "m")
        putString("assistant_model_name_openai", "M")
    }

    private fun savedKeys() = keys.keys.associateWith { keys.getStringOrNull(it) }

    @Test
    fun `upgrade deletes only assistant keys and keeps dictation and agent consent`() = runBlocking {
        repeat(2) { assertTrue(removeAssistantKeys(prefs) { keys }) }
        assertEquals(dictation, savedKeys())
        assertEquals(setOf("assistant_agent_agreed", "assistant_keys_removed"), prefs.keys)
        assertTrue(PreferencesAssistantRepository(prefs).agentAgreed.value)
    }

    @Test
    fun `secure storage that cannot be opened stops nothing and the next start tries again`() {
        assertFalse(removeAssistantKeys(prefs) { error("Keystore is not available") })
        assertEquals(5, keys.keys.size)
        assertTrue(removeAssistantKeys(prefs) { keys })
        assertEquals(dictation, savedKeys())
    }

    @Test
    fun `a removal that fails halfway is finished by the next start`() {
        val stored = keys
        val failing = object : Settings by stored {
            override fun remove(key: String) = if (key.endsWith("openai")) error("Keychain error -25308") else stored.remove(key)
        }
        assertFalse(removeAssistantKeys(prefs) { failing })
        assertEquals(dictation.keys + setOf("assistant_key_openai", "assistant_key_anthropic"), keys.keys)
        assertTrue(removeAssistantKeys(prefs) { keys })
        assertEquals(dictation, savedKeys())
    }

    @Test
    fun `once done the secure storage is not opened again`() {
        removeAssistantKeys(prefs) { keys }
        assertTrue(removeAssistantKeys(prefs) { error("Opened again") })
    }

    @Test
    fun `the consent survives a restart`() = runBlocking {
        val fresh = MapSettings()
        assertFalse(PreferencesAssistantRepository(fresh).agentAgreed.value)
        PreferencesAssistantRepository(fresh).agreeAgent()
        assertTrue(PreferencesAssistantRepository(fresh).agentAgreed.value)
    }
}
