package io.github.beppe2880.opencodemobile.feature.terminal

import androidx.compose.runtime.Immutable
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsStatus
import io.github.beppe2880.opencodemobile.core.domain.TerminalFont
import io.github.beppe2880.opencodemobile.core.domain.TerminalLink
import io.github.beppe2880.opencodemobile.core.ui.text.UiText

/** The font of the terminal and the Nerd Fonts [symbols] for the characters it does not have, null without them. */
class TerminalFonts(val font: TerminalFont, val symbols: ByteArray?)

@Immutable
data class TerminalState(
    val directory: String,
    val title: String = "",
    val link: TerminalLink = TerminalLink.Connecting,
    /** Opening the terminal failed; nothing is attached. */
    val error: UiText? = null,
    /** Rows of the key bar above the keyboard, as the user arranged them. */
    val keyRows: List<List<BarKey>> = BarKeys.Default,
    /** Entering the terminal shows the on-screen keyboard (setting). */
    val openKeyboard: Boolean = true,
    /** What to draw with; null while the files are read. */
    val fonts: TerminalFonts? = null,
    /** The download of the Nerd Fonts icons offered above the terminal; null when there is nothing to offer. */
    val nerdFontsOffer: NerdFontsStatus? = null,
    /** Title bar and system bars hidden; starts from the terminalFullscreenByDefault setting. */
    val fullscreen: Boolean = false,
    /** Modifiers of the key bar, also applied to keys typed on the keyboard. */
    val modifiers: Map<TermModifier, ModifierState> = emptyMap(),
    val editingKeys: Boolean = false,
    val confirmClose: Boolean = false,
    /** This terminal only signs in to Claude Code. */
    val login: Boolean = false,
    /** Claude Code's command ended: the server checks the sign-in. */
    val checkingLogin: Boolean = false,
    val loginFailed: Boolean = false,
) {
    fun modifier(modifier: TermModifier): ModifierState = modifiers[modifier] ?: ModifierState.Off
}

sealed interface TerminalEvent {
    /** A key of the bar; [BarKey.Paste] arrives as [Paste] with the clipboard text. */
    data class Press(val key: BarKey) : TerminalEvent
    data class Paste(val text: String) : TerminalEvent
    data class EditKeys(val open: Boolean) : TerminalEvent
    data class SaveKeys(val rows: List<List<BarKey>>) : TerminalEvent
    data object ResetKeys : TerminalEvent
    data object Retry : TerminalEvent
    data class Fullscreen(val enabled: Boolean) : TerminalEvent

    /** After the shell exited: start a new one in the same folder. */
    data object Restart : TerminalEvent
    data object AskClose : TerminalEvent
    data object DismissClose : TerminalEvent
    data object ConfirmClose : TerminalEvent
    data object Back : TerminalEvent
    data object DownloadNerdFonts : TerminalEvent
    data object DismissNerdFonts : TerminalEvent
}

sealed interface TerminalEffect {
    data class ShowMessage(val message: UiText) : TerminalEffect
    data object NavigateBack : TerminalEffect

    /** Signed in to Claude Code and its provider is connected. */
    data object SignedIn : TerminalEffect
}
