package io.github.beppe2880.opencodemobile.feature.terminal

import androidx.lifecycle.viewModelScope
import io.github.beppe2880.opencodemobile.core.domain.CatalogRepository
import io.github.beppe2880.opencodemobile.core.domain.ClaudeCodeLogin
import io.github.beppe2880.opencodemobile.core.domain.IntegrationRepository
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsRepository
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsStatus
import io.github.beppe2880.opencodemobile.core.domain.ServerRepository
import io.github.beppe2880.opencodemobile.core.domain.SettingsRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalFontRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalLink
import io.github.beppe2880.opencodemobile.core.domain.TerminalRepository
import io.github.beppe2880.opencodemobile.core.domain.TerminalUpdate
import io.github.beppe2880.opencodemobile.core.domain.chosen
import io.github.beppe2880.opencodemobile.core.mvi.BaseViewModel
import io.github.beppe2880.opencodemobile.core.ui.text.toUiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

class TerminalViewModel(
    directory: String,
    private val terminals: TerminalRepository,
    private val settings: SettingsRepository,
    private val timelines: TerminalTimelines = TerminalTimelines(),
    private val fonts: TerminalFontRepository = TerminalFontRepository.InMemory(),
    private val nerdFonts: NerdFontsRepository = NerdFontsRepository.None,
    /** Runs Claude Code's sign-in instead of a shell, see [ClaudeCodeLogin]; [integrations] and [catalog] then finish it. */
    login: Boolean = false,
    private val integrations: IntegrationRepository? = null,
    private val catalog: CatalogRepository? = null,
    private val servers: ServerRepository? = null,
) : BaseViewModel<TerminalState, TerminalEvent, TerminalEffect>(TerminalState(directory, login = login)) {

    private val input = Channel<ByteArray>(Channel.UNLIMITED)
    private val size = MutableStateFlow<Pair<Int, Int>?>(null)
    private val terminalVisible = MutableStateFlow(true)

    /** The attach reader waits on it before every connection, so a hidden terminal talks to the server only to resume. */
    fun setTerminalVisible(visible: Boolean) {
        terminalVisible.value = visible
    }

    /** The screen the shell draws on; kept here so it survives configuration changes. */
    val surface = WebSurface(send = { input.trySend(it) }, onResize = ::onResize, onModifiersUsed = ::clearTransients)

    private var session: Job? = null
    private var terminalId: String? = null

    init {
        open()
        updateState { it.copy(fullscreen = settings.settings.value.terminalFullscreenByDefault) }
        viewModelScope.launch {
            settings.settings.map { BarKeys.fromSettings(it.terminalKeys) to it.terminalOpenKeyboard }.distinctUntilChanged()
                .collect { (rows, openKeyboard) -> updateState { it.copy(keyRows = rows, openKeyboard = openKeyboard) } }
        }
        viewModelScope.launch {
            combine(
                settings.settings.distinctUntilChangedBy { it.terminalFont to it.terminalFontFile },
                nerdFonts.status.map { it == NerdFontsStatus.Ready }.distinctUntilChanged(),
            ) { chosen, icons -> TerminalFonts(fonts.chosen(chosen), if (icons) nerdFonts.read() else null) }
                .collect { read -> updateState { it.copy(fonts = read) } }
        }
        viewModelScope.launch {
            combine(nerdFonts.status, nerdFonts.offered) { status, offered -> status.takeIf { offered && !login && it != NerdFontsStatus.Ready } }
                .collect { offer -> updateState { it.copy(nerdFontsOffer = offer) } }
        }
        viewModelScope.launch {
            state.map { modifierMask(it) }.distinctUntilChanged().collect(surface::setModifiers)
        }
    }

    private fun onResize(columns: Int, rows: Int) {
        size.value = columns to rows
        terminalId?.let { timelines[it] = surface.timeline() }
    }

    private fun clearTransients() = updateState { state ->
        state.copy(modifiers = state.modifiers.filterValues { it == ModifierState.Locked })
    }

    override fun onEvent(event: TerminalEvent) {
        when (event) {
            is TerminalEvent.Press -> press(event.key)
            is TerminalEvent.Paste -> if (event.text.isNotEmpty()) surface.paste(event.text)
            is TerminalEvent.EditKeys -> updateState { it.copy(editingKeys = event.open) }
            is TerminalEvent.SaveKeys -> saveKeys(BarKeys.toSettings(event.rows))
            TerminalEvent.ResetKeys -> saveKeys(null)
            TerminalEvent.Retry -> open()
            is TerminalEvent.Fullscreen -> updateState { it.copy(fullscreen = event.enabled) }
            TerminalEvent.Restart -> {
                terminalId?.let(timelines::remove)
                // A new PTY starts at the server default, not the previous shell's fitted size.
                size.value = null
                surface.reset()
                open()
            }
            TerminalEvent.AskClose -> updateState { it.copy(confirmClose = true) }
            TerminalEvent.DismissClose -> updateState { it.copy(confirmClose = false) }
            TerminalEvent.ConfirmClose -> closeTerminal()
            TerminalEvent.DownloadNerdFonts -> nerdFonts.download()
            TerminalEvent.DismissNerdFonts -> nerdFonts.dismissOffer()
            // An unfinished sign-in is not kept for later.
            TerminalEvent.Back -> if (currentState.login) closeTerminal() else sendEffect(TerminalEffect.NavigateBack)
        }
    }

    @OptIn(FlowPreview::class)
    private fun open() {
        session?.cancel()
        surface.setLive(false)
        updateState { it.copy(link = TerminalLink.Connecting, error = null, loginFailed = false) }
        session = viewModelScope.launch {
            val directory = currentState.directory
            val opened = if (currentState.login) terminals.run(directory, ClaudeCodeLogin.program) else terminals.open(directory)
            val terminal = opened.getOrElse { error ->
                updateState { it.copy(error = error.toUiText()) }
                return@launch
            }
            val firstOpen = terminalId == null
            terminalId = terminal.id
            updateState { it.copy(title = terminal.title) }
            if (!terminal.created && firstOpen) {
                // Reopened: replay at the sizes of the earlier visit, or at the page's own size.
                timelines[terminal.id]?.let(surface::replayAt) ?: surface.fitBeforeReplay()
            }
            val resizing = launch {
                val sizes = size.filterNotNull()
                // The first size goes out at once: until the shell gets it, it keeps
                // drawing for the server's initial size while the page shows another.
                merge(sizes.take(1), sizes.drop(1).debounce(RESIZE_DEBOUNCE_MILLIS)).collectLatest { (columns, rows) ->
                    terminals.resize(directory, terminal.id, columns, rows)
                }
            }
            try {
                terminals.attach(directory, terminal.id, input.receiveAsFlow(), terminalVisible).collect { update ->
                    when (update) {
                        is TerminalUpdate.Output -> surface.write(update.text)
                        is TerminalUpdate.Link -> onLink(update.state)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateState { it.copy(error = e.toUiText()) }
            } finally {
                resizing.cancel()
            }
        }
    }

    private fun onLink(link: TerminalLink) {
        if (link == TerminalLink.Exited) terminalId?.let(timelines::remove)
        surface.setLive(link == TerminalLink.Connected)
        updateState { it.copy(link = link) }
        if (link == TerminalLink.Exited && currentState.login) finishLogin()
    }

    private fun finishLogin() {
        val integrations = integrations ?: return
        if (currentState.checkingLogin) return
        updateState { it.copy(checkingLogin = true) }
        viewModelScope.launch {
            val signedIn = integrations.finishClaudeCodeLogin(currentState.directory).getOrDefault(false)
            servers?.activeServer?.value?.let { catalog?.invalidateModels(it.id) }
            updateState { it.copy(checkingLogin = false, loginFailed = !signedIn) }
            if (signedIn) sendEffect(TerminalEffect.SignedIn)
        }
    }

    private fun closeTerminal() {
        updateState { it.copy(confirmClose = false) }
        // Exited or never opened: only leave.
        val id = terminalId.takeIf { currentState.link != TerminalLink.Exited }
        viewModelScope.launch {
            if (id != null) {
                terminals.close(currentState.directory, id).onFailure { error ->
                    sendEffect(TerminalEffect.ShowMessage(error.toUiText()))
                    return@launch
                }
            }
            session?.cancel()
            terminalId?.let(timelines::remove)
            sendEffect(TerminalEffect.NavigateBack)
        }
    }

    private fun press(key: BarKey) {
        when (key) {
            is BarKey.Modifier -> updateState { state ->
                state.copy(modifiers = state.modifiers + (key.modifier to state.modifier(key.modifier).next()))
            }
            is BarKey.Special -> {
                surface.key(key.key, modifierMask(currentState))
                clearTransients()
            }
            is BarKey.Text -> {
                val codePoints = key.text.codePointList()
                if (codePoints.size == 1) {
                    surface.character(codePoints[0], modifierMask(currentState))
                    clearTransients()
                } else if (currentState.link == TerminalLink.Connected) {
                    // Macros go to the shell as they are, not as a bracketed paste.
                    input.trySend(key.text.encodeToByteArray())
                }
            }
            // Read from the clipboard by the screen and delivered as TerminalEvent.Paste.
            BarKey.Paste -> Unit
        }
    }

    private fun saveKeys(rows: List<List<String>>?) {
        viewModelScope.launch { settings.update { it.copy(terminalKeys = rows) } }
    }

    private fun modifierMask(state: TerminalState): Int = state.modifiers
        .filterValues { it != ModifierState.Off }
        .keys.fold(0) { mask, modifier -> mask or modifier.mask }

    override fun onCleared() = surface.close()

    private companion object {
        const val RESIZE_DEBOUNCE_MILLIS = 150L
    }
}
