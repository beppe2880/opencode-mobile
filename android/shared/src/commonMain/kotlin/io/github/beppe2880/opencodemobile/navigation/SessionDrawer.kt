package io.github.beppe2880.opencodemobile.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndFieldMotion
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndHatch
import io.github.beppe2880.opencodemobile.core.domain.SwipeSensitivity
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.feature.chat.DrawerSwipeTuning
import io.github.beppe2880.opencodemobile.feature.chat.SessionDrawerPull
import io.github.beppe2880.opencodemobile.feature.chat.drawerSettlesOpen
import io.github.beppe2880.opencodemobile.feature.chat.drawerTuning
import io.github.beppe2880.opencodemobile.feature.sessions.SessionsRoute
import io.github.beppe2880.opencodemobile.shared.resources.Res
import io.github.beppe2880.opencodemobile.shared.resources.app_session_drawer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Share of the window height the session sheet takes, up to [DrawerMaxHeight]. */
private const val DRAWER_FRACTION = 0.85f
private val DrawerMaxHeight = 560.dp

/** Stiffness of the spring that settles the tablet list pane beside the chat after a release. */
internal const val DRAWER_SETTLE_STIFFNESS = 600f

// Field-bloom sheet chrome: top-start cut corner, hatch band, ink drag handle.
private val SheetCornerCut = 26.dp
private val HatchBandHeight = 18.dp
private val SheetHeaderHeight = 38.dp
private val DragHandleWidth = 40.dp
private val DragHandleHeight = 4.dp

/**
 * Where the session sheet is: [position] goes from 0 (closed, below the window) to [height]
 * (open), in pixels. Drags move it with the finger; a release settles it open or closed by
 * velocity, else by how far the drag went from where it started, both as [tuning] says
 * ([flingVelocity] in pixels). Settling rides the mech curve, not a spring.
 */
@Stable
internal class SessionDrawerState(private val scope: CoroutineScope) : SessionDrawerPull {
    var height by mutableFloatStateOf(0f)
        private set
    var position by mutableFloatStateOf(0f)
        private set

    /** The swipe sensitivity in use; set by the host as the setting changes. */
    var tuning: DrawerSwipeTuning = DrawerSwipeTuning.Medium
    var flingVelocity: Float = 0f

    /** Reduce motion in effect; the settle then jumps straight to its target. */
    var reduceMotion: Boolean = false

    /** Whether the drag in progress started from the open side; null between drags. */
    private var dragFromOpen: Boolean? = null

    /** Partly or fully on screen: the sheet is composed. */
    val visible by derivedStateOf { position > 0f }
    val isOpen by derivedStateOf { height > 0f && position >= height }

    /** Share of the sheet on screen, for the scrim. */
    val fraction: Float get() = if (height > 0f) (position / height).coerceIn(0f, 1f) else 0f

    private var settling: Job? = null

    override fun drag(delta: Float) {
        settling?.cancel()
        if (dragFromOpen == null) dragFromOpen = height > 0f && position >= height / 2
        position = (position + delta).coerceIn(0f, height)
    }

    override fun release(velocity: Float) {
        val fromOpen = dragFromOpen ?: (height > 0f && position >= height / 2)
        dragFromOpen = null
        val open = drawerSettlesOpen(position, height, velocity, flingVelocity, tuning.settleShare, fromOpen)
        settle(if (open) height else 0f)
    }

    fun open() = settle(height)

    fun close() = settle(0f)

    /** A new window height: an open sheet stays open at its new height. */
    fun resize(newHeight: Float) {
        if (newHeight == height) return
        val wasOpen = isOpen
        height = newHeight
        position = if (wasOpen) newHeight else position.coerceIn(0f, newHeight)
    }

    /** 360ms mech in, 240ms mech out; instant under reduce motion. */
    private fun settle(target: Float) {
        settling?.cancel()
        settling = scope.launch {
            val duration = when {
                reduceMotion -> 0
                target > position -> ReEndFieldMotion.SHEET_IN
                else -> ReEndFieldMotion.SHEET_OUT
            }
            animate(position, target, 0f, tween(durationMillis = duration, easing = ReEndEasing.mech)) { value, _ ->
                position = value
            }
        }
    }
}

/**
 * The chat with the session list in a field-bloom sheet from the bottom: an opaque panel with
 * a cut top-start corner, an 18dp hatch band and an ink drag handle, over an ink scrim. The
 * chat's own swipe pulls it up through the [SessionDrawerPull] handed to [content], so
 * scrolling, text selection and horizontal scrollers keep their gestures; the panel follows the
 * finger (a drag on the header band or the scrim, or the chat's swipe) and settles with the
 * mech curve. Dragging back, tapping the scrim, Back or picking a chat close it; [onOpenChat]
 * gets the picked one unless it is [currentSessionId]. [sessionsOwner] keeps the list's
 * ViewModel shared with the session list screen when it is in the back stack.
 */
@Composable
internal fun SessionDrawerHost(
    currentSessionId: String,
    sessionsOwner: ViewModelStoreOwner?,
    demo: Boolean,
    sensitivity: SwipeSensitivity,
    onOpenChat: (String) -> Unit,
    onOpenSettings: () -> Unit,
    content: @Composable (drawer: SessionDrawerPull) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // Not saved: a chat shown again (Back from Settings, recreation) starts with the list closed.
    val drawer = remember { SessionDrawerState(scope) }
    val tuning = sensitivity.drawerTuning
    val reduceMotion = ReEndTheme.reduceMotion
    SideEffect {
        drawer.tuning = tuning
        drawer.flingVelocity = with(density) { tuning.flingVelocity.toPx() }
        drawer.reduceMotion = reduceMotion
    }
    val sheetFocus = remember { FocusRequester() }
    val chatFocus = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }
    // Focus moves into the list once it is open and back to the chat once it is closed.
    LaunchedEffect(drawer.isOpen, drawer.visible) {
        if (drawer.isOpen) {
            hadFocus = true
            runCatching { sheetFocus.requestFocus() }
        } else if (!drawer.visible && hadFocus) {
            hadFocus = false
            runCatching { chatFocus.requestFocus() }
        }
    }
    val label = stringResource(Res.string.app_session_drawer)
    // The ink scrim eases in on the 200ms mech band; the sheet's own settle carries it back out.
    val scrimReveal = remember { Animatable(0f) }
    LaunchedEffect(drawer.visible) {
        if (drawer.visible) {
            if (scrimReveal.value < 1f) {
                if (reduceMotion) {
                    scrimReveal.snapTo(1f)
                } else {
                    scrimReveal.animateTo(1f, tween(durationMillis = ReEndFieldMotion.SCRIM_IN, easing = ReEndEasing.mech))
                }
            }
        } else {
            scrimReveal.snapTo(0f)
        }
    }
    // The rows inside the sheet enter once: a beat after the sheet lands (the 38ms row stagger),
    // they fade in and rise; skipped entirely under reduce motion.
    val listEnter = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(drawer.visible) {
        if (drawer.visible) {
            if (listEnter.value < 1f) {
                delay(ReEndFieldMotion.STAGGER_ROW.toLong())
                listEnter.animateTo(1f, tween(durationMillis = ReEndFieldMotion.COME, easing = ReEndEasing.snap))
            }
        } else {
            listEnter.snapTo(if (reduceMotion) 1f else 0f)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sheetHeight = (maxHeight * DRAWER_FRACTION).coerceAtMost(DrawerMaxHeight)
        val sheetHeightPx = with(density) { sheetHeight.toPx() }
        SideEffect { drawer.resize(sheetHeightPx) }
        Box(Modifier.fillMaxSize().focusRequester(chatFocus).focusable()) {
            content(drawer)
        }
        // Composed only while partly or fully on screen, so the list refreshes only then. The
        // drag sits on this box, which does not move, rather than on the moving panel.
        if (drawer.visible) Box(Modifier.fillMaxSize().drawerDrag(drawer, tuning)) {
            // Ink at 50%, fading with the sheet; no blur.
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = drawer.fraction * scrimReveal.value }
                    .background(ReEndTheme.colors.foreground.copy(alpha = 0.5f))
                    .pointerInput(drawer) { detectTapGestures { drawer.close() } }
                    .semantics {
                        onClick {
                            drawer.close()
                            true
                        }
                    }
                    .testTag("chat_session_drawer_scrim"),
            )
            Surface(
                color = ReEndTheme.colors.surface1,
                shape = CutCornerShape(topStart = SheetCornerCut),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(sheetHeight)
                    // Mirrored by the geometry itself: 0 offset is fully up, height px is fully down.
                    .offset { IntOffset(0, (drawer.height - drawer.position).roundToInt()) }
                    .semantics { paneTitle = label }
                    .focusRequester(sheetFocus)
                    .focusable()
                    .testTag("chat_session_drawer"),
            ) {
                Column(Modifier.fillMaxSize()) {
                    // The hatch band and the drag handle close the sheet when dragged down.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(SheetHeaderHeight)
                            .drawerDrag(drawer, tuning),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(HatchBandHeight)
                                .reEndHatch(ReEndTheme.colors.foreground),
                        )
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp)
                                .width(DragHandleWidth)
                                .height(DragHandleHeight)
                                .background(ReEndTheme.colors.foreground),
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .graphicsLayer {
                                alpha = listEnter.value
                                translationY = (1f - listEnter.value) * 12.dp.toPx()
                            },
                    ) {
                        val list: @Composable () -> Unit = {
                            SessionsRoute(
                                onOpenChat = { id ->
                                    if (id == currentSessionId) drawer.close() else onOpenChat(id)
                                },
                                onOpenSettings = {
                                    drawer.close()
                                    onOpenSettings()
                                },
                                selectedSessionId = currentSessionId,
                                demo = demo,
                                inDrawer = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (sessionsOwner != null) CompositionLocalProvider(LocalViewModelStoreOwner provides sessionsOwner, content = list) else list()
                    }
                }
            }
        }
    }
    // After the chat, so it gets Back before the chat's own handlers while the list shows.
    OcBackHandler(enabled = drawer.visible) { drawer.close() }
}

/**
 * Vertical drags over the sheet or its scrim move it; down closes, up opens. Must sit on a
 * node that does not move with the sheet.
 */
private fun Modifier.drawerDrag(drawer: SessionDrawerState, tuning: DrawerSwipeTuning): Modifier = pointerInput(drawer, tuning) {
    val velocity = VelocityTracker()
    detectVerticalDragGestures(
        onDragStart = { velocity.resetTracking() },
        onDragEnd = { drawer.release(-velocity.calculateVelocity().y) },
        onDragCancel = { drawer.release(0f) },
        onVerticalDrag = { change, dragAmount ->
            change.consume()
            velocity.addPosition(change.uptimeMillis, change.position)
            drawer.drag(-dragAmount)
        },
    )
}
