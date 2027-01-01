package io.github.beppe2880.opencodemobile.core.data.assistant

import com.russhwolf.settings.Settings

private const val REMOVED = "assistant_keys_removed"

/**
 * Deletes what "Ask AI" saved while it could ask a provider directly, up to 0.28: its API keys and
 * the choices around them. Dictation keeps its keys in the same secure storage: those stay.
 * Storage that cannot be opened or changed never stops the app: false, and the next start tries again.
 */
internal fun removeAssistantKeys(prefs: Settings, openKeys: () -> Settings): Boolean {
    try {
        if (prefs.getBoolean(REMOVED, false)) return true
        val keys = openKeys()
        for (provider in listOf("openrouter", "openai", "anthropic")) {
            keys.remove("assistant_key_$provider")
            prefs.remove("assistant_model_$provider")
            prefs.remove("assistant_model_name_$provider")
        }
        listOf("assistant_source", "assistant_provider", "assistant_agreed").forEach(prefs::remove)
        prefs.putBoolean(REMOVED, true)
        return true
    } catch (_: Exception) {
        return false
    }
}
