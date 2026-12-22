package io.github.beppe2880.opencodemobile.navigation

import androidx.navigation.compose.DefaultNavTransitions

private val AndroidTransitions = NavTransitions(
    enter = DefaultNavTransitions.enterTransition,
    exit = DefaultNavTransitions.exitTransition,
    popEnter = DefaultNavTransitions.popEnterTransition(DefaultNavTransitions.enterTransition),
    popExit = DefaultNavTransitions.popExitTransition(DefaultNavTransitions.exitTransition),
    swipeEnter = DefaultNavTransitions.predictivePopEnterTransition,
    swipeExit = DefaultNavTransitions.predictivePopExitTransition,
)

/** The defaults of Navigation: the system already ends them at once when animations are off. */
internal actual fun navTransitions(reducedMotion: Boolean): NavTransitions = AndroidTransitions
