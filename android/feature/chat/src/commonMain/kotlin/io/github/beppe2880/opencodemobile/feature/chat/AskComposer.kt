package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.beppe2880.opencodemobile.core.domain.Agent
import io.github.beppe2880.opencodemobile.core.domain.Command
import io.github.beppe2880.opencodemobile.core.domain.ModelInfo
import io.github.beppe2880.opencodemobile.core.domain.ModelRef
import io.github.beppe2880.opencodemobile.core.domain.PromptAttachment
import io.github.beppe2880.opencodemobile.core.domain.PromptReference
import io.github.beppe2880.opencodemobile.core.mvi.CollectEffect
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion
import io.github.beppe2880.opencodemobile.core.ui.text.asString
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.imageeditor.ImageEditorDialog
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

internal data class ComposerHint(val label: String, val example: String?)

/** Before the server creates a session, only the draft and the input devices are active. */
@Composable
fun AskComposer(
    text: String,
    label: String,
    placeholders: List<String>,
    busy: Boolean,
    onSend: (String, List<PromptAttachment>, List<PromptReference>) -> Unit,
    onStop: () -> Unit,
    model: ModelRef?,
    models: List<ModelInfo>,
    commands: List<Command>,
    directory: String,
    onPickModel: () -> Unit,
    agents: List<Agent>,
    agent: String?,
    onSelectAgent: (String) -> Unit,
) {
    val vm: ChatViewModel = koinViewModel(key = "assistant-draft") { parametersOf("") }
    val draft by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(directory, commands, text, busy) { vm.prepareDraft(directory, commands, text, starting = busy) }
    val state = draft.copy(agents = agents, agent = agent, models = models, model = model, running = busy, sending = busy)
    val snackbar = remember { SnackbarHostState() }
    val inputs = rememberComposerInputs(vm, state, "assistant", snackbar)
    CollectEffect(vm.effect) { effect ->
        if (effect is ChatEffect.ShowMessage) snackbar.showSnackbar(effect.message.asString())
    }
    val submit = { words: String ->
        inputs.cancelDictation()
        onSend(words, state.attachments, state.references)
    }
    val handle: (ChatEvent) -> Unit = { event ->
        when (event) {
            ChatEvent.Send -> if (state.canSend) submit(state.draft)
            ChatEvent.Stop -> onStop()
            is ChatEvent.ModelSheet -> if (event.open) onPickModel()
            is ChatEvent.SelectAgent -> onSelectAgent(event.agent)
            is ChatEvent.PickSuggestion -> {
                val slash = event.suggestion as? Suggestion.Slash
                if (slash != null && Completions.Builtin.of(slash.name) != null) {
                    submit("/" + slash.name)
                } else {
                    vm.onEvent(event)
                }
            }
            else -> vm.onEvent(event)
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SnackbarHost(snackbar)
        DraftArea(state, label, placeholders, handle, inputs)
    }
    state.imageEditor?.let { request ->
        ImageEditorDialog(
            request = request,
            onCancel = { handle(ChatEvent.CloseImageEditor) },
            onSave = { edited, markers, notes -> handle(ChatEvent.SaveEditedImage(request.attachment.uri, edited, markers, notes)) },
        )
    }
}

@Composable
internal fun DraftArea(
    state: ChatState,
    label: String,
    placeholders: List<String>,
    onEvent: (ChatEvent) -> Unit,
    inputs: ComposerInputs,
) {
    val example = rotatingExample(placeholders, rememberReducedMotion(), state.draft.isEmpty())
    BottomArea(
        state = state,
        onEvent = onEvent,
        onAttachPhoto = inputs.attachments::pickPhotos,
        onAttachFile = inputs.attachments::pickFiles,
        onTakePhoto = inputs.onTakePhoto,
        voice = inputs.voice,
        onDictate = inputs.onDictate,
        onVoice = inputs.onVoice,
        onHoldVoice = inputs.onHoldVoice,
        motion = rememberChatComposerMotion(state, inputs.voice),
        hint = ComposerHint(label, example),
    )
}

@Composable
internal fun rotatingExample(texts: List<String>, still: Boolean, empty: Boolean): String? {
    if (still || !empty || texts.size < 2) return texts.firstOrNull()
    var index by remember(texts) { mutableIntStateOf(0) }
    LaunchedEffect(texts) {
        while (true) {
            delay(PLACEHOLDER_MS)
            index = (index + 1) % texts.size
        }
    }
    return texts[index]
}

@Composable
internal fun ChangingPlaceholder(text: String) {
    AnimatedContent(
        targetState = text,
        transitionSpec = { fadeIn(tween(PLACEHOLDER_FADE_MS, delayMillis = PLACEHOLDER_FADE_MS / 2)) togetherWith fadeOut(tween(PLACEHOLDER_FADE_MS)) },
        modifier = Modifier.clearAndSetSemantics { },
        label = "placeholder",
    ) {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = OcTheme.colors.textFaint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private const val PLACEHOLDER_MS = 3_200L
private const val PLACEHOLDER_FADE_MS = 300
