package io.github.beppe2880.opencodemobile.navigation

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.unveilIn
import androidx.compose.animation.veilOut
import androidx.navigationevent.NavigationEvent.Companion.EDGE_LEFT

/** Opening a screen and going back, a little ahead of a UIKit navigation controller at every moment. */
private const val PUSH_MS = 350
private val PushEasing = CubicBezierEasing(0.2833f, 0.99f, 0.31833f, 0.99f)

/**
 * The whole swipe back. While the finger is down only the share of it matters; after the release
 * the rest runs at this pace, so it is also how fast the screens settle.
 */
private const val SWIPE_MS = 250
private const val FADE_MS = 200

private const val PARALLAX = 4

@OptIn(ExperimentalAnimationApi::class)
private val Slides = NavTransitions(
    enter = { slideIntoContainer(SlideDirection.Start, tween(PUSH_MS, easing = PushEasing)) },
    exit = {
        slideOutOfContainer(SlideDirection.Start, tween(PUSH_MS, easing = PushEasing)) { it / PARALLAX } +
            veilOut(tween(PUSH_MS, easing = PushEasing))
    },
    popEnter = {
        slideIntoContainer(SlideDirection.End, tween(PUSH_MS, easing = PushEasing)) { it / PARALLAX } +
            unveilIn(tween(PUSH_MS, easing = PushEasing))
    },
    popExit = { slideOutOfContainer(SlideDirection.End, tween(PUSH_MS, easing = PushEasing)) },
    // Linear: the screens stay under the finger.
    swipeEnter = { edge ->
        slideIntoContainer(swipeDirection(edge), tween(SWIPE_MS, easing = LinearEasing)) { it / PARALLAX } +
            unveilIn(tween(SWIPE_MS, easing = LinearEasing))
    },
    swipeExit = { edge -> slideOutOfContainer(swipeDirection(edge), tween(SWIPE_MS, easing = LinearEasing)) },
)

/** Fades the screen on top over the one below; the swipe back still follows the finger. */
private val Fades = NavTransitions(
    enter = { fadeIn(tween(FADE_MS)) },
    exit = { ExitTransition.KeepUntilTransitionsFinished },
    popEnter = { EnterTransition.None },
    popExit = { fadeOut(tween(FADE_MS)) },
    swipeEnter = Slides.swipeEnter,
    swipeExit = Slides.swipeExit,
)

private fun swipeDirection(edge: Int) = if (edge == EDGE_LEFT) SlideDirection.Right else SlideDirection.Left

internal actual fun navTransitions(reducedMotion: Boolean): NavTransitions = if (reducedMotion) Fades else Slides
