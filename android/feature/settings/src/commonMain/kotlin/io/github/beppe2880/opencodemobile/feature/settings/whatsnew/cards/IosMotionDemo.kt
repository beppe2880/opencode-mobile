package io.github.beppe2880.opencodemobile.feature.settings.whatsnew.cards

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoFinger
import io.github.beppe2880.opencodemobile.feature.settings.whatsnew.DemoLoop
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val PUSH_MS = 300
private const val SETTLE_MS = 120

/** A chat slides in at once over the list, then follows the finger back from the screen edge. */
@Composable
internal fun IosMotionDemo(active: Boolean) {
    val finger = remember { DemoFinger() }
    // Share of the chat that is off screen: 0 covers the list, 1 is gone.
    val away = remember { Animatable(0f) }
    var dragFrom by remember { mutableStateOf<Float?>(null) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var width by remember { mutableFloatStateOf(1f) }
    val toEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val shown = { dragFrom?.let { (abs(finger.position.x - it) / width).coerceIn(0f, 1f) } ?: away.value }
    DemoLoop(active, finalFrame = {
        finger.hide()
        dragFrom = null
        away.snapTo(0.4f)
    }) {
        dragFrom = null
        away.snapTo(1f)
        delay(700)
        val h = size.height.toFloat()
        finger.show(Offset(width * 0.5f, h * 0.32f))
        finger.tap()
        away.animateTo(0f, tween(PUSH_MS))
        delay(900)
        val edge = if (toEnd > 0) width * 0.04f else width * 0.96f
        finger.moveTo(Offset(edge, h * 0.6f))
        dragFrom = edge
        finger.drag(Offset(edge + toEnd * width * 0.6f, h * 0.6f), durationMillis = 900)
        away.snapTo(shown())
        dragFrom = null
        away.animateTo(1f, tween(SETTLE_MS, easing = LinearEasing))
        finger.hide()
        delay(900)
    }
    val c = OcTheme.colors
    Box(
        Modifier.fillMaxSize().clipToBounds().onSizeChanged {
            size = it
            width = it.width.coerceAtLeast(1).toFloat()
        },
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = -toEnd * width / 4 * (1f - shown()) }) { AChatList() }
        Box(Modifier.fillMaxSize().graphicsLayer { translationX = toEnd * width * shown() }.background(c.bgBase)) { AMiniChat() }
        finger.Draw()
    }
}
