package io.github.beppe2880.opencodemobile.core.ui.selection

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextLanguage
import androidx.annotation.RequiresApi
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

actual val SelectionAction.supported: Boolean get() = this != SelectionAction.LookUp

private data class EntryKey(val id: String)

/**
 * Compose's own items (Copy, Select all, every app's action, Android's suggestions) make room for
 * the chosen ones: Compose always puts them before the added items, whatever the order asked for.
 */
@Composable
internal actual fun PlatformSelectionContainer(
    state: SelectionState,
    entries: () -> List<SelectionEntry>,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val menu = remember(entries) {
        Modifier
            .filterTextContextMenuComponents { it.key is EntryKey }
            .appendTextContextMenuComponents {
                entries().forEach { entry ->
                    item(key = EntryKey(entry.item.id), label = entry.label) {
                        entry.run()
                        if (!entry.keepsMenu) close()
                    }
                }
            }
    }
    SelectionContainer(state, modifier.then(menu), content)
}

@Composable
internal actual fun rememberPlatformTextActions(): PlatformTextActions {
    val context = LocalContext.current
    val actions = remember(context) { AndroidTextActions(context) }
    var resumes by remember { mutableIntStateOf(0) }
    // An app installed meanwhile shows up when the user comes back.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    LaunchedEffect(actions, resumes) { actions.refresh() }
    DisposableEffect(actions) { onDispose { actions.close() } }
    return actions
}

private class AndroidTextActions(private val context: Context) : PlatformTextActions {
    private var canSpeak by mutableStateOf(false)

    override var apps: List<InstalledTextAction> by mutableStateOf(emptyList())
        private set

    override val actions: List<SelectionAction>
        get() = SelectionAction.entries.filter { it.supported && (it != SelectionAction.Speak || canSpeak) }

    private val voice = AndroidVoice(context)

    suspend fun refresh() {
        val (found, speaks) = withContext(Dispatchers.IO) {
            context.packageManager.textActions(context) to
                context.packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0).isNotEmpty()
        }
        apps = found
        canSpeak = speaks
    }

    override fun open(app: AppTextAction, text: String) {
        val intent = processText()
            .setClassName(app.packageName, app.activity)
            .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Uninstalled since the menu was built: the next resume drops it.
        } catch (_: SecurityException) {
            // The app closed its action to others in an update.
        }
    }

    override fun lookUp(text: String) = Unit

    override fun speak(text: String, onDone: () -> Unit) = voice.speak(text, onDone)

    override fun stopSpeaking() = voice.stop()

    fun close() = voice.close()
}

private fun processText() = Intent(Intent.ACTION_PROCESS_TEXT).setType("text/plain")

private fun PackageManager.textActions(context: Context): List<InstalledTextAction> = queryIntentActivities(processText(), 0)
    .map { it to it.activityInfo }
    .filter { (_, activity) ->
        activity.exported && activity.packageName != context.packageName &&
            (activity.permission == null || context.checkSelfPermission(activity.permission) == PackageManager.PERMISSION_GRANTED)
    }
    .map { (info, activity) ->
        InstalledTextAction(
            action = AppTextAction(activity.packageName, activity.name),
            label = info.loadLabel(this).toString(),
            appName = activity.applicationInfo.loadLabel(this).toString(),
        )
    }

/** The phone's text to speech, started the first time something is read. */
private class AndroidVoice(private val context: Context) {
    private val scope: CoroutineScope = MainScope()
    private val main = Handler(Looper.getMainLooper())
    private var engine: TextToSpeech? = null
    private var ready = false
    private var job: Job? = null
    private var pending: (() -> Unit)? = null
    private var turn = 0

    fun speak(text: String, onDone: () -> Unit) {
        stop()
        val current = ++turn
        fun done() {
            if (turn == current) onDone()
        }
        job = scope.launch {
            val language = withContext(Dispatchers.Default) { if (Build.VERSION.SDK_INT >= 29) languageOf(text) else null }
            withEngine(onFailure = ::done) { tts ->
                val spoken = language?.takeIf { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
                    ?: Locale.getDefault().takeIf { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
                if (spoken != null) tts.language = spoken
                val chunks = speechChunks(text, TextToSpeech.getMaxSpeechInputLength())
                val last = "$current/${chunks.lastIndex}"
                tts.setOnUtteranceProgressListener(
                    object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) = Unit

                        override fun onDone(utteranceId: String?) {
                            if (utteranceId == last) main.post(::done)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            main.post(::done)
                        }
                    },
                )
                chunks.forEachIndexed { index, chunk -> tts.speak(chunk, TextToSpeech.QUEUE_ADD, null, "$current/$index") }
            }
        }
    }

    fun stop() {
        turn++
        job?.cancel()
        pending = null
        engine?.stop()
    }

    fun close() {
        stop()
        scope.cancel()
        engine?.shutdown()
        engine = null
        ready = false
    }

    private fun withEngine(onFailure: () -> Unit, block: (TextToSpeech) -> Unit) {
        val started = engine
        if (started != null && ready) return block(started)
        pending = { engine?.takeIf { ready }?.let(block) ?: onFailure() }
        if (started != null) return
        engine = TextToSpeech(context.applicationContext) { status ->
            main.post {
                ready = status == TextToSpeech.SUCCESS
                val waiting = pending
                pending = null
                waiting?.invoke()
                // Tried again from scratch the next time.
                if (!ready) {
                    engine?.shutdown()
                    engine = null
                }
            }
        }
    }

    /** The language of [text], when Android is sure enough of it: the phone's own would misread the others. */
    @RequiresApi(29)
    private fun languageOf(text: String): Locale? {
        val classifier = context.getSystemService(TextClassificationManager::class.java)?.textClassifier ?: return null
        val found = runCatching { classifier.detectLanguage(TextLanguage.Request.Builder(text.take(LANGUAGE_SAMPLE)).build()) }.getOrNull() ?: return null
        if (found.localeHypothesisCount == 0) return null
        val best = found.getLocale(0)
        return best.toLocale().takeIf { found.getConfidenceScore(best) >= LANGUAGE_CONFIDENCE }
    }
}

private const val LANGUAGE_SAMPLE = 500
private const val LANGUAGE_CONFIDENCE = 0.5f
