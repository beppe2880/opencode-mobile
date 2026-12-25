package io.github.beppe2880.opencodemobile.core.ui.selection

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.uikit.LocalUIView
import androidx.compose.ui.uikit.utils.CMPEditMenuCustomAction
import androidx.compose.ui.uikit.utils.CMPEditMenuView
import io.github.beppe2880.opencodemobile.core.domain.AppTextAction
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction
import io.github.beppe2880.opencodemobile.core.ui.platform.topViewController
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_selection_more
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import org.jetbrains.compose.resources.stringResource
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.setActive
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSNumber
import platform.NaturalLanguage.NLLanguageRecognizer
import platform.UIKit.UIReferenceLibraryViewController
import platform.UIKit.UIView
import platform.darwin.NSObject

/**
 * Shows Apple's translation of a text. Only SwiftUI can open it (iOS 17.4 and later), so the app's
 * Swift code sets this before the first screen; null where the system has none.
 */
var systemTranslation: ((String) -> Unit)? = null

actual val SelectionAction.supported: Boolean
    get() = when (this) {
        SelectionAction.OtherApps -> false
        SelectionAction.Translate -> systemTranslation != null
        else -> true
    }

/**
 * Compose 1.12 gives a `SelectionContainer` on iOS a menu with Copy and Select all only, and its
 * items cannot be extended (`isNewContextMenuEnabled` is off there). It asks [LocalTextToolbar] to
 * show it, so this one shows the chosen entries in Compose's own edit menu view instead.
 */
@Composable
internal actual fun PlatformSelectionContainer(
    state: SelectionState,
    entries: () -> SelectionEntries,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val view = LocalUIView.current
    val density = LocalDensity.current.density
    val moreLabel = stringResource(Res.string.oc_selection_more)
    val toolbar = remember(view, state) { SelectionToolbar(view) }
    SideEffect {
        toolbar.entries = entries
        toolbar.density = density
        toolbar.moreLabel = moreLabel
    }
    LaunchedEffect(toolbar, entries) {
        // "Speak" becomes "Stop" while the menu may be open.
        snapshotFlow { entries().look }.collect { toolbar.refresh() }
    }
    DisposableEffect(toolbar) { onDispose { toolbar.hide() } }
    CompositionLocalProvider(LocalTextToolbar provides toolbar) { SelectionContainer(state, modifier, content) }
}

/**
 * One menu for every selectable text, as Compose has: its views share the menu they show, so one
 * of them going away would close the menu of another. Only the toolbar in [menuOwner] closes it.
 */
@OptIn(ExperimentalForeignApi::class)
private val menu by lazy { CMPEditMenuView().apply { userInteractionEnabled = false } }
private var menuOwner: SelectionToolbar? = null

@OptIn(ExperimentalForeignApi::class)
private class SelectionToolbar(private val container: UIView) : TextToolbar {
    var entries: () -> SelectionEntries = { SelectionEntries(emptyList()) }
    var density = 1f
    var moreLabel = ""

    private var shown = emptyList<Pair<String, String>>()

    /** "More" was tapped: iOS has no three dots here, so the same menu comes back with the other entries. */
    private var more = false

    /** Kept while the menu is the same: iOS presents it again whenever they are other objects. */
    private var actions = emptyList<CMPEditMenuCustomAction>()
    private var target: Rect? = null

    override val status: TextToolbarStatus get() = if (target == null) TextToolbarStatus.Hidden else TextToolbarStatus.Shown

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {
        target = rect
        val current = entries()
        if (current.all.isEmpty()) return close()
        menuOwner = this
        val look = lookOf(current)
        if (look != shown) {
            shown = look
            actions = page(current).map { entry ->
                CMPEditMenuCustomAction(entry.label) {
                    // Back to the first actions for the next menu: Stop is there while it reads.
                    more = false
                    entries().run(entry.item)
                }
            }
            if (!more && current.more.isNotEmpty()) {
                actions = actions + CMPEditMenuCustomAction(moreLabel) {
                    more = true
                    refresh()
                }
            }
        }
        if (menu.superview != container) container.addSubview(menu)
        menu.setFrame(container.bounds)
        menu.showEditMenuAtRect(
            targetRect = CGRectMake(
                (rect.left / density).toDouble(),
                (rect.top / density).toDouble(),
                (rect.width / density).toDouble(),
                (rect.height / density).toDouble(),
            ),
            copy = null,
            cut = null,
            paste = null,
            select = null,
            selectAll = null,
            customActions = actions,
        )
    }

    /** Shows the menu again when its entries changed while it was requested. */
    fun refresh() {
        val rect = target ?: return
        if (lookOf(entries()) != shown) showMenu(rect, null, null, null, null)
    }

    private fun page(entries: SelectionEntries) = if (more) entries.more else entries.atHand

    private fun lookOf(entries: SelectionEntries) = listOf("page" to more.toString()) + entries.look

    override fun hide() {
        target = null
        more = false
        close()
    }

    private fun close() {
        if (menuOwner !== this) return
        menuOwner = null
        menu.hideEditMenu()
        menu.removeFromSuperview()
    }
}

@Composable
internal actual fun rememberPlatformTextActions(): PlatformTextActions {
    val actions = remember { IosTextActions() }
    DisposableEffect(actions) { onDispose { actions.stopSpeaking() } }
    return actions
}

@OptIn(ExperimentalForeignApi::class)
private class IosTextActions : PlatformTextActions {
    override val actions = SelectionAction.entries.filter { it.supported }

    override val apps = emptyList<InstalledTextAction>()

    private val synthesizer = AVSpeechSynthesizer()
    private var onDone: (() -> Unit)? = null

    /** The synthesizer keeps its delegate only weakly. */
    private val delegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
            val done = onDone ?: return
            onDone = null
            releaseAudio()
            done()
        }
    }

    init {
        synthesizer.delegate = delegate
    }

    override fun open(app: AppTextAction, text: String) = Unit

    override fun lookUp(text: String) {
        topViewController()?.presentViewController(UIReferenceLibraryViewController(term = text.trim()), animated = true, completion = null)
    }

    override fun translate(text: String) {
        systemTranslation?.invoke(text)
    }

    override fun speak(text: String, onDone: () -> Unit) {
        stopSpeaking()
        this.onDone = onDone
        // The default category keeps quiet with the silent switch on.
        AVAudioSession.sharedInstance().apply {
            setCategory(AVAudioSessionCategoryPlayback, null)
            setActive(true, null)
        }
        val utterance = AVSpeechUtterance(string = text)
        languageOf(text)?.let { AVSpeechSynthesisVoice.voiceWithLanguage(it) }?.let { utterance.voice = it }
        synthesizer.speakUtterance(utterance)
    }

    override fun stopSpeaking() {
        if (onDone == null) return
        onDone = null
        synthesizer.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        releaseAudio()
    }

    /** Lets the music of another app go on. */
    private fun releaseAudio() {
        AVAudioSession.sharedInstance().setActive(false, AVAudioSessionSetActiveOptionNotifyOthersOnDeactivation, null)
    }

    /** The language of [text], when iOS is sure enough of it: the device's own would misread the others. */
    private fun languageOf(text: String): String? {
        val recognizer = NLLanguageRecognizer()
        recognizer.processString(text.take(LANGUAGE_SAMPLE))
        val (language, confidence) = recognizer.languageHypothesesWithMaximum(1u).entries.firstOrNull() ?: return null
        return (language as? String)?.takeIf { ((confidence as? NSNumber)?.doubleValue ?: 0.0) >= LANGUAGE_CONFIDENCE }
    }
}

private const val LANGUAGE_SAMPLE = 500
private const val LANGUAGE_CONFIDENCE = 0.5
