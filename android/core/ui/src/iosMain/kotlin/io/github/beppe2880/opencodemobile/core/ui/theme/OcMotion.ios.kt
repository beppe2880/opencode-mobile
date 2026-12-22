package io.github.beppe2880.opencodemobile.core.ui.theme

import androidx.compose.runtime.Composable
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberReducedMotion

private const val IOS_STIFFNESS = 900f
private const val IOS_PAGE_OUT_MS = 60
private const val IOS_PAGE_IN_MS = 140

private val IosMotion = OcMotion(IOS_STIFFNESS, IOS_PAGE_OUT_MS, IOS_PAGE_IN_MS)
private val IosReducedMotion = OcMotion(IOS_STIFFNESS, IOS_PAGE_OUT_MS, IOS_PAGE_IN_MS, reduced = true)

@Composable
internal actual fun rememberPlatformMotion(): OcMotion = if (rememberReducedMotion()) IosReducedMotion else IosMotion
