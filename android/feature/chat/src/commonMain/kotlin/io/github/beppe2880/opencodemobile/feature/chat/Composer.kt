package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.automirrored.outlined.ShortText
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptDelivery
import io.github.beppe2880.opencodemobile.core.domain.SettingsPart
import io.github.beppe2880.opencodemobile.core.domain.VoiceRecordingStyle
import io.github.beppe2880.opencodemobile.core.ui.components.LocalEditMode
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcPulsingDot
import io.github.beppe2880.opencodemobile.core.ui.components.OcRoundIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSpinner
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.components.editable
import io.github.beppe2880.opencodemobile.core.ui.components.exposeTestTags
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_cancel
import io.github.beppe2880.opencodemobile.feature.chat.resources.attach_captioned
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_btw_ask
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_close_preview
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_composer_placeholder
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_composer_placeholder_model
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_listening
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_start
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_stop
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_open_image
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_paste_copied_image
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_paste_dismiss
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_queue
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_remove_attachment
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_send
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_shell_hint
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_shell_hint_in
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_steer
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_stop
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_cancel
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_discard
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_address
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_microphone
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_network
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_no_key
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_provider
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_rate_limited
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_too_large
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_error_unauthorized
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_record
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_recording
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_retry
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_stop
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_voice_transcribing
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Bottom composer card: attachments, text input, agent + model selectors, send / stop. */
@Composable
internal fun Composer(
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachFile: () -> Unit,
    onPaste: (() -> Unit)? = null,
    /** An image copied a moment ago, offered above the text. */
    clipboardImage: ClipboardImageOffer? = null,
    modifier: Modifier = Modifier,
    voice: VoiceInput? = null,
    onDictate: () -> Unit = {},
    onVoice: (VoiceInputEvent) -> Unit = {},
    /** The microphone is held down to record (hold to record); release and slide go to [onVoice]. */
    onHoldVoice: () -> Unit = {},
    /** Takes a photo for an attachment; null where there is no camera. */
    onTakePhoto: (() -> Unit)? = null,
    /** Where the box stands between writing and reading. */
    motion: ComposerMotion = remember { ComposerMotion() },
) {
    val c = OcTheme.colors
    val haptics = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val cloud = voice?.cloud
    // A light tick when a cloud recording starts and when it ends.
    val recording = cloud is CloudVoicePhase.Recording
    var wasRecording by remember { mutableStateOf(recording) }
    LaunchedEffect(recording) {
        if (recording != wasRecording) {
            wasRecording = recording
            haptics.performHapticFeedback(if (recording) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        }
    }
    // The time stays on the recorder while it turns into "Transcribing…".
    var lastElapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(cloud) { if (cloud is CloudVoicePhase.Recording) lastElapsed = cloud.elapsedMs }
    val elapsedMs = (cloud as? CloudVoicePhase.Recording)?.elapsedMs ?: lastElapsed
    val levels = voice?.levels
    val level: () -> Float = remember(levels) { { levels?.value ?: 0f } }
    var holdCancel by remember { mutableStateOf(false) }
    val box = when {
        voice?.inBox != true -> BoxMode.Editor
        cloud is CloudVoicePhase.Recording -> if (cloud.held) BoxMode.Held else BoxMode.Recorder
        else -> BoxMode.Transcribing
    }
    val covered = voice.coversBox
    val stripShown = cloud != null && cloud != CloudVoicePhase.Idle && (voice.style == VoiceRecordingStyle.Compact || cloud is CloudVoicePhase.Failed)
    val settle = remember(motion, box, stripShown, cloud is CloudVoicePhase.Failed) { ComposerSettle(motion.height, reducedMotion) }
    LaunchedEffect(settle) {
        launch { motion.recorder.follow(covered, settle.instant) }
        launch { motion.held.follow(box == BoxMode.Held, settle.instant) }
        settle.run()
    }
    // The recorder fades out as it was.
    var lastCover by remember { mutableStateOf(BoxMode.Recorder) }
    if (covered && lastCover != box) lastCover = box
    val recorderShown by remember(motion) { derivedStateOf { motion.recorder.value > 0f } }
    val heldShown by remember(motion) { derivedStateOf { motion.held.value > 0f } }
    // The outline takes the selected agent's color, like the agent dot in the selector.
    val agentColor = animateColorAsState(
        if (state.agentColorOutline) c.agents.forAgent(state.agent ?: state.agents.firstOrNull()?.id ?: "build") else c.borderStrong,
        label = "composer_outline",
    )
    // A quote from the transcript or an undone prompt: the cursor waits after it with the keyboard open.
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val oneLine = motion.reading == ComposerReading.OneLine
    // On one line the selectors fold away: the text itself says which model is asked.
    val asked = state.model?.takeIf { oneLine }?.let { model -> state.modelLabel?.let { modelButtonText(model, it).name } }
    val agentName = (state.agent ?: state.agents.firstOrNull()?.id)?.replaceFirstChar { it.uppercase() }
    // The outline's color says the agent, which screen readers hear with the field.
    val fieldDescription: (String) -> String = { text -> listOfNotNull(text, agentName.takeIf { oneLine }).joinToString(", ") }
    val placeholder = if (asked == null) {
        stringResource(Res.string.chat_composer_placeholder)
    } else {
        stringResource(Res.string.chat_composer_placeholder_model, asked)
    }
    LaunchedEffect(state.composerFocus) {
        if (state.composerFocus > 0) {
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    val quoteStyle = remember(c) { QuoteOutputTransformation(SpanStyle(color = c.textMuted)) }
    // Pasting a screenshot, or inserting a clipboard image from the keyboard, attaches it.
    val contentReceiver = rememberComposerContentReceiver { read ->
        clipboardImage?.dismiss()
        onEvent(ChatEvent.ReadAttachments(read))
    }
    // On iOS the field's own edit menu also gets a "Paste image" item.
    val pasteMenu = rememberComposerPasteMenu(onPaste)
    // The field owns the text and its selection; the ViewModel follows what it reports.
    val text = rememberTextFieldState(state.draft)
    // Reported texts the draft has not come back with yet, oldest first. A draft among
    // them is the field's own typing arriving late: replacing the text with it would drop
    // what was typed since. Any other draft is a rewrite by the ViewModel (picked mention
    // or command, reverted prompt, send) and replaces the text, cursor at the end.
    val reported = remember { ArrayDeque<String>() }
    LaunchedEffect(state.draft) {
        val echo = reported.indexOf(state.draft)
        if (echo >= 0) {
            repeat(echo + 1) { reported.removeFirst() }
            return@LaunchedEffect
        }
        reported.clear()
        if (text.text.toString() != state.draft) {
            text.edit {
                replace(0, length, state.draft)
                placeCursorAtEnd()
            }
        }
    }
    val draft by rememberUpdatedState(state.draft)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }
            .distinctUntilChanged()
            .collect {
                if (it != draft) {
                    reported.addLast(it)
                    onEvent(ChatEvent.DraftChanged(it))
                }
            }
    }
    // A cloud transcript goes where the cursor is, ready to edit; it is never sent by itself.
    voice?.transcript?.let { pending ->
        LaunchedEffect(pending.id) {
            val (spoken, cursor) = insertSpoken(text.text.toString(), text.selection.min, text.selection.max, pending.text)
            text.edit {
                replace(0, length, spoken)
                placeCursorBeforeCharAt(cursor)
            }
            onVoice(VoiceInputEvent.TranscriptInserted(pending.id))
        }
    }
    // The placeholder is a decoration of the field, like the decoration box it replaces.
    val decorator = remember(placeholder, c, motion) {
        object : TextFieldDecorator {
            @Composable
            override fun Decoration(innerTextField: @Composable () -> Unit) {
                Box(
                    Modifier.offset { IntOffset(motion.textShift, 0) },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (text.text.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textFaint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            }
        }
    }
    val extras: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = (state.running || state.btwMode) && (state.draft.isNotBlank() || state.reviewDraft.isNotEmpty()) && (!state.isShell || state.isBtw),
            enter = OcTheme.motion.expand(),
            exit = OcTheme.motion.collapse(),
        ) {
            DeliveryToggle(state, onEvent)
        }
        AnimatedVisibility(visible = state.isShell, enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) { ShellHint(state.directory) }
        if (state.reviewDraft.isNotEmpty()) ReviewDraftCard(state.reviewDraft, state.directory, onEvent)
        if (state.uploads.isNotEmpty()) {
            AttachmentChips(
                state.uploads,
                onRemove = { onEvent(ChatEvent.RemoveAttachment(it)) },
                onPreview = { onEvent(ChatEvent.PreviewAttachment(it)) },
            )
        }
        AnimatedVisibility(visible = state.imagesUnsupported, enter = OcTheme.motion.expand(), exit = OcTheme.motion.collapse()) {
            ImagesUnsupportedNotice(
                state.modelLabel?.name.orEmpty(),
                onChange = { onEvent(ChatEvent.ModelSheet(true)) },
                modifier = Modifier.padding(top = OcSpacing.xs, end = OcSpacing.sm),
            )
        }
        state.attachMenu?.let { menu ->
            AttachMenuSheet(
                menu,
                onDismiss = { onEvent(ChatEvent.AttachMenuOpen(false)) },
                onCamera = onTakePhoto,
                onPhotos = onAttachPhoto,
                onFiles = onAttachFile,
                onPaste = onPaste,
                onRecent = { onEvent(ChatEvent.AttachRecent(it.messageId, it.index)) },
            )
        }
        val unsupportedModel = state.modelLabel?.name?.takeIf { state.imagesUnsupported }
        if (state.pickedImages.isNotEmpty()) {
            AttachmentPreviewDialog(
                state.pickedImages,
                state.composerImages,
                opened = null,
                unsupportedModel,
                onEvent,
                onClose = { onEvent(ChatEvent.DiscardPickedImages) },
                closeLabel = stringResource(Res.string.attach_cancel),
                onAdd = { onEvent(ChatEvent.AddPickedImages) },
            )
        } else {
            state.attachmentPreview?.let { opened ->
                AttachmentPreviewDialog(
                    state.uploads,
                    state.composerImages,
                    opened,
                    unsupportedModel,
                    onEvent,
                    onClose = { onEvent(ChatEvent.CloseAttachmentPreview) },
                    closeLabel = stringResource(Res.string.chat_close_preview),
                )
            }
        }
        AnimatedVisibility(
            visible = clipboardImage?.available == true && !state.isBtw && box == BoxMode.Editor,
            // With the voice the whole box moves at once, and the chip takes or leaves its room in it.
            enter = if (settle.running) OcTheme.motion.fadeIn else OcTheme.motion.expand(),
            exit = if (settle.running) ExitTransition.None else OcTheme.motion.collapse(),
        ) {
            CopiedImageChip(onPaste = { clipboardImage?.paste() }, onDismiss = { clipboardImage?.dismiss() })
        }
    }
    val field: @Composable () -> Unit = {
        // The text stays under the recorder, so its focus and the keyboard do too.
        val hidden = box != BoxMode.Editor
        ComposerField(
            held = box == BoxMode.Held,
            text = {
                BasicTextField(
                    state = text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minHeight { motion.fieldHeight.roundToPx() }
                        .focusRequester(focus)
                        .semantics { contentDescription = fieldDescription(placeholder) }
                        .then(contentReceiver)
                        .then(pasteMenu)
                        .testTag("chat_composer_field"),
                    inputTransformation = if (hidden) IgnoreTyping else null,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textBase),
                    cursorBrush = SolidColor(c.bgAccent),
                    outputTransformation = quoteStyle,
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 1, maxHeightInLines = 6),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    decorator = decorator,
                )
            },
            textModifier = Modifier.coveredBy(motion.held).then(if (hidden) Modifier.clearAndSetSemantics { } else Modifier),
            recorder = {
                if (box == BoxMode.Held || heldShown) {
                    HeldRecorderBar(elapsedMs, level, reducedMotion, holdCancel, Modifier.covering(motion.held).pointerInput(Unit) {})
                }
            },
        )
    }
    // With the waveform style the message box itself becomes the recorder, then a
    // "Transcribing…" line, then the text again with the transcript at the cursor.
    val recorder: @Composable () -> Unit = {
        AnimatedContent(
            targetState = lastCover,
            transitionSpec = { voiceBoxTransition(reducedMotion) },
            label = "composer_box",
        ) { mode ->
            if (mode == BoxMode.Transcribing) {
                TranscribingBar(onCancel = { onVoice(VoiceInputEvent.Cancel) }, modifier = Modifier.padding(end = OcSpacing.xs))
            } else {
                RecorderBar(
                    elapsedMs = elapsedMs,
                    level = level,
                    reducedMotion = reducedMotion,
                    onCancel = { onVoice(VoiceInputEvent.Cancel) },
                    onConfirm = { onVoice(VoiceInputEvent.Stop) },
                    modifier = Modifier.padding(end = OcSpacing.xs),
                )
            }
        }
    }
    val voiceStrip: @Composable () -> Unit = {
        // The box opens and closes its room (ComposerSettle).
        AnimatedVisibility(visible = stripShown, enter = OcTheme.motion.fadeIn, exit = ExitTransition.None) {
            if (cloud != null && cloud != CloudVoicePhase.Idle) VoiceStrip(cloud, voice.provider, onVoice)
        }
    }
    val selectors: @Composable (Modifier) -> Unit = { selectorsModifier ->
        // Selectors take only the space the stop/send buttons leave; on narrow phones the
        // model button shrinks and ellipsizes instead of pushing the buttons off screen.
        Row(
            modifier = selectorsModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            if (!state.isBtw) AttachButton(onClick = { onEvent(ChatEvent.AttachMenuOpen(true)) })
            AgentSelector(state.agents, state.agent, onSelect = { onEvent(ChatEvent.SelectAgent(it)) }, motion = motion, inOutline = state.agentColorOutline)
            ModelButton(
                model = state.model,
                label = state.modelLabel,
                onClick = { onEvent(ChatEvent.ModelSheet(true)) },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .folding(motion)
                    .widthIn(max = 280.dp)
                    .editable(SettingsPart.SelectionTiming, LocalEditMode.current)
                    .testTag("chat_model_selector"),
            )
        }
    }
    val actions: @Composable () -> Unit = {
        if (voice != null) {
            Box(Modifier.editable(SettingsPart.VoiceInput, LocalEditMode.current)) {
                if (cloud != null && voice.holdToRecord) {
                    HoldToRecordMic(
                        recording = recording,
                        transcribing = cloud == CloudVoicePhase.Transcribing,
                        levels = levels,
                        onTap = onDictate,
                        onHold = {
                            holdCancel = false
                            onHoldVoice()
                        },
                        onSlide = { cancel ->
                            holdCancel = cancel
                            if (cancel) haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        },
                        onRelease = { cancel ->
                            holdCancel = false
                            onVoice(if (cancel) VoiceInputEvent.Cancel else VoiceInputEvent.Stop)
                        },
                    )
                } else {
                    MicButton(voice, onDictate)
                }
            }
        }
        if (state.running) {
            ComposerMainButton(
                motion = motion,
                icon = Icons.Filled.Stop,
                contentDescription = stringResource(Res.string.chat_stop),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEvent(ChatEvent.Stop)
                },
                enabled = !state.stopping,
                container = c.danger.bg,
                content = c.danger.fg,
                modifier = Modifier.testTag("chat_stop_button"),
            )
        }
        if (!state.running || state.draft.isNotBlank()) {
            // On one line an empty box has nothing to send: the microphone stands alone at the end.
            val rests = !state.running && voice != null
            Box(if (rests) Modifier.folding(motion) else Modifier) {
                ComposerMainButton(
                    motion = motion,
                    icon = if (state.running) Icons.AutoMirrored.Outlined.Send else Icons.Outlined.ArrowUpward,
                    contentDescription = stringResource(if (state.isBtw) Res.string.chat_btw_ask else Res.string.chat_send),
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onEvent(ChatEvent.Send)
                    },
                    enabled = state.canSend,
                    modifier = Modifier.testTag("chat_send_button"),
                )
            }
        }
    }
    ComposerMorphBox(
        motion = motion,
        outline = agentColor.value.takeIf { state.agentColorOutline },
        extras = extras,
        field = field,
        strip = voiceStrip,
        selectors = { selectors(Modifier) },
        placeholder = placeholder,
        actions = actions,
        modifier = modifier.fillMaxWidth(),
        recorder = recorder.takeIf { covered || recorderShown },
        recording = covered,
        settle = settle,
    )
}

/** The keyboard stays open under the recorder, but nothing is typed where it can't be seen. */
private val IgnoreTyping = InputTransformation { revertAllChanges() }

/** The text, or while [held] the recorder over it: the height is that of the one shown. */
@Composable
private fun ComposerField(held: Boolean, text: @Composable () -> Unit, textModifier: Modifier, recorder: @Composable () -> Unit) {
    Layout(contents = listOf({ Box(textModifier) { text() } }, recorder)) { (texts, recorders), constraints ->
        val field = texts.first().measure(constraints)
        val over = recorders.firstOrNull()?.measure(constraints)
        layout(field.width, if (held && over != null) over.height else field.height) {
            field.placeRelative(0, 0)
            over?.placeRelative(0, 0)
        }
    }
}

/** What the message box shows. */
private enum class BoxMode { Editor, Recorder, Held, Transcribing }

/** From the recorder to "Transcribing…" the waveform shrinks into the line. Instant with reduced motion. */
private fun AnimatedContentTransitionScope<BoxMode>.voiceBoxTransition(reducedMotion: Boolean): ContentTransform {
    if (reducedMotion) return (EnterTransition.None togetherWith ExitTransition.None).using(SizeTransform(clip = false) { _, _ -> snap() })
    val enter = fadeIn(tween(220, delayMillis = 80)) + scaleIn(tween(220, delayMillis = 80), initialScale = 0.94f)
    val exit = if (initialState == BoxMode.Recorder && targetState == BoxMode.Transcribing) {
        fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.4f)
    } else {
        fadeOut(tween(100))
    }
    return (enter togetherWith exit).using(SizeTransform(clip = false))
}

/** Starts or stops dictation; while listening it fills with the accent color and pulses with the voice. */
@Composable
private fun MicButton(voice: VoiceInput, onClick: () -> Unit) {
    val c = OcTheme.colors
    val cloud = voice.cloud
    if (cloud is CloudVoicePhase.Recording) {
        // Read only while drawing: the level does not recompose the button.
        val level = voice.levels?.collectAsState()
        OcRoundIconButton(
            icon = Icons.Filled.Stop,
            contentDescription = stringResource(Res.string.chat_voice_stop),
            onClick = onClick,
            container = c.bgAccent,
            content = c.onAccent,
            modifier = Modifier
                .graphicsLayer {
                    val scale = 1f + (level?.value ?: 0f) * 0.15f
                    scaleX = scale
                    scaleY = scale
                }
                .testTag("chat_mic_button"),
        )
    } else if (cloud == CloudVoicePhase.Transcribing) {
        // The strip above offers to cancel; a second recording waits for this one.
        OcIconButton(
            icon = Icons.Outlined.Mic,
            contentDescription = stringResource(Res.string.chat_voice_transcribing),
            onClick = {},
            enabled = false,
            modifier = Modifier.testTag("chat_mic_button"),
        )
    } else if (voice.listening) {
        val listening = stringResource(Res.string.chat_dictation_listening)
        val scale by animateFloatAsState(1f + voice.level * 0.15f, label = "mic_level")
        OcRoundIconButton(
            icon = Icons.Filled.Mic,
            contentDescription = stringResource(Res.string.chat_dictation_stop),
            onClick = onClick,
            container = c.bgAccent,
            content = c.onAccent,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .semantics { stateDescription = listening }
                .testTag("chat_mic_button"),
        )
    } else {
        OcIconButton(
            icon = Icons.Outlined.Mic,
            contentDescription = stringResource(if (cloud != null) Res.string.chat_voice_record else Res.string.chat_dictation_start),
            onClick = onClick,
            modifier = Modifier.testTag("chat_mic_button"),
        )
    }
}

/** What a cloud recording is doing: elapsed time and loudness, the wait for the provider, or what failed. */
@Composable
internal fun VoiceStrip(phase: CloudVoicePhase, provider: String, onVoice: (VoiceInputEvent) -> Unit) {
    val c = OcTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = OcSpacing.xs, top = OcSpacing.xs)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("chat_voice_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
    ) {
        when (phase) {
            is CloudVoicePhase.Recording -> {
                OcPulsingDot(c.danger.fg)
                Text(
                    stringResource(Res.string.chat_voice_recording, formatElapsed(phase.elapsedMs)),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textBase,
                    modifier = Modifier.weight(1f).testTag("chat_voice_elapsed"),
                )
            }
            CloudVoicePhase.Transcribing -> {
                OcSpinner()
                Text(
                    stringResource(Res.string.chat_voice_transcribing),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textMuted,
                    modifier = Modifier.weight(1f),
                )
            }
            is CloudVoicePhase.Failed -> {
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = c.danger.fg, modifier = Modifier.size(16.dp))
                Text(
                    voiceErrorText(phase, provider),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.danger.fg,
                    modifier = Modifier.weight(1f).testTag("chat_voice_error"),
                )
                OcButton(
                    text = stringResource(Res.string.chat_voice_retry),
                    onClick = { onVoice(VoiceInputEvent.Retry) },
                    variant = OcButtonVariant.Secondary,
                    compact = true,
                    modifier = Modifier.testTag("chat_voice_retry"),
                )
            }
            CloudVoicePhase.Idle -> Unit
        }
        OcIconButton(
            icon = Icons.Outlined.Close,
            contentDescription = stringResource(if (phase is CloudVoicePhase.Failed) Res.string.chat_voice_discard else Res.string.chat_voice_cancel),
            onClick = { onVoice(VoiceInputEvent.Cancel) },
            modifier = Modifier.testTag("chat_voice_cancel"),
        )
    }
}

@Composable
private fun voiceErrorText(failure: CloudVoicePhase.Failed, provider: String): String = when (failure.error) {
    VoiceError.NoKey -> stringResource(Res.string.chat_voice_error_no_key, provider)
    VoiceError.BadAddress -> stringResource(Res.string.chat_voice_error_address)
    VoiceError.Unauthorized -> stringResource(Res.string.chat_voice_error_unauthorized, provider)
    VoiceError.RateLimited -> stringResource(Res.string.chat_voice_error_rate_limited, provider)
    VoiceError.TooLarge -> stringResource(Res.string.chat_voice_error_too_large, provider)
    VoiceError.Network -> stringResource(Res.string.chat_voice_error_network, provider)
    VoiceError.Provider -> stringResource(Res.string.chat_voice_error_provider, provider, failure.detail.orEmpty())
    VoiceError.Microphone -> stringResource(Res.string.chat_voice_error_microphone)
}

/** Shown while the draft is a `!command`: it runs in the shell instead of going to the agent. */
@Composable
private fun ShellHint(directory: String) {
    val c = OcTheme.colors
    Row(
        modifier = Modifier
            .padding(top = OcSpacing.xs, end = OcSpacing.sm)
            .testTag("chat_shell_hint"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        Icon(Icons.Outlined.Terminal, contentDescription = null, tint = c.textAccent, modifier = Modifier.size(14.dp))
        Text(
            text = if (directory.isEmpty()) stringResource(Res.string.chat_shell_hint) else stringResource(Res.string.chat_shell_hint_in, directory),
            style = MaterialTheme.typography.labelSmall,
            color = c.textAccent,
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
        )
    }
}

@Composable
private fun AttachButton(onClick: () -> Unit) {
    OcIconButton(
        icon = Icons.Outlined.Add,
        contentDescription = stringResource(Res.string.chat_attach),
        onClick = onClick,
        modifier = Modifier.testTag("chat_attach_button"),
    )
}

@Composable
private fun AttachmentChips(attachments: List<PromptAttachment>, onRemove: (String) -> Unit, onPreview: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = OcSpacing.xs, end = OcSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        attachments.forEach { attachment ->
            key(attachment.uri) {
                val image = attachment.mime?.startsWith("image/") == true
                val decoded = if (image) rememberCachedDataImage(attachment.uri, THUMBNAIL_DECODE_SIDE) else Decoded.Failed
                if (decoded is Decoded.Failed) {
                    AttachmentChip(attachment, image, onRemove, onPreview)
                } else {
                    AttachmentThumbnail(attachment, (decoded as? Decoded.Ready)?.bitmap, onRemove, onPreview)
                }
            }
        }
    }
}

/** Offers the image just copied: tapping attaches it, the X hides the offer for this copy. */
@Composable
private fun CopiedImageChip(onPaste: () -> Unit, onDismiss: () -> Unit) {
    OcChip(
        text = stringResource(Res.string.chat_paste_copied_image),
        onClick = onPaste,
        leadingIcon = Icons.Outlined.ContentPaste,
        trailingIcon = Icons.Outlined.Close,
        onTrailingClick = onDismiss,
        trailingContentDescription = stringResource(Res.string.chat_paste_dismiss),
        modifier = Modifier
            .padding(top = OcSpacing.xs)
            .testTag("chat_paste_copied_image"),
    )
}

@Composable
private fun AttachmentChip(attachment: PromptAttachment, image: Boolean, onRemove: (String) -> Unit, onPreview: (String) -> Unit) {
    OcChip(
        text = attachment.name,
        // Tapping an image opens it; the X removes the attachment.
        onClick = { if (image) onPreview(attachment.uri) },
        leadingIcon = if (image) Icons.Outlined.Image else Icons.Outlined.AttachFile,
        trailingIcon = Icons.Outlined.Close,
        onTrailingClick = { onRemove(attachment.uri) },
        trailingContentDescription = stringResource(Res.string.chat_remove_attachment, attachment.name),
        modifier = Modifier
            .widthIn(max = 220.dp)
            .testTag("chat_attachment_${attachment.name}"),
    )
}

private val ATTACHMENT_THUMBNAIL_SIDE = 56.dp
private val REMOVE_TARGET_SIDE = 32.dp

/**
 * An attached image as a small picture: tapping opens it with its quality, caption and order, the
 * X in the corner removes it. [bitmap] is null while decoding.
 */
@Composable
private fun AttachmentThumbnail(attachment: PromptAttachment, bitmap: ImageBitmap?, onRemove: (String) -> Unit, onPreview: (String) -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    // The X overhangs the top end corner, so it covers less of the picture.
    val overhang = REMOVE_TARGET_SIDE / 4
    val captioned = attachment.caption?.let { stringResource(Res.string.attach_captioned, it) }
    Box(Modifier.size(ATTACHMENT_THUMBNAIL_SIDE + overhang)) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(ATTACHMENT_THUMBNAIL_SIDE)
                .clip(shape)
                .background(c.layer02)
                .border(BorderStroke(1.dp, c.borderBase), shape)
                .clickable(
                    role = Role.Image,
                    onClickLabel = stringResource(Res.string.chat_open_image),
                    onClick = { onPreview(attachment.uri) },
                )
                .semantics { contentDescription = listOfNotNull(attachment.name, captioned).joinToString(", ") }
                .testTag("chat_attachment_${attachment.name}"),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
            }
            if (captioned != null) {
                Icon(
                    Icons.AutoMirrored.Outlined.ShortText,
                    contentDescription = null,
                    tint = c.textInverse,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(c.bgInverse)
                        .padding(2.dp)
                        .size(12.dp)
                        .testTag("chat_attachment_captioned"),
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(REMOVE_TARGET_SIDE)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = { onRemove(attachment.uri) })
                .testTag("chat_attachment_remove_${attachment.name}"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(c.bgInverse)
                    .border(BorderStroke(1.dp, c.bgBase), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(Res.string.chat_remove_attachment, attachment.name),
                    tint = c.textInverse,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun DeliveryToggle(state: ChatState, onEvent: (ChatEvent) -> Unit) {
    FlowRow(
        modifier = Modifier.padding(bottom = OcSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
    ) {
        OcChip(
            text = stringResource(Res.string.chat_steer),
            selected = !state.isBtw && state.delivery == PromptDelivery.Steer,
            onClick = {
                onEvent(ChatEvent.BtwMode(false))
                onEvent(ChatEvent.DeliveryChanged(PromptDelivery.Steer))
            },
            modifier = Modifier.testTag("chat_delivery_steer"),
        )
        OcChip(
            text = stringResource(Res.string.chat_queue),
            selected = !state.isBtw && state.delivery == PromptDelivery.Queue,
            onClick = {
                onEvent(ChatEvent.BtwMode(false))
                onEvent(ChatEvent.DeliveryChanged(PromptDelivery.Queue))
            },
            modifier = Modifier.testTag("chat_delivery_queue"),
        )
        OcChip(
            text = stringResource(Res.string.chat_btw_ask),
            selected = state.isBtw,
            onClick = { onEvent(ChatEvent.BtwMode(true)) },
            modifier = Modifier.testTag("chat_delivery_btw"),
        )
    }
}

@Composable
internal fun AgentSelector(
    agents: List<Agent>,
    selected: String?,
    onSelect: (String) -> Unit,
    motion: ComposerMotion,
    /** The outline of the box has the agent's color: on one line the selector is not needed to tell it. */
    inOutline: Boolean = false,
) {
    val c = OcTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val label = selected ?: agents.firstOrNull()?.id ?: "build"
    Box {
        val pick = {
            // With two agents a menu is one tap too many: switch straight to the other one.
            val other = agents.singleOrNull { it.id != label }
            when {
                agents.size == 2 && other != null -> onSelect(other.id)
                agents.isNotEmpty() -> open = true
            }
        }
        val text = label.replaceFirstChar { it.uppercase() }
        val tagged = Modifier.editable(SettingsPart.SelectionTiming, LocalEditMode.current).testTag("chat_agent_selector")
        // It folds away whole and is back with the keyboard; without its color on the outline the dot stays.
        val folds = if (inOutline) Modifier.folding(motion) else Modifier
        ComposerAgentButton(text, c.agents.forAgent(label), motion, onClick = pick, modifier = folds.then(tagged))
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.bgBase, modifier = Modifier.exposeTestTags()) {
            agents.forEach { agent ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(agent.name.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium, color = c.textBase)
                            agent.description?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    },
                    leadingIcon = { OcStatusDot(c.agents.forAgent(agent.id)) },
                    onClick = {
                        open = false
                        onSelect(agent.id)
                    },
                    modifier = Modifier.testTag("chat_agent_option_${agent.id}"),
                )
            }
        }
    }
}
