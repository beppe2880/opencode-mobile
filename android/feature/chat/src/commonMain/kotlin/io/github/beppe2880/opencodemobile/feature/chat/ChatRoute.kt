package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.VoiceEngine
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextClipboard
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextShare
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copied
import io.github.beppe2880.opencodemobile.core.ui.text.asString
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_archive_undo
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_archived_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_no_speech
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_permission
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_export_saved
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_providers_error
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_restored_message
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_discarded
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_undo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

@Composable
fun ChatRoute(
    sessionId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showBack: Boolean = true,
    onOpenSession: (String) -> Unit = {},
    /** Replaces this chat with another session of the list (swipe). */
    onSwitchSession: (String) -> Unit = {},
    /** The session list drawer over the chat, pulled by a swipe when chosen in Settings; null where there is none. */
    sessionDrawer: SessionDrawerPull? = null,
    /** The swipe pulls [sessionDrawer] whatever the chat swipe chosen in Settings (wide windows). */
    drawerSwipe: Boolean = false,
    /** Opens a shell in the folder of the session. */
    onOpenTerminal: (String) -> Unit = {},
    /** Opens the terminal of Claude Code's sign-in in a folder. */
    onOpenTerminalLogin: (String) -> Unit = {},
    /** Opens a file read-only. */
    onOpenFile: (ViewedFile) -> Unit = {},
    onBrowseFiles: (directory: String) -> Unit = {},
    /** Signs in to the active server again after it rejected the saved credentials. */
    onSignInAgain: () -> Unit = {},
) {
    val viewModel: ChatViewModel = koinViewModel(key = "chat-$sessionId") { parametersOf(sessionId) }
    // Live shell output follows only the visible chat; suspended readers keep their cursor.
    LifecycleResumeEffect(viewModel) {
        viewModel.setChatVisible(true)
        onPauseOrDispose { viewModel.setChatVisible(false) }
    }
    // Each layout keeps its own chat state: one shown again takes up the search of the other.
    LaunchedEffect(viewModel) { viewModel.onEvent(ChatEvent.RestoreSearch) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(ChatEvent.Visible(true))
        onStopOrDispose { viewModel.onEvent(ChatEvent.Visible(false)) }
    }
    val snackbar = remember { SnackbarHostState() }
    val clipboard = rememberTextClipboard()
    val share = rememberTextShare()
    val imageExport = rememberImageExport()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val worktreePicker: WorktreePickerViewModel =
        koinViewModel(key = "worktrees-${viewModel.serverId}-$sessionId") { parametersOf(viewModel.serverId) }
    val worktreeState by worktreePicker.state.collectAsStateWithLifecycle()
    CollectEffect(worktreePicker.effect) { effect ->
        when (effect) {
            is WorktreePickerEffect.OpenSession -> onOpenSession(effect.sessionId)
            is WorktreePickerEffect.MoveSession -> viewModel.onEvent(ChatEvent.MoveWorktree(effect.directory))
        }
    }
    // Read ahead while the chat shows, so the picker opens with its list.
    LaunchedEffect(state.projectId, state.directory) {
        if (state.projectId.isNotBlank() && state.directory.isNotBlank()) {
            worktreePicker.onEvent(WorktreePickerEvent.Prefetch(state.projectId, state.directory))
        }
    }
    if (worktreeState.open) {
        WorktreePickerSheet(worktreeState, worktreePicker::onEvent, movePending = state.movingToWorktree != null)
    }
    // The running archive-undo snackbar, so a new one replaces only its own predecessor.
    var archiveUndoJob by remember { mutableStateOf<Job?>(null) }
    val export = rememberTranscriptExport(
        onReady = { viewModel.onEvent(ChatEvent.ExportReady) },
        onSaved = { scope.launch { snackbar.showSnackbar(getString(Res.string.chat_export_saved)) } },
        onFailure = { viewModel.onEvent(ChatEvent.ExportFailed) },
        onCancelled = { viewModel.onEvent(ChatEvent.ExportCancelled) },
        onProgress = { completed, total ->
            withContext(Dispatchers.Main.immediate) {
                viewModel.onEvent(ChatEvent.ExportFileProgress(completed, total))
            }
        },
    )
    val providerModel: ProviderConnectionViewModel = koinViewModel(key = "providers-$sessionId")
    val providerBrowser = LocalUriHandler.current
    LifecycleStartEffect(providerModel) {
        providerModel.onEvent(ProviderConnectionEvent.Visible(true))
        onStopOrDispose { providerModel.onEvent(ProviderConnectionEvent.Visible(false)) }
    }
    var providersOpen by remember(sessionId) { mutableStateOf(false) }
    var signingIn by rememberSaveable(sessionId) { mutableStateOf(false) }
    LaunchedEffect(viewModel) {
        // Back from the sign-in: its models may be there now.
        if (signingIn) viewModel.onEvent(ChatEvent.ProvidersConnected)
        signingIn = false
    }
    val providerState by providerModel.state.collectAsStateWithLifecycle()
    DisposableEffect(providerModel) {
        onDispose { providerModel.onEvent(ProviderConnectionEvent.Close) }
    }
    CollectEffect(providerModel.effect) { effect ->
        when (effect) {
            ProviderConnectionEffect.Connected -> viewModel.onEvent(ChatEvent.ProvidersConnected)
            ProviderConnectionEffect.Close -> providersOpen = false
            is ProviderConnectionEffect.OpenTerminalLogin -> {
                signingIn = true
                onOpenTerminalLogin(effect.directory)
            }
            is ProviderConnectionEffect.OpenBrowser -> {
                if (runCatching { providerBrowser.openUri(effect.url) }.isFailure) {
                    snackbar.showSnackbar(getString(Res.string.chat_providers_error))
                }
            }
        }
    }
    if (providersOpen) {
        ProviderConnectionSheet(providerState, providerModel::onEvent) {
            providerModel.onEvent(ProviderConnectionEvent.Close)
            providersOpen = false
        }
    }
    // The media gallery, over the chat; its ViewModel stays with the chat, so it opens again at once.
    var mediaOpen by rememberSaveable(sessionId) { mutableStateOf(false) }
    if (mediaOpen) {
        SessionMediaHost(
            sessionId = sessionId,
            serverId = viewModel.serverId,
            directory = state.directory,
            onDismiss = { mediaOpen = false },
            // The gallery stays open, so Back from the file returns to it.
            onOpenFile = onOpenFile,
            onShowInChat = { messageId, callId ->
                mediaOpen = false
                viewModel.onEvent(ChatEvent.ShowSource(messageId, callId))
            },
        )
    }
    // Per session: in list + detail the same route shows another session after a swipe.
    val listState = rememberSaveable(sessionId, saver = LazyListState.Saver) { LazyListState() }

    val inputs = rememberComposerInputs(viewModel, state, sessionId, snackbar)

    CollectEffect(viewModel.effect) { effect ->
        when (effect) {
            is ChatEffect.ExportTranscript -> export(effect.file, effect.save)
            ChatEffect.OpenProviders -> {
                providerModel.onEvent(ProviderConnectionEvent.Open(state.directory))
                providersOpen = true
            }
            is ChatEffect.ShowMessage -> snackbar.showSnackbar(effect.message.asString())
            is ChatEffect.ExportImages -> scope.launch {
                val ok = try {
                    imageExport(effect.images, effect.mode)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                viewModel.onEvent(ChatEvent.ImagesExported(ok))
                if (ok && effect.mode == ImageExportMode.Copy) snackbar.showSnackbar(getString(UiRes.string.oc_copied))
            }
            is ChatEffect.ShowArchiveUndo -> {
                // A stale effect (a slower toggle completing last) must not replace a newer
                // snackbar with an outdated message.
                if (viewModel.state.value.archived == effect.archived) {
                    // Its own coroutine: the snackbar must not hold up later effects. Cancelling
                    // it removes its own snackbar and leaves unrelated ones (errors, voice undo)
                    // alone, so a quick archive/restore cannot leave a stale Undo behind.
                    archiveUndoJob?.cancel()
                    archiveUndoJob = scope.launch {
                        val result = withTimeoutOrNull(viewModel.state.value.undoSeconds * 1_000L) {
                            snackbar.showSnackbar(
                                message = getString(
                                    if (effect.archived) Res.string.chat_archived_message else Res.string.chat_restored_message,
                                ),
                                actionLabel = getString(Res.string.chat_archive_undo),
                                duration = SnackbarDuration.Indefinite,
                            )
                        }
                        if (result == SnackbarResult.ActionPerformed && viewModel.state.value.archived == effect.archived) {
                            viewModel.onEvent(ChatEvent.SetArchived(!effect.archived))
                        }
                    }
                }
            }
            ChatEffect.NavigateBack -> onBack()
            ChatEffect.PromptSent -> {
                inputs.cancelDictation()
                listState.scrollToLatest()
            }
            ChatEffect.HideKeyboard -> {
                // Without the focus the message box opens the keyboard again on the next tap.
                focusManager.clearFocus()
                keyboard?.hide()
            }
            ChatEffect.BtwSent -> inputs.cancelDictation()
            is ChatEffect.OpenSession -> onOpenSession(effect.sessionId)
            is ChatEffect.SwitchSession -> onSwitchSession(effect.sessionId)
            is ChatEffect.OpenTerminal -> onOpenTerminal(effect.directory)
            is ChatEffect.OpenFile -> onOpenFile(effect.file)
            is ChatEffect.BrowseFiles -> onBrowseFiles(effect.directory)
            ChatEffect.OpenMedia -> {
                focusManager.clearFocus()
                keyboard?.hide()
                mediaOpen = true
            }
            ChatEffect.SignInAgain -> onSignInAgain()
        }
    }

    ChatScreen(
        externalOverlayOpen = providersOpen || worktreeState.open || mediaOpen,
        // Worktrees exist only in a repository: known from the branch line or the read-ahead project.
        onOpenWorktrees = if (
            state.projectId.isNotBlank() &&
            (state.folderChanges || (worktreeState.projectId == state.projectId && worktreeState.inventory?.vcs != null))
        ) {
            {
                focusManager.clearFocus()
                keyboard?.hide()
                worktreePicker.onEvent(WorktreePickerEvent.Open(state.projectId, state.directory))
            }
        } else {
            null
        },
        state = state,
        onEvent = viewModel::onEvent,
        onExportImages = imageExport,
        onCopy = { text ->
            scope.launch {
                clipboard.setText(text)
                snackbar.showSnackbar(getString(UiRes.string.oc_copied))
            }
        },
        modifier = modifier,
        onAttachPhoto = inputs.attachments::pickPhotos,
        onAttachFile = inputs.attachments::pickFiles,
        onTakePhoto = inputs.onTakePhoto,
        voice = inputs.voice,
        onDictate = inputs.onDictate,
        onVoice = inputs.onVoice,
        onHoldVoice = inputs.onHoldVoice,
        showBack = showBack,
        sessionDrawer = sessionDrawer,
        drawerSwipe = drawerSwipe,
        snackbarHostState = snackbar,
        listState = listState,
        onShare = share,
    )
}

internal class ComposerInputs(
    val attachments: AttachmentPicker,
    val cancelDictation: () -> Unit,
    val onTakePhoto: (() -> Unit)?,
    val voice: VoiceInput?,
    val onDictate: () -> Unit,
    val onVoice: (VoiceInputEvent) -> Unit,
    val onHoldVoice: () -> Unit,
)

@Composable
internal fun rememberComposerInputs(
    viewModel: ChatViewModel,
    state: ChatState,
    sessionId: String,
    snackbar: SnackbarHostState,
): ComposerInputs {
    val scope = rememberCoroutineScope()
    val attachments = rememberAttachmentPicker { read -> viewModel.onEvent(ChatEvent.ReadAttachments(read)) }
    val dictation = rememberDictation()
    val startDictation = {
        val typed = viewModel.state.value.draft
        dictation.start(
            onText = { spoken -> viewModel.onEvent(ChatEvent.DraftChanged(appendDictated(typed, spoken))) },
            onFailure = { failure ->
                val message = when (failure) {
                    DictationFailure.NoSpeech -> Res.string.chat_dictation_no_speech
                    DictationFailure.Permission -> Res.string.chat_dictation_permission
                    DictationFailure.Unavailable, DictationFailure.Other -> Res.string.chat_dictation_failed
                }
                scope.launch { snackbar.showSnackbar(getString(message)) }
            },
        )
    }
    // Cloud voice input: one recording per chat, sent to the provider chosen in Settings.
    val voiceModel: VoiceInputViewModel = koinViewModel(key = "voice-$sessionId")
    val voiceState by voiceModel.state.collectAsStateWithLifecycle()
    val cloud = voiceState.engine == VoiceEngine.Cloud
    // The recording goes on with the app in the background; leaving the chat ends it, and what
    // was said is still transcribed.
    DisposableEffect(voiceModel) {
        onDispose { voiceModel.onEvent(VoiceInputEvent.Stop) }
    }
    CollectEffect(voiceModel.effect) { effect ->
        when (effect) {
            VoiceInputEffect.NoSpeech -> snackbar.showSnackbar(getString(Res.string.chat_dictation_no_speech))
            // Its own coroutine: the snackbar stays while other effects arrive, and closes when undo is no longer possible.
            VoiceInputEffect.Discarded -> scope.launch {
                val message = getString(Res.string.chat_voice_discarded)
                val undo = getString(Res.string.chat_voice_undo)
                val result = withTimeoutOrNull(voiceModel.state.value.undoMs) {
                    snackbar.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Indefinite)
                }
                if (result == SnackbarResult.ActionPerformed) voiceModel.onEvent(VoiceInputEvent.Undo)
            }
        }
    }
    // Asked on the first tap of the microphone; when denied, the keyboard's own voice typing still works.
    val micPermission = rememberMicPermission { granted ->
        if (granted) {
            if (cloud) voiceModel.onEvent(VoiceInputEvent.Start) else startDictation()
        } else {
            scope.launch { snackbar.showSnackbar(getString(Res.string.chat_dictation_permission)) }
        }
    }
    val startCloud = { event: VoiceInputEvent ->
        if (!voiceModel.needsPermission || micPermission.granted()) voiceModel.onEvent(event) else micPermission.request()
    }

    return ComposerInputs(
        attachments = attachments,
        cancelDictation = { dictation.cancel() },
        onTakePhoto = if (attachments.canTakePhoto) attachments::takePhoto else null,
        voice = when {
            !state.dictation -> null
            cloud -> {
                val phase = voiceState.phase
                VoiceInput(
                    listening = phase is CloudVoicePhase.Recording,
                    level = 0f,
                    cloud = phase,
                    provider = voiceState.provider.label,
                    transcript = voiceState.transcript,
                    levels = voiceModel.level,
                    style = voiceState.style,
                    holdToRecord = voiceState.holdToRecord,
                )
            }
            dictation.available -> VoiceInput(dictation.listening, dictation.level)
            else -> null
        },
        onDictate = {
            when {
                cloud -> when (voiceState.phase) {
                    is CloudVoicePhase.Recording -> voiceModel.onEvent(VoiceInputEvent.Stop)
                    CloudVoicePhase.Transcribing -> Unit
                    else -> startCloud(VoiceInputEvent.Start)
                }
                dictation.listening -> dictation.stop()
                micPermission.granted() -> startDictation()
                else -> micPermission.request()
            }
        },
        onVoice = voiceModel::onEvent,
        // Without the permission yet, the dialog takes the press: after it a tap records.
        onHoldVoice = { startCloud(VoiceInputEvent.Hold) },
    )
}
