package io.github.beppe2880.opencodemobile.core.ui.selection

import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.foundation.text.selection.rememberSelectionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionMenuItem
import io.github.beppe2880.opencodemobile.core.domain.atHand
import io.github.beppe2880.opencodemobile.core.domain.onDevice
import io.github.beppe2880.opencodemobile.core.domain.underMore
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextClipboard
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextShare
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copy
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_file_share
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_ask
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_look_up
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_more
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_other_apps
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_select_all
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_settings
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_speak
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_stop
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_translate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A text action of an installed app, with the names Android gives to the action and to its app. */
data class InstalledTextAction(val action: AppTextAction, val label: String, val appName: String)

/** What this device can do with selected text. */
@Stable
internal interface PlatformTextActions {
    /** The actions that work here; [SelectionAction.OtherApps] where apps offer text actions. */
    val actions: List<SelectionAction>

    /** The text actions of the installed apps, kept up to date. */
    val apps: List<InstalledTextAction>

    fun open(app: AppTextAction, text: String)

    fun lookUp(text: String)

    fun translate(text: String)

    /** Reads [text] aloud in its language, replacing what is being read; [onDone] when it ends on its own. */
    fun speak(text: String, onDone: () -> Unit)

    fun stopSpeaking()
}

@Composable
internal expect fun rememberPlatformTextActions(): PlatformTextActions

/** One entry of the menu being shown. */
internal class SelectionEntry(
    val item: SelectionMenuItem,
    val label: String,
    /** The menu stays over the text: the action changes the selection or can be stopped. */
    val keepsMenu: Boolean,
    val run: () -> Unit,
)

/** The entries in sight, and those that open from the three dots. */
internal class SelectionEntries(val atHand: List<SelectionEntry>, val more: List<SelectionEntry> = emptyList()) {
    val all: List<SelectionEntry> get() = atHand + more

    /** What the menu looks like: it is drawn again only when this changes. */
    val look: List<Pair<String, String>> get() = atHand.map { it.item.id to it.label } + (SelectionAction.More.id to "") + more.map { it.item.id to it.label }

    /** Runs the entry of [item] on what is selected now: the text may have changed since the menu was built. */
    fun run(item: SelectionMenuItem) {
        all.firstOrNull { it.item == item }?.run?.invoke()
    }
}

/** A [state] container whose menu shows exactly [entries], in order; reading them observes their state. */
@Composable
internal expect fun PlatformSelectionContainer(
    state: SelectionState,
    entries: () -> SelectionEntries,
    modifier: Modifier,
    content: @Composable () -> Unit,
)

/** The menu over selected text everywhere in the app: what the user chose and what the device can do. */
@Stable
class SelectionMenu internal constructor(private val platform: PlatformTextActions, private val labels: Map<SelectionAction, String>) {
    var items: List<SelectionMenuItem> by mutableStateOf(SelectionAction.defaults)
        internal set

    /** The container whose text is being read aloud. */
    internal var speaking: SelectionState? by mutableStateOf(null)
        private set
    private var turn = 0

    /** The actions Settings offers on this device. */
    val actions: List<SelectionAction> get() = platform.actions

    val apps: List<InstalledTextAction> get() = platform.apps

    fun label(item: SelectionMenuItem): String = when (item) {
        is SelectionAction -> labels.getValue(item)
        is AppTextAction -> apps.firstOrNull { it.action == item }?.label.orEmpty()
    }

    internal fun speak(source: SelectionState, text: String) {
        val current = ++turn
        speaking = source
        platform.speak(text) { if (turn == current) speaking = null }
    }

    /** Stops reading the text of [source]; of any container when null. */
    internal fun stopSpeaking(source: SelectionState? = null) {
        if (speaking == null || (source != null && speaking !== source)) return
        turn++
        speaking = null
        platform.stopSpeaking()
    }

    internal fun open(app: AppTextAction, text: String) = platform.open(app, text)

    internal fun lookUp(text: String) = platform.lookUp(text)

    internal fun translate(text: String) = platform.translate(text)
}

/** Provided by the app shell; null in previews, where the menu only copies. */
val LocalSelectionMenu = staticCompositionLocalOf<SelectionMenu?> { null }

/** Takes the text "Ask" was tapped on; null where there is no chat to ask in, and the menu has no Ask. */
val LocalAskAboutSelection = staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Opens the setting of the menu; null where Settings cannot open, and the menu has no way to it. */
val LocalOpenSelectionSettings = staticCompositionLocalOf<(() -> Unit)?> { null }

/** Gives the [content] the menu with the [items] chosen in Settings. */
@Composable
fun ProvideSelectionMenu(items: List<SelectionMenuItem>, content: @Composable () -> Unit) {
    val platform = rememberPlatformTextActions()
    val labels = SelectionAction.entries.associateWith { stringResource(it.labelRes) }
    val menu = remember(platform, labels) { SelectionMenu(platform, labels) }
    menu.items = items
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { menu.stopSpeaking() }
    CompositionLocalProvider(LocalSelectionMenu provides menu, content = content)
}

/** Whether this platform has the action; a device can still miss what it needs, such as a voice (see [SelectionMenu.actions]). */
expect val SelectionAction.supported: Boolean

val SelectionAction.labelRes: StringResource
    get() = when (this) {
        SelectionAction.Copy -> Res.string.oc_copy
        SelectionAction.Ask -> Res.string.oc_selection_ask
        SelectionAction.LookUp -> Res.string.oc_selection_look_up
        SelectionAction.Translate -> Res.string.oc_selection_translate
        SelectionAction.SelectAll -> Res.string.oc_selection_select_all
        SelectionAction.More -> Res.string.oc_selection_more
        SelectionAction.Settings -> Res.string.oc_selection_settings
        SelectionAction.Share -> Res.string.oc_file_share
        SelectionAction.Speak -> Res.string.oc_selection_speak
        SelectionAction.OtherApps -> Res.string.oc_selection_other_apps
    }

/**
 * Selectable text with the app's own menu (see [SelectionMenu]): use it instead of Compose's
 * `SelectionContainer`. The selected text comes from the [SelectionState], so only Copy touches the clipboard.
 */
@Composable
fun OcSelectionContainer(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSelectionState()
    val menu = LocalSelectionMenu.current
    val ask by rememberUpdatedState(LocalAskAboutSelection.current)
    val openSettings by rememberUpdatedState(LocalOpenSelectionSettings.current)
    val clipboard = rememberTextClipboard()
    val share = rememberTextShare()
    val scope = rememberCoroutineScope()
    val copyLabel = stringResource(Res.string.oc_copy)
    val stopLabel = stringResource(Res.string.oc_selection_stop)

    fun copy(text: String) {
        scope.launch { clipboard.setText(text) }
        state.clear()
    }

    fun entry(menu: SelectionMenu, item: SelectionMenuItem, text: String): SelectionEntry? {
        fun of(keepsMenu: Boolean = false, label: String = menu.label(item), run: () -> Unit) = SelectionEntry(item, label, keepsMenu, run)
        return when (item) {
            SelectionAction.Copy -> of { copy(text) }
            SelectionAction.Ask -> ask?.let { ask ->
                of {
                    state.clear()
                    ask(text)
                }
            }
            SelectionAction.LookUp -> of { menu.lookUp(text) }
            SelectionAction.Translate -> of { menu.translate(text) }
            SelectionAction.SelectAll -> if (state.allSelected()) null else of(keepsMenu = true) { state.selectAll() }
            SelectionAction.Share -> of { share(text.take(MAX_SENT_LENGTH)) }
            SelectionAction.Speak ->
                if (menu.speaking === state) of(keepsMenu = true, label = stopLabel) { menu.stopSpeaking(state) }
                else of(keepsMenu = true) { menu.speak(state, text) }
            is AppTextAction -> of { menu.open(item, text.take(MAX_SENT_LENGTH)) }
            SelectionAction.Settings -> openSettings?.let { open -> of { open() } }
            // Where the menu is cut in two, and the place of the apps themselves.
            SelectionAction.More, SelectionAction.OtherApps -> null
        }
    }

    val entries = remember(state, menu, clipboard, share, copyLabel, stopLabel) {
        {
            val text = state.selectedTexts.joinToString("\n") { it.text }
            when {
                text.isEmpty() -> SelectionEntries(emptyList())
                menu == null -> SelectionEntries(listOf(SelectionEntry(SelectionAction.Copy, copyLabel, keepsMenu = false) { copy(text) }))
                else -> {
                    val items = menu.items.onDevice(menu.actions, menu.apps.map { it.action })
                    // While it reads, Stop is at hand wherever Speak is.
                    val first = listOf(SelectionAction.Speak).filter { menu.speaking === state && it in items.underMore() }
                    SelectionEntries(
                        atHand = (first + items.atHand()).mapNotNull { entry(menu, it, text) },
                        more = (items.underMore() - first.toSet()).mapNotNull { entry(menu, it, text) },
                    )
                }
            }
        }
    }
    PlatformSelectionContainer(state, entries, modifier, content)

    if (menu != null) {
        val speaking by remember(menu, state) { derivedStateOf { menu.speaking === state } }
        if (speaking) {
            // Dropping the selection stops the voice, and so does leaving the screen.
            LaunchedEffect(menu, state) {
                snapshotFlow { state.selectedTexts.isEmpty() }.first { it }
                menu.stopSpeaking(state)
            }
            DisposableEffect(menu, state) { onDispose { menu.stopSpeaking(state) } }
        }
    }
}

private fun SelectionState.allSelected(): Boolean = getSelectableTexts().sumOf { it.length } == selectedTexts.sumOf { it.length }

/** What another app receives at most: Android refuses larger messages between apps, and its own text views cut there too. */
private const val MAX_SENT_LENGTH = 100_000

/** [text] in pieces of at most [max] characters for a voice that takes no more at once, cut at spaces where there are any. */
internal fun speechChunks(text: String, max: Int): List<String> {
    val chunks = mutableListOf<String>()
    var rest = text.trim()
    while (rest.length > max) {
        val space = rest.substring(0, max + 1).indexOfLast { it.isWhitespace() }
        val end = if (space > 0) space else max
        chunks += rest.substring(0, end)
        rest = rest.substring(end).trimStart()
    }
    if (rest.isNotEmpty()) chunks += rest
    return chunks
}
