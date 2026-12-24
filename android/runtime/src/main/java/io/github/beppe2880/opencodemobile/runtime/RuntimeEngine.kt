package io.github.beppe2880.opencodemobile.runtime

import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What runs the service: the bundled Bun build, or Debian under PRoot from the add-on. */
enum class RuntimeEngine { NATIVE, DEBIAN }

/** The engine the next start uses: the user's choice, kept across restarts, or [recommended] until they make one. */
class EnginePreference(
    load: () -> String?,
    private val save: (String) -> Unit,
    private val recommended: () -> RuntimeEngine = { RuntimeEngine.NATIVE },
) {
    private var chosen: RuntimeEngine? = parse(load())
    private val _engine = MutableStateFlow(chosen ?: recommended())
    val engine: StateFlow<RuntimeEngine> = _engine.asStateFlow()

    /** The user picked the native engine, so nothing should lead them to Debian. */
    val nativeChosen: Boolean get() = chosen == RuntimeEngine.NATIVE

    /** Stores [engine]; false when it was already selected. */
    @Synchronized
    fun select(engine: RuntimeEngine): Boolean {
        if (_engine.value == engine) return false
        chosen = engine
        save(engine.name)
        _engine.value = engine
        return true
    }

    /** Follows [recommended] again, after the add-on came or went; a choice of the user stays. */
    @Synchronized
    fun refresh() {
        if (chosen == null) _engine.value = recommended()
    }

    companion object {
        private const val KEY = "engine"

        fun parse(value: String?): RuntimeEngine? = RuntimeEngine.entries.firstOrNull { it.name == value }

        fun from(preferences: SharedPreferences, recommended: () -> RuntimeEngine) = EnginePreference(
            load = { preferences.getString(KEY, null) },
            save = { value -> preferences.edit { putString(KEY, value) } },
            recommended = recommended,
        )
    }
}
