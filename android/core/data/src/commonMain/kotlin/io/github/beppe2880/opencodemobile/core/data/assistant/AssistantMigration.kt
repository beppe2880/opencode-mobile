package io.github.beppe2880.opencodemobile.core.data.assistant

import com.russhwolf.settings.Settings

/** The keychain is shared with dictation. Never clear it or remove a dictation key. */
internal fun removeAssistantKeys(keys: Settings, prefs: Settings) {
    for (provider in listOf("openrouter", "openai", "anthropic")) {
        keys.remove("assistant_key_$provider")
        prefs.remove("assistant_model_$provider")
        prefs.remove("assistant_model_name_$provider")
    }
    prefs.remove("assistant_source")
    prefs.remove("assistant_provider")
    prefs.remove("assistant_agreed")
}
