package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * How things move on this platform: every expanding row, fade and size change takes its animation
 * from here ([OcTheme.motion]). [stiffness] is the spring of small interface changes. When
 * [reduced], nothing moves or resizes gradually: what appears only fades in.
 */
@Immutable
class OcMotion(private val stiffness: Float, private val pageOutMs: Int, private val pageInMs: Int, val reduced: Boolean = false) {
    val sizeSpec: FiniteAnimationSpec<IntSize> =
        if (reduced) snap() else spring(stiffness = stiffness, visibilityThreshold = IntSize.VisibilityThreshold)

    val placementSpec: FiniteAnimationSpec<IntOffset> =
        if (reduced) snap() else spring(stiffness = stiffness, visibilityThreshold = IntOffset.VisibilityThreshold)

    val fadeSpec: FiniteAnimationSpec<Float> = if (reduced) tween(REDUCED_FADE_MS) else spring(stiffness = stiffness)

    /** Brings back what a finger dragged and let go, in pixels; also when [reduced], as it finishes the gesture. */
    val settleSpec: FiniteAnimationSpec<Float> = spring(stiffness = stiffness, visibilityThreshold = 0.5f)

    val fadeIn: EnterTransition = fadeIn(fadeSpec)
    val fadeOut: ExitTransition = fadeOut(fadeSpec)

    fun expand(from: Alignment.Vertical = Alignment.Bottom): EnterTransition = fadeIn + expandVertically(sizeSpec, expandFrom = from)

    /** At once when [reduced]: a fade would leave the closed space empty until it ends. */
    fun collapse(towards: Alignment.Vertical = Alignment.Bottom): ExitTransition =
        if (reduced) ExitTransition.None else fadeOut + shrinkVertically(sizeSpec, shrinkTowards = towards)

    fun popIn(initialScale: Float = 0f): EnterTransition = if (reduced) fadeIn else fadeIn + scaleIn(fadeSpec, initialScale)

    fun popOut(targetScale: Float = 0f): ExitTransition = if (reduced) fadeOut else fadeOut + scaleOut(fadeSpec, targetScale)

    /** One page of a screen replaces another in place: the old one fades out, then the new one fades and grows in. */
    fun page(): ContentTransform {
        val spec = tween<Float>(pageInMs, delayMillis = pageOutMs)
        val enter = if (reduced) fadeIn(spec) else fadeIn(spec) + scaleIn(spec, initialScale = 0.92f)
        return enter togetherWith fadeOut(tween(pageOutMs))
    }

    companion object {
        /** The defaults of Compose, used on Android. */
        val Standard = OcMotion(Spring.StiffnessMediumLow, pageOutMs = 90, pageInMs = 220)
    }
}

private const val REDUCED_FADE_MS = 150

internal val LocalOcMotion = staticCompositionLocalOf { OcMotion.Standard }

/** The motion of this platform, following its reduced motion setting while the app runs. */
@Composable
internal expect fun rememberPlatformMotion(): OcMotion
