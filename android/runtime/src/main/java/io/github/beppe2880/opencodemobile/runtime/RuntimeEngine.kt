package io.github.beppe2880.opencodemobile.runtime

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What runs the service: the bundled Bun build, or Debian under PRoot from the add-on. */
enum class RuntimeEngine { NATIVE, DEBIAN }

/** The engine the next start uses, kept across restarts; [RuntimeEngine.NATIVE] until the user picks another. */
class EnginePreference(load: () -> String?, private val save: (String) -> Unit) {
    private val _engine = MutableStateFlow(parse(load()))
    val engine: StateFlow<RuntimeEngine> = _engine.asStateFlow()

    /** Stores [engine]; false when it was already selected. */
    @Synchronized
    fun select(engine: RuntimeEngine): Boolean {
        if (_engine.value == engine) return false
        save(engine.name)
        _engine.value = engine
        return true
    }

    companion object {
        private const val KEY = "engine"

        fun parse(value: String?): RuntimeEngine = RuntimeEngine.entries.firstOrNull { it.name == value } ?: RuntimeEngine.NATIVE

        fun from(preferences: SharedPreferences) = EnginePreference(
            load = { preferences.getString(KEY, null) },
            save = { value -> preferences.edit { putString(KEY, value) } },
        )
    }
}
