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
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextLanguage
import androidx.annotation.RequiresApi
import androidx.compose.foundation.text.contextmenu.builder.item
import androidx.compose.foundation.text.contextmenu.modifier.appendTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
import androidx.compose.foundation.text.contextmenu.provider.LocalTextContextMenuToolbarProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuDataProvider
import androidx.compose.foundation.text.contextmenu.provider.TextContextMenuProvider
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

actual val SelectionAction.supported: Boolean get() = this != SelectionAction.LookUp && this != SelectionAction.Translate

private data class EntryKey(val id: String)

/**
 * Compose shows this menu in Android's floating toolbar, but asks for every item in sight; the
 * same toolbar shown from here keeps the others behind the three dots ([SelectionToolbar]). A mouse
 * opens Compose's own list instead, where the chosen entries take the place of its items.
 */
@Composable
internal actual fun PlatformSelectionContainer(
    state: SelectionState,
    entries: () -> SelectionEntries,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val toolbar = remember(view, entries) { SelectionToolbar(view, entries) }
    val menu = remember(toolbar) {
        Modifier
            .onGloballyPositioned { toolbar.coordinates = it }
            .filterTextContextMenuComponents { it.key is EntryKey }
            .appendTextContextMenuComponents {
                entries().all.forEach { entry ->
                    item(key = EntryKey(entry.item.id), label = entry.label) {
                        entry.run()
                        if (!entry.keepsMenu) close()
                    }
                }
            }
    }
    CompositionLocalProvider(LocalTextContextMenuToolbarProvider provides toolbar) {
        SelectionContainer(state, modifier.then(menu), content)
    }
}

private class SelectionToolbar(private val view: View, private val entries: () -> SelectionEntries) : TextContextMenuProvider {
    /** Set again, as the same object, whenever the container moves. */
    var coordinates: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())

    override suspend fun showTextContextMenu(dataProvider: TextContextMenuDataProvider): Unit = coroutineScope {
        val closed = CompletableDeferred<Unit>()
        fun bounds(): Rect = coordinates?.takeIf { it.isAttached }?.let { dataProvider.contentBounds(it).translate(it.positionInRoot()) } ?: Rect.Zero
        val callback = object : ActionMode.Callback2() {
            private var shown: List<Pair<String, String>>? = null

            override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                fill(menu)
                return menu.size() > 0
            }

            override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = fill(menu)

            override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean = false

            override fun onDestroyActionMode(mode: ActionMode) {
                closed.complete(Unit)
            }

            override fun onGetContentRect(mode: ActionMode, view: View?, outRect: android.graphics.Rect) {
                val rect = bounds()
                outRect.set(rect.left.roundToInt(), rect.top.roundToInt(), rect.right.roundToInt(), rect.bottom.roundToInt())
            }

            /** Whether the menu changed. */
            private fun fill(menu: Menu): Boolean {
                val current = entries()
                if (current.look == shown) return false
                shown = current.look
                menu.clear()
                current.all.forEachIndexed { index, entry ->
                    menu.add(Menu.NONE, index + 1, index, entry.label).apply {
                        setShowAsAction(if (index < current.atHand.size) MenuItem.SHOW_AS_ACTION_ALWAYS else MenuItem.SHOW_AS_ACTION_NEVER)
                        setOnMenuItemClickListener {
                            entries().run(entry.item)
                            if (!entry.keepsMenu) closed.complete(Unit)
                            true
                        }
                    }
                }
                return true
            }
        }
        val mode = view.startActionMode(callback, ActionMode.TYPE_FLOATING) ?: return@coroutineScope
        val updates = launch {
            launch { snapshotFlow { entries().look }.collect { mode.invalidate() } }
            snapshotFlow { bounds() }.collect { mode.invalidateContentRect() }
        }
        try {
            closed.await()
        } finally {
            updates.cancel()
            mode.finish()
        }
    }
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

    override fun translate(text: String) = Unit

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
