package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import io.github.beppe2880.opencodemobile.core.domain.ComposerReading
import io.github.beppe2880.opencodemobile.core.ui.components.OcStatusDot
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlin.math.hypot
import kotlin.math.roundToInt

private val CONTROL = 48.dp
private val LINE_PAD = 2.dp

/** The part of the keyboard's way that moves the box: it is there a little before the keyboard is. */
private const val KEYBOARD_TRAVEL = 0.8f
private const val WRITING_SIDE = 0.02f
private const val READING_SIDE = 0.06f

/** Margins follow the width up to this: on tablets the box keeps those of a phone. */
private val SIDE_WIDTH_MAX = 440.dp
private val KEYBOARD_GUESS = 260.dp
private const val KEYBOARD_GUESS_PART = 0.4f
private const val KEYBOARD_SETTLE_MS = 200L

/**
 * How the message box stands between writing (keyboard open: wide, the text on a row of its own)
 * and reading (keyboard closed: narrower and detached, on two rows or one as [reading] chooses).
 * Everything is read while laying out and drawing, so the box follows the keyboard frame by frame
 * and recomposes nothing. This one stands still, for previews and boxes outside a chat.
 */
@Stable
internal open class ComposerMotion(
    val reading: ComposerReading = ComposerReading.TwoRows,
    /** 0 with the keyboard closed, 1 with it open. */
    open val writing: Float = 1f,
    /** 0 with the text on a row of its own, 1 with everything on one line. */
    open val line: Float = 0f,
) {
    /** [line] for the recorder: over a box on one line it takes that same height. */
    open val recorderLine: Float get() = line

    /** How far the text stands from the start of its field: centered in the box on the one line. */
    var textShift by mutableIntStateOf(0)

    val fieldHeight: Dp get() = lerp(lerp(34.dp, 40.dp, writing), CONTROL, line)
    val radius: Dp get() = lerp(lerp(24.dp, 20.dp, writing), (CONTROL + LINE_PAD * 2) / 2, lerp(line, recorderLine, recorder.value.coerceIn(0f, 1f)))

    /** 1 while the recorder covers the whole box, which stands still underneath. */
    val recorder = Animatable(0f)

    /** 1 while the held recorder covers the text. */
    val held = Animatable(0f)

    /** The height of the box as last laid out, 0 before. */
    var height = 0
}

/**
 * One change of what the box is doing with the voice: its height goes from where it was straight
 * to that of the new content, whatever moves inside. [progress] is 1 from the start when there is
 * nothing to move: the box just appeared, or motion is reduced.
 */
@Stable
internal class ComposerSettle(private val from: Int, reduced: Boolean) {
    val instant = reduced || from == 0
    private val progress = Animatable(if (instant) 1f else 0f)
    val running by derivedStateOf { progress.value < 1f }

    suspend fun run() {
        if (!instant) progress.animateTo(1f, COLLAPSE_SPRING)
    }

    fun height(target: Int): Int = (from + (target - from) * progress.value.coerceIn(0f, 1f)).roundToInt()
}

/** Moves to 1 when [on], else to 0; at once when [instant]. */
internal suspend fun Animatable<Float, AnimationVector1D>.follow(on: Boolean, instant: Boolean, spec: AnimationSpec<Float> = COLLAPSE_SPRING) {
    val target = if (on) 1f else 0f
    if (instant) snapTo(target) else animateTo(target, spec)
}

/**
 * The wave that turns the box into the recorder: it leaves the microphone and crosses the box, with
 * the recorder in its wake; on the way back it returns into the microphone. In pixels of the box.
 */
@Stable
internal class RecorderWave(private val progress: () -> Float) {
    /** The microphone, kept while it is away under the recorder. */
    var origin by mutableStateOf(Offset.Zero)

    /** Where the recorder is in the box, and how far the wave has to go. */
    var recorderAt by mutableStateOf(Offset.Zero)
    var reach by mutableFloatStateOf(0f)

    val front: Float get() = reach * (progress() / WAVE_LEAD).coerceIn(0f, 1f)
    val wake: Float get() = reach * ((progress() - (1f - WAVE_LEAD)) / WAVE_LEAD).coerceIn(0f, 1f)

    /** Hides what the wave has passed under [container], with [color] brightest at its front. */
    fun DrawScope.draw(top: Float, container: Color, color: Color) {
        if (front <= 0f) return
        val center = origin - Offset(0f, top)
        drawCircle(container, front, center)
        if (wake >= front) return
        // A full disc as it leaves the microphone, hollow once the recorder shows.
        val heart = color.copy(alpha = 1f - (progress() / (1f - WAVE_LEAD)).coerceIn(0f, 1f))
        val glow = Brush.radialGradient(
            0f to heart,
            (wake / front) to heart,
            1f to color,
            center = center,
            radius = front,
        )
        drawCircle(glow, front, center)
    }

    /** Shows the recorder only where the wave has passed. */
    fun reveal(): Modifier = Modifier.drawWithContent {
        if (wake >= reach) {
            drawContent()
        } else if (wake > 0f) {
            val center = origin - recorderAt
            clipPath(Path().apply { addOval(Rect(center, wake)) }) { this@drawWithContent.drawContent() }
        }
    }
}

/** The part of the time the front of the wave takes to cross the box; its wake starts later and takes as long. */
private const val WAVE_LEAD = 0.72f
internal val WAVE_OUT = tween<Float>(520, easing = FastOutSlowInEasing)
internal val WAVE_BACK = tween<Float>(400, easing = FastOutSlowInEasing)

/** What goes away is gone before what covers it shows: the two are never read one over the other. */
internal fun Modifier.coveredBy(cover: Animatable<Float, *>): Modifier = graphicsLayer { alpha = (1f - cover.value * 2.5f).coerceIn(0f, 1f) }

internal fun Modifier.covering(cover: Animatable<Float, *>): Modifier = graphicsLayer { alpha = ((cover.value - 0.4f) / 0.6f).coerceIn(0f, 1f) }

/** The box of a chat, moved by the keyboard ([ime]) and by what it holds ([empty]). */
@Stable
internal class ChatComposerMotion(
    reading: ComposerReading,
    private val screen: Density,
    private val ime: WindowInsets,
    private val nav: WindowInsets,
    private val reduced: Boolean,
    /** The height of the open keyboard in this window. */
    private val keyboard: () -> Int,
) : ComposerMotion(reading) {
    /** 1 while the box holds nothing, so it may become one line. */
    val empty = Animatable(1f)

    /** Where [empty] is going: the recorder and reduced motion are there in the same frame as what changed. */
    var emptyTarget by mutableFloatStateOf(1f)

    /** Height of everything that floats over the transcript, keyboard included. */
    var overlayHeight by mutableIntStateOf(0)

    override val writing: Float get() = writingFraction(ime.getBottom(screen), keyboard(), reduced)

    override val line: Float
        get() = if (reading == ComposerReading.OneLine) (1f - writing) * (if (reduced) emptyTarget else empty.value.coerceIn(0f, 1f)) else 0f

    override val recorderLine: Float get() = if (reading == ComposerReading.OneLine) (1f - writing) * emptyTarget else 0f

    fun side(width: Int): Int {
        val fraction = READING_SIDE + (WRITING_SIDE - READING_SIDE) * writing
        return (minOf(width.toFloat(), with(screen) { SIDE_WIDTH_MAX.toPx() }) * fraction).roundToInt()
    }

    fun bottom(): Int = with(screen) { maxOf(ime.getBottom(screen), nav.getBottom(screen)) + lerp(4.dp, 8.dp, writing).roundToPx() }
}

/** How far the box is on its way to writing with [ime] pixels of a [keyboard] in view; one step with [reduced] motion. */
internal fun writingFraction(ime: Int, keyboard: Int, reduced: Boolean): Float = when {
    ime <= 0 -> 0f
    reduced || keyboard <= 0 -> 1f
    else -> (ime / (keyboard * KEYBOARD_TRAVEL)).coerceIn(0f, 1f)
}

/**
 * Whether the box holds nothing and may become one line: typed text (an edited queued prompt comes
 * back as text), attachments, `@` references, review comments, a recording or dictation
 * ([voiceBusy]) keep the text on a row of its own, so nothing in the box is ever hidden.
 */
internal fun ChatState.composerEmpty(voiceBusy: Boolean): Boolean =
    !voiceBusy && draft.isEmpty() && attachments.isEmpty() && references.isEmpty() && reviewDraft.isEmpty()

/** Dictation listens, or a cloud recording records, transcribes, shows its failure or has text to insert. */
internal val VoiceInput?.busy: Boolean
    get() = this != null && (listening || transcript != null || (cloud != null && cloud != CloudVoicePhase.Idle))

/** The recorder or "Transcribing…" takes the place of the whole box; a held recording only that of the text. */
internal val VoiceInput?.coversBox: Boolean
    get() = this != null && inBox && (cloud as? CloudVoicePhase.Recording)?.held != true

/** The heights of the keyboard once settled, by window height: portrait and landscape differ. */
private val settledKeyboards = mutableStateMapOf<Int, Int>()

@Composable
internal fun rememberChatComposerMotion(state: ChatState, voice: VoiceInput?): ChatComposerMotion {
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val nav = WindowInsets.navigationBars
    val window = LocalWindowInfo.current.containerSize.height
    val reduced = rememberReducedMotion()
    val motion = remember(state.composerReading, density, ime, nav, window, reduced) {
        val guess = minOf(with(density) { KEYBOARD_GUESS.toPx() }, window * KEYBOARD_GUESS_PART).roundToInt()
        ChatComposerMotion(state.composerReading, density, ime, nav, reduced) { settledKeyboards[window] ?: guess }
    }
    val focus = LocalFocusManager.current
    val searching by rememberUpdatedState(state.search != null)
    LaunchedEffect(ime, density, window) {
        var opened = false
        snapshotFlow { ime.getBottom(density) }.collectLatest { height ->
            delay(KEYBOARD_SETTLE_MS)
            if (height > 0) {
                settledKeyboards[window] = height
                opened = true
            } else if (opened) {
                // The caret would blink in a box nobody writes in.
                opened = false
                if (!searching) focus.clearFocus()
            }
        }
    }
    // Under the recorder the box keeps its shape, and takes the one it comes back with out of sight.
    val covered = voice.coversBox
    val empty = state.composerEmpty(voiceBusy = voice.busy && !covered)
    SideEffect { motion.emptyTarget = if (empty) 1f else 0f }
    LaunchedEffect(motion, empty, covered) {
        if (covered) snapshotFlow { motion.recorder.value }.first { it >= 1f }
        motion.empty.follow(empty, instant = reduced || motion.recorder.value >= 1f)
    }
    return motion
}

/** Keeps to the room over what floats at the bottom of the chat. */
internal fun Modifier.aboveOverlay(motion: ChatComposerMotion): Modifier = layout { measurable, constraints ->
    val bottom = motion.overlayHeight
    val placeable = measurable.measure(constraints.offset(vertical = -bottom))
    layout(placeable.width, placeable.height + bottom) { placeable.place(0, 0) }
}

/** At least as tall as [height], read while measuring. */
internal fun Modifier.minHeight(height: Density.() -> Int): Modifier = layout { measurable, constraints ->
    val min = height().coerceIn(constraints.minHeight, constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = min))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** A label that folds away to nothing as the box becomes one line. */
internal fun Modifier.folding(motion: ComposerMotion): Modifier = clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0))
    val width = (placeable.width * (1f - motion.line)).roundToInt()
    layout(width, placeable.height) {
        placeable.placeRelativeWithLayer(0, 0) { alpha = (1f - motion.line * 2f).coerceIn(0f, 1f) }
    }
}

/** The surface shared by the box and what floats beside it. */
internal val floatingContainer: Color
    @Composable get() = if (OcTheme.colors.isDark) OcTheme.colors.layer01 else OcTheme.colors.bgBase

/**
 * The message box as one object: the text has its own row while writing and settles between the
 * selectors and the actions as [ComposerMotion.line] grows. The controls stay where they are.
 */
@Composable
internal fun ComposerMorphBox(
    motion: ComposerMotion,
    /** The agent's color, null for a neutral outline. On two rows it shows while writing and rests while reading. */
    outline: Color?,
    extras: @Composable () -> Unit,
    field: @Composable () -> Unit,
    strip: @Composable () -> Unit,
    selectors: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    /** What replaces the text and the controls as [ComposerMotion.recorder] grows; null when nothing does. */
    recorder: (@Composable () -> Unit)? = null,
    /** The box is, or is becoming, the recorder. */
    recording: Boolean = false,
    /** What replaces the text alone as [ComposerMotion.held] grows. */
    heldRecorder: (@Composable () -> Unit)? = null,
    holding: Boolean = false,
    settle: ComposerSettle? = null,
) {
    val c = OcTheme.colors
    val container = floatingContainer
    val oneLine = motion.reading == ComposerReading.OneLine
    // They leave once out of sight and are back, in their place, as soon as the box returns.
    val covered by remember(motion) { derivedStateOf { motion.recorder.value >= 1f } }
    val controlsShown = !recording || !covered
    val wave = remember(motion) { RecorderWave { motion.recorder.value } }
    // The attachments over the text stay in view: the wave starts below them.
    var recorderTop by remember { mutableFloatStateOf(0f) }
    val measurer = rememberTextMeasurer()
    val placeholderStyle = MaterialTheme.typography.bodyMedium
    Layout(
        contents = listOf(
            { Column(Modifier.padding(start = OcSpacing.xs)) { extras() } },
            { Box(Modifier.coveredBy(motion.held)) { field() } },
            { Box { strip() } },
            { if (controlsShown) Box { selectors() } },
            {
                if (controlsShown) Row(verticalAlignment = Alignment.CenterVertically) { actions() }
            },
            { recorder?.let { Box(wave.reveal()) { it() } } },
            { heldRecorder?.let { Box(Modifier.covering(motion.held).pointerInput(Unit) {}) { it() } } },
            {
                if (recorder != null) {
                    // Takes every touch while recording: nothing under it can be pressed.
                    val touches = if (recording) Modifier.pointerInput(Unit) {} else Modifier
                    Spacer(touches.drawBehind { with(wave) { draw(recorderTop, container, c.bgAccent) } })
                }
            },
        ),
        modifier = modifier
            .semantics { isTraversalGroup = true }
            .graphicsLayer {
                shape = RoundedCornerShape(motion.radius)
                clip = true
                shadowElevation = lerp(6.dp, 2.dp, motion.writing).toPx()
                ambientShadowColor = Color.Black.copy(alpha = 0.5f)
                spotShadowColor = Color.Black.copy(alpha = 0.5f)
            }
            .drawWithContent {
                val frame = RoundedCornerShape(motion.radius).createOutline(size, layoutDirection, this)
                drawOutline(frame, container)
                drawContent()
                val rest = c.borderBase
                val edge = when {
                    outline == null -> rest
                    // On one line the outline alone says which agent it is.
                    oneLine -> outline
                    else -> lerp(rest, outline.copy(alpha = 0.7f), motion.writing)
                }
                drawOutline(frame, edge, style = Stroke((if (oneLine) 3.dp else 2.dp).toPx()))
            },
    ) { slots, constraints ->
        val (extrasM, fieldM, stripM, selectorsM, actionsM) = slots
        val (recorderM, heldM, waveM) = slots.drop(5)
        val width = constraints.maxWidth
        val loose = Constraints(maxWidth = width)
        val line = motion.line
        val pad = 4.dp.roundToPx()
        val bottomPad = lerp(4.dp, LINE_PAD, line).roundToPx()
        val inset = 14.dp.roundToPx()
        val extra = extrasM.first().measure(Constraints(maxWidth = width - pad * 2))
        val action = actionsM.firstOrNull()?.measure(loose)
        val actionWidth = action?.width ?: 0
        val selector = selectorsM.firstOrNull()?.measure(Constraints(maxWidth = (width - pad * 2 - actionWidth).coerceAtLeast(0)))
        val selectorWidth = selector?.width ?: 0
        val stripP = stripM.first().measure(Constraints(maxWidth = width - pad * 2 - 8.dp.roundToPx()))
        val lineX = pad + selectorWidth + 6.dp.roundToPx()
        val full = width - inset * 2
        val lineEnd = width - actionWidth - pad
        val between = (lineEnd - lineX).coerceAtLeast(0)
        val label = measurer.measure(placeholder, placeholderStyle, maxLines = 1).size.width
        val centered = ((width - label) / 2).coerceAtMost(lineEnd - label).coerceAtLeast(lineX)
        motion.textShift = ((centered - lineX) * line).roundToInt()
        // Sideways first, then down: it never crosses the selectors.
        val across = (line * 1.5f).coerceAtMost(1f)
        val textX = (inset + (lineX - inset) * across).roundToInt()
        val roomLeft = if (line > 0f) lineEnd - textX else full
        val fieldWidth = (full + (between - full) * line).roundToInt().coerceAtMost(roomLeft).coerceAtLeast(0)
        val text = fieldM.first().measure(Constraints(minWidth = fieldWidth, maxWidth = fieldWidth))
        val controls = maxOf(selector?.height ?: 0, action?.height ?: 0)
        val top = 6.dp.roundToPx()
        val extraTop = if (extra.height > 0) pad else 0
        // Always as wide as the box on two rows: its hint does not wrap while the box opens.
        val held = heldM.firstOrNull()?.measure(Constraints(minWidth = full, maxWidth = full))
        val textHeight = if (holding && held != null) held.height else text.height
        val twoRows = top + extraTop + extra.height + textHeight + stripP.height + controls + 4.dp.roundToPx()
        val single = LINE_PAD.roundToPx() * 2 + extraTop + extra.height + stripP.height + maxOf(controls, textHeight)
        val cover = recorderM.firstOrNull()?.measure(Constraints(minWidth = full, maxWidth = full))
        val coverBottom = lerp(4.dp, LINE_PAD, motion.recorderLine).roundToPx()
        val coverTop = lerp(6.dp, LINE_PAD, motion.recorderLine).roundToPx()
        val target = if (recording && cover != null) {
            coverTop + extraTop + extra.height + cover.height + coverBottom
        } else {
            (twoRows + (single - twoRows) * line).roundToInt()
        }
        val height = settle?.height(target) ?: target
        motion.height = height
        val waveTop = if (extra.height > 0) extraTop + extra.height else 0
        val waveP = waveM.firstOrNull()?.measure(Constraints.fixed(width, (height - waveTop).coerceAtLeast(0)))
        val rtl = layoutDirection == LayoutDirection.Rtl
        if (action != null) {
            // The microphone comes first among the actions.
            val x = width - pad - actionWidth + CONTROL.toPx() / 2
            wave.origin = Offset(if (rtl) width - x else x, height - bottomPad - controls / 2f)
        }
        wave.reach = hypot(maxOf(wave.origin.x, width - wave.origin.x), maxOf(wave.origin.y - waveTop, height - wave.origin.y))
        if (cover != null) wave.recorderAt = Offset(inset.toFloat(), (height - coverBottom - cover.height).toFloat())
        recorderTop = waveTop.toFloat()
        layout(width, height) {
            val controlsY = height - bottomPad - controls
            extra.placeRelative(pad, extraTop + LINE_PAD.roundToPx())
            val rowY = top + extraTop + extra.height
            val foldedY = controlsY + (controls - text.height) / 2
            val down = ((line - 0.3f) / 0.7f).coerceAtLeast(0f)
            // A long text is gone before the closing box pushes it over the controls.
            val over = if (cover != null && line == 0f) rowY + text.height - (controlsY - stripP.height) else 0
            text.placeRelativeWithLayer(textX, (rowY + (foldedY - rowY) * down).roundToInt()) {
                alpha = (1f - over / 16.dp.toPx()).coerceIn(0f, 1f)
            }
            stripP.placeRelative(pad + 8.dp.roundToPx(), controlsY - stripP.height)
            selector?.placeRelative(pad, controlsY)
            action?.placeRelative(width - pad - actionWidth, controlsY)
            // Over the controls from the start: the box opens on it.
            held?.placeRelative(inset, controlsY - stripP.height - held.height)
            waveP?.place(0, waveTop)
            cover?.placeRelative(inset, height - coverBottom - cover.height)
        }
    }
}

/** Send or stop: a rounded square that turns into a circle with the box, always concentric with its corner. */
@Composable
internal fun ComposerMainButton(
    motion: ComposerMotion,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = OcTheme.colors.bgInverse,
    content: Color = OcTheme.colors.textInverse,
) {
    val c = OcTheme.colors
    Box(
        modifier.size(CONTROL).clip(RoundedCornerShape(percent = 50)).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val fill = if (enabled) container else c.layer02
        Box(
            Modifier.size(36.dp).drawBehind {
                val inset = lerp(10.dp, 8.dp, motion.line)
                drawRoundRect(fill, cornerRadius = CornerRadius((motion.radius - inset).toPx()))
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, Modifier.size(18.dp), tint = if (enabled) content else c.textFaint)
        }
    }
}

@Composable
internal fun ComposerChevron() {
    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = OcTheme.colors.textFaint, modifier = Modifier.padding(start = 2.dp).size(16.dp))
}

/** The agent without a frame: its dot, its name, and the sign that it can be changed. */
@Composable
internal fun ComposerAgentButton(name: String, color: Color, motion: ComposerMotion, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    Row(
        modifier
            .clip(RoundedCornerShape(OcRadius.md))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = name }
            .heightIn(min = CONTROL)
            .widthIn(min = CONTROL)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        OcStatusDot(color)
        Row(Modifier.folding(motion).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.bodyMedium, color = c.textBase, maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
            ComposerChevron()
        }
    }
}
