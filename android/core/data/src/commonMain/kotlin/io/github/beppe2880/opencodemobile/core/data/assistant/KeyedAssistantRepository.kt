package io.github.beppe2880.opencodemobile.core.data.assistant

import com.russhwolf.settings.Settings
import io.github.beppe2880.opencodemobile.core.data.stt.CloudSpeechToTextRepository
import io.github.beppe2880.opencodemobile.core.domain.AiModel
import io.github.beppe2880.opencodemobile.core.domain.AiProvider
import io.github.beppe2880.opencodemobile.core.domain.AiRequest
import io.github.beppe2880.opencodemobile.core.domain.AssistantError
import io.github.beppe2880.opencodemobile.core.domain.AssistantRepository
import io.github.beppe2880.opencodemobile.core.domain.AssistantSetup
import io.github.beppe2880.opencodemobile.core.domain.AssistantSource
import io.github.beppe2880.opencodemobile.core.domain.SttProvider
import io.github.beppe2880.opencodemobile.core.network.AssistantClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The assistant's provider, model and consent in [prefs], its API keys in [keys]: the secure
 * storage of the dictation keys (EncryptedSharedPreferences / Keychain, never backed up), under
 * names of their own. A dictation key is only read to copy it, once the user agreed.
 */
internal class KeyedAssistantRepository(
    private val keys: Settings,
    private val prefs: Settings,
    private val client: AssistantClient,
    /** The dictation providers with a saved key. */
    private val dictation: StateFlow<Set<SttProvider>>,
    scope: CoroutineScope,
) : AssistantRepository {

    private val mutex = Mutex()
    private val _setup = MutableStateFlow(read())
    override val setup: StateFlow<AssistantSetup> = _setup.asStateFlow()

    init {
        scope.launch { dictation.collect { _setup.update { it.withDictation() } } }
    }

    private fun read(): AssistantSetup {
        val agreed = prefs.getString(AGREED, "").split(',')
        return AssistantSetup(
            source = prefs.getStringOrNull(SOURCE).let { name -> AssistantSource.entries.firstOrNull { it.name == name } } ?: AssistantSource.Agent,
            agentAgreed = prefs.getBoolean(AGENT_AGREED, false),
            shortcutHidden = prefs.getBoolean(SHORTCUT_HIDDEN, false),
            provider = prefs.getStringOrNull(PROVIDER).let { name -> AiProvider.entries.firstOrNull { it.name == name } } ?: AiProvider.OpenRouter,
            models = AiProvider.entries.mapNotNull { provider ->
                val id = prefs.getStringOrNull(modelKey(provider)) ?: return@mapNotNull null
                provider to AiModel(id, prefs.getString(modelNameKey(provider), id))
            }.toMap(),
            keys = AiProvider.entries.filter { keys.hasKey(keyName(it)) }.toSet(),
            agreed = AiProvider.entries.filter { it.name in agreed }.toSet(),
        ).withDictation()
    }

    private fun AssistantSetup.withDictation() =
        copy(dictationKeys = AiProvider.entries.filter { it !in keys && it.dictation != null && it.dictation in dictation.value }.toSet())

    override suspend fun selectSource(source: AssistantSource) = change({ prefs.putString(SOURCE, source.name) }) { it.copy(source = source) }
    override suspend fun agreeAgent() = change({ prefs.putBoolean(AGENT_AGREED, true) }) { it.copy(agentAgreed = true) }
    override suspend fun hideShortcut() = change({ prefs.putBoolean(SHORTCUT_HIDDEN, true) }) { it.copy(shortcutHidden = true) }

    override suspend fun selectProvider(provider: AiProvider) = change({ prefs.putString(PROVIDER, provider.name) }) { it.copy(provider = provider) }

    override suspend fun selectModel(provider: AiProvider, model: AiModel) = change({
        prefs.putString(modelKey(provider), model.id)
        prefs.putString(modelNameKey(provider), model.name)
    }) { it.copy(models = it.models + (provider to model)) }

    override suspend fun saveKey(provider: AiProvider, key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return removeKey(provider)
        change({ keys.putString(keyName(provider), trimmed) }) { it.copy(keys = it.keys + provider) }
    }

    override suspend fun removeKey(provider: AiProvider) = change({ keys.remove(keyName(provider)) }) { it.copy(keys = it.keys - provider) }

    override suspend fun useDictationKey(provider: AiProvider) {
        val from = provider.dictation ?: return
        val key = withContext(Dispatchers.IO) { keys.getStringOrNull(CloudSpeechToTextRepository.keyName(from)) } ?: return
        saveKey(provider, key)
    }

    override suspend fun agree(provider: AiProvider) =
        change({ prefs.putString(AGREED, (_setup.value.agreed + provider).joinToString(",") { it.name }) }) { it.copy(agreed = it.agreed + provider) }

    private suspend fun change(store: () -> Unit, transform: (AssistantSetup) -> AssistantSetup) = mutex.withLock {
        withContext(Dispatchers.IO) { store() }
        _setup.update { transform(it).withDictation() }
    }

    private suspend fun key(provider: AiProvider): String? = withContext(Dispatchers.IO) { keys.getStringOrNull(keyName(provider)) }

    override suspend fun models(provider: AiProvider): Result<List<AiModel>> = failures {
        val key = key(provider)
        // OpenRouter's list is public.
        if (key == null && provider != AiProvider.OpenRouter) throw AssistantError.NoKey()
        client.models(provider, key)
    }

    override suspend fun ask(provider: AiProvider, request: AiRequest): Result<String> = failures {
        val key = key(provider) ?: throw AssistantError.NoKey()
        val model = _setup.value.models[provider] ?: throw AssistantError.NoModel()
        client.ask(provider, key, model.id, request)
    }

    private inline fun <T> failures(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: AssistantError) {
        Result.failure(e)
    }

    companion object {
        private const val SOURCE = "assistant_source"
        private const val AGENT_AGREED = "assistant_agent_agreed"
        private const val SHORTCUT_HIDDEN = "assistant_shortcut_hidden"
        private const val PROVIDER = "assistant_provider"
        private const val AGREED = "assistant_agreed"
        private fun modelKey(provider: AiProvider) = "assistant_model_" + provider.name.lowercase()
        private fun modelNameKey(provider: AiProvider) = "assistant_model_name_" + provider.name.lowercase()

        fun keyName(provider: AiProvider) = "assistant_key_" + provider.name.lowercase()
    }
}
