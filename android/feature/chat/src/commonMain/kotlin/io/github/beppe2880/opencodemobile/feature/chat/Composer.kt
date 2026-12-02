package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.selios.reend.components.field.ReEndEyebrow
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndHatch
import io.github.beppe2880.opencodemobile.core.domain.Agent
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
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_file
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_attach_photo
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_btw_ask
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_composer_eyebrow
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_composer_placeholder
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_listening
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_start
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_dictation_stop
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_open_image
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
import org.jetbrains.compose.resources.stringResource

/** Bottom composer card: attachments, text input, agent + model selectors, send / stop. */
@Composable
internal fun Composer(
    state: ChatState,
    onEvent: (ChatEvent) -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachFile: () -> Unit,
    modifier: Modifier = Modifier,
    voice: VoiceInput? = null,
    onDictate: () -> Unit = {},
    onVoice: (VoiceInputEvent) -> Unit = {},
    /** The microphone is held down to record (hold to record); release and slide go to [onVoice]. */
    onHoldVoice: () -> Unit = {},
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
    // field-bloom: a square panel with a cut bottom-end corner, a 1dp borderStrong hairline
    // instead of the agent-colored outline, and no shadow.
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CutCornerShape(bottomEnd = 8.dp),
        color = ReEndTheme.colors.surface1,
        border = BorderStroke(1.dp, ReEndTheme.colors.borderStrong),
    ) {
        Column(Modifier.padding(start = OcSpacing.md, end = OcSpacing.xs, top = OcSpacing.sm, bottom = OcSpacing.xs)) {
            AnimatedVisibility(visible = (state.running || state.btwMode) && state.draft.isNotBlank() && (!state.isShell || state.isBtw)) {
                DeliveryToggle(state, onEvent)
            }
            AnimatedVisibility(visible = state.isShell) { ShellHint(state.directory) }
            if (state.uploads.isNotEmpty()) {
                AttachmentChips(
                    state.uploads,
                    onRemove = { onEvent(ChatEvent.RemoveAttachment(it)) },
                    onPreview = { onEvent(ChatEvent.PreviewAttachment(it)) },
                )
            }
            val placeholder = stringResource(Res.string.chat_composer_placeholder)
            // A quote from the transcript: the cursor waits after it with the keyboard open.
            val focus = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(state.composerFocus) {
                if (state.composerFocus > 0) {
                    runCatching { focus.requestFocus() }
                    keyboard?.show()
                }
            }
            val quoteStyle = remember(c) { QuoteVisualTransformation(SpanStyle(color = c.textMuted)) }
            // Keeps the selection; when the ViewModel rewrites the draft (picked mention or
            // command, reverted prompt) the cursor moves to the end of the new text.
            var field by remember { mutableStateOf(TextFieldValue(state.draft, TextRange(state.draft.length))) }
            val value = if (field.text == state.draft) field else TextFieldValue(state.draft, TextRange(state.draft.length))
            LaunchedEffect(value) { field = value }
            // A cloud transcript goes where the cursor is, ready to edit; it is never sent by itself.
            voice?.transcript?.let { pending ->
                LaunchedEffect(pending.id) {
                    val current = if (field.text == state.draft) field else TextFieldValue(state.draft, TextRange(state.draft.length))
                    val (text, cursor) = insertSpoken(current.text, current.selection.min, current.selection.max, pending.text)
                    field = TextFieldValue(text, TextRange(cursor))
                    onEvent(ChatEvent.DraftChanged(text))
                    onVoice(VoiceInputEvent.TranscriptInserted(pending.id))
                }
            }
            // With the waveform style the message box itself becomes the recorder, then a
            // "Transcribing…" line, then the text again with the transcript at the cursor.
            // field-bloom: the panel is named like a form field — a `// PROMPT` eyebrow over the input.
            ReEndEyebrow(
                stringResource(Res.string.chat_composer_eyebrow),
                slash = true,
                modifier = Modifier.padding(bottom = OcSpacing.xxs),
            )
            AnimatedContent(
                targetState = box,
                transitionSpec = { voiceBoxTransition(reducedMotion) },
                label = "composer_box",
            ) { mode ->
                when (mode) {
                    BoxMode.Editor -> {
                        BasicTextField(
                            value = value,
                            onValueChange = {
                                field = it
                                if (it.text != state.draft) onEvent(ChatEvent.DraftChanged(it.text))
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.textBase),
                            cursorBrush = SolidColor(ReEndTheme.colors.trace),
                            visualTransformation = quoteStyle,
                            minLines = 1,
                            maxLines = 6,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = OcSpacing.sm, top = OcSpacing.xs, bottom = OcSpacing.xs)
                                .heightIn(min = 40.dp)
                                .focusRequester(focus)
                                .semantics { contentDescription = placeholder }
                                .testTag("chat_composer_field"),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (state.draft.isEmpty()) {
                                        Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = c.textFaint)
                                    }
                                    inner()
                                }
                            },
                        )
                    }
                    BoxMode.Held -> HeldRecorderBar(elapsedMs, level, reducedMotion, holdCancel)
                    BoxMode.Recorder -> RecorderBar(
                        elapsedMs = elapsedMs,
                        level = level,
                        reducedMotion = reducedMotion,
                        onCancel = { onVoice(VoiceInputEvent.Cancel) },
                        onConfirm = { onVoice(VoiceInputEvent.Stop) },
                        modifier = Modifier.padding(end = OcSpacing.xs),
                    )
                    BoxMode.Transcribing -> TranscribingBar(onCancel = { onVoice(VoiceInputEvent.Cancel) }, modifier = Modifier.padding(end = OcSpacing.xs))
                }
            }
            val strip = cloud != null && cloud != CloudVoicePhase.Idle && (voice.style == VoiceRecordingStyle.Compact || cloud is CloudVoicePhase.Failed)
            AnimatedVisibility(visible = strip) {
                if (cloud != null && cloud != CloudVoicePhase.Idle) VoiceStrip(cloud, voice.provider, onVoice)
            }
            // Hidden while the box records with a tap; kept while the microphone is held, it is under the finger.
            AnimatedVisibility(visible = box == BoxMode.Editor || box == BoxMode.Held) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
                    // Selectors take only the space the stop/send buttons leave; on narrow phones the
                    // model button shrinks and ellipsizes instead of pushing the buttons off screen.
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
                    ) {
                        if (!state.isBtw) AttachButton(onAttachPhoto, onAttachFile)
                        AgentSelector(state.agents, state.agent, onSelect = { onEvent(ChatEvent.SelectAgent(it)) })
                        ModelButton(
                            model = state.model,
                            label = state.modelLabel,
                            onClick = { onEvent(ChatEvent.ModelSheet(true)) },
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .widthIn(max = 280.dp)
                                .editable(SettingsPart.SelectionTiming, LocalEditMode.current)
                                .testTag("chat_model_selector"),
                        )
                    }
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
                        // field-bloom: stop is ink-on-chip; red stays for delete actions only.
                        val re = ReEndTheme.colors
                        val shape = CutCornerShape(bottomEnd = 6.dp)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(shape)
                                .background(re.surface3)
                                .border(1.dp, re.borderStrong, shape)
                                .clickable(
                                    enabled = !state.stopping,
                                    role = Role.Button,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onEvent(ChatEvent.Stop)
                                    },
                                )
                                .testTag("chat_stop_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.Stop,
                                contentDescription = stringResource(Res.string.chat_stop),
                                tint = if (state.stopping) re.textSecondary else re.foreground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (!state.running || state.draft.isNotBlank()) {
                        // Consola Ice: ENVIAR fill ice corte tight, 48dp táctil; hatch mientras envía.
                        val reSend = ReEndTheme.colors
                        val sendShape = CutCornerShape(bottomEnd = 6.dp)
                        Box(
                            modifier = Modifier.size(48.dp).testTag("chat_send_button_touch"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(sendShape)
                                    .background(if (state.canSend) reSend.primary else reSend.surface3)
                                    .border(1.dp, if (state.canSend) reSend.primary else reSend.border, sendShape)
                                    .clickable(
                                        enabled = state.canSend,
                                        role = Role.Button,
                                        onClickLabel = stringResource(if (state.isBtw) Res.string.chat_btw_ask else Res.string.chat_send),
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onEvent(ChatEvent.Send)
                                        },
                                    )
                                    .testTag("chat_send_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (state.running) Icons.AutoMirrored.Outlined.Send else Icons.Outlined.ArrowUpward,
                                    contentDescription = null,
                                    tint = if (state.canSend) reSend.primaryForeground else reSend.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (state.sending) {
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(sendShape)
                                        .reEndHatch(reSend.foreground),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What the text area of the message box shows. */
private enum class BoxMode { Editor, Recorder, Held, Transcribing }

/**
 * The text and the recorder replace each other with a short fade and scale; going from the
 * recorder to "Transcribing…" the waveform shrinks into the line. Instant with reduced motion.
 */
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
                // field-bloom: the live mark is the trace color, not red.
                OcPulsingDot(ReEndTheme.colors.trace)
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
                // field-bloom: attention reads in ink/accent; red is for delete only.
                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = ReEndTheme.colors.trace, modifier = Modifier.size(16.dp))
                Text(
                    voiceErrorText(phase, provider),
                    style = MaterialTheme.typography.labelMedium,
                    color = ReEndTheme.colors.textPrimary,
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
        Icon(Icons.Outlined.Terminal, contentDescription = null, tint = ReEndTheme.colors.trace, modifier = Modifier.size(14.dp))
        Text(
            text = if (directory.isEmpty()) stringResource(Res.string.chat_shell_hint) else stringResource(Res.string.chat_shell_hint_in, directory),
            style = MaterialTheme.typography.labelSmall,
            color = ReEndTheme.colors.trace,
            maxLines = 1,
            overflow = TextOverflow.StartEllipsis,
        )
    }
}

@Composable
private fun AttachButton(onAttachPhoto: () -> Unit, onAttachFile: () -> Unit) {
    val c = OcTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        OcIconButton(
            icon = Icons.Outlined.Add,
            contentDescription = stringResource(Res.string.chat_attach),
            onClick = { open = true },
            modifier = Modifier.testTag("chat_attach_button"),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.bgBase, modifier = Modifier.exposeTestTags()) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.chat_attach_photo), color = c.textBase) },
                leadingIcon = { Icon(Icons.Outlined.Image, null, tint = c.iconBase) },
                onClick = {
                    open = false
                    onAttachPhoto()
                },
                modifier = Modifier.testTag("chat_attach_photo"),
            )
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.chat_attach_file), color = c.textBase) },
                leadingIcon = { Icon(Icons.Outlined.AttachFile, null, tint = c.iconBase) },
                onClick = {
                    open = false
                    onAttachFile()
                },
                modifier = Modifier.testTag("chat_attach_file"),
            )
        }
    }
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

/** An attached image as a small picture: tapping opens it, the X in the corner removes it. [bitmap] is null while decoding. */
@Composable
private fun AttachmentThumbnail(attachment: PromptAttachment, bitmap: ImageBitmap?, onRemove: (String) -> Unit, onPreview: (String) -> Unit) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    // The X overhangs the top end corner, so it covers less of the picture.
    val overhang = REMOVE_TARGET_SIDE / 4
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
                .semantics { contentDescription = attachment.name }
                .testTag("chat_attachment_${attachment.name}"),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = c.iconMuted, modifier = Modifier.size(20.dp))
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
private fun AgentSelector(agents: List<Agent>, selected: String?, onSelect: (String) -> Unit) {
    val c = OcTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    val label = selected ?: agents.firstOrNull()?.id ?: "build"
    Box {
        OcChip(
            text = label.replaceFirstChar { it.uppercase() },
            onClick = {
                // With two agents a menu is one tap too many: switch straight to the other one.
                val other = agents.singleOrNull { it.id != label }
                when {
                    agents.size == 2 && other != null -> onSelect(other.id)
                    agents.isNotEmpty() -> open = true
                }
            },
            dotColor = c.agents.forAgent(label),
            modifier = Modifier.editable(SettingsPart.SelectionTiming, LocalEditMode.current).testTag("chat_agent_selector"),
        )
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
