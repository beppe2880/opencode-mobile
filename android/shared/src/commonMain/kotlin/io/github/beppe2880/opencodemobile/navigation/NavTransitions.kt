package io.github.beppe2880.opencodemobile.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.navigation.NavBackStackEntry

internal typealias NavEnter = AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition
internal typealias NavExit = AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition
internal typealias NavSwipeEnter = AnimatedContentTransitionScope<NavBackStackEntry>.(swipeEdge: Int) -> EnterTransition
internal typealias NavSwipeExit = AnimatedContentTransitionScope<NavBackStackEntry>.(swipeEdge: Int) -> ExitTransition

/** How screens replace each other: opening one, going back, and going back with the system gesture. */
internal class NavTransitions(
    val enter: NavEnter,
    val exit: NavExit,
    val popEnter: NavEnter,
    val popExit: NavExit,
    val swipeEnter: NavSwipeEnter,
    val swipeExit: NavSwipeExit,
)

/** The transitions of this platform; [reducedMotion] replaces the slides with a fade where the app draws them. */
internal expect fun navTransitions(reducedMotion: Boolean): NavTransitions
