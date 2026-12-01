package io.github.beppe2880.opencodemobile.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.selios.reend.platform.ReEndHaptics
import com.selios.reend.platform.rememberReEndHaptics
import io.github.beppe2880.opencodemobile.core.domain.EffectsLevel

/**
 * Haptic bridge for the real app interactions.
 *
 * ReEnd's gesture components already consult [com.selios.reend.platform.LocalReEndHaptics]; the
 * app provides this wrapper so ordinary buttons, rows, chips and permission actions use the
 * same vocabulary and obey the `EffectsLevel.Off` accessibility choice.
 */
class TacticalHaptics(
    private val delegate: ReEndHaptics?,
    private val enabled: Boolean = true,
) : ReEndHaptics {
    override fun selection() {
        if (enabled) delegate?.selection()
    }

    override fun confirm() {
        if (enabled) delegate?.confirm()
    }

    override fun reject() {
        if (enabled) delegate?.reject()
    }

    override fun longPress() {
        if (enabled) delegate?.longPress()
    }
}

val LocalTacticalHaptics = staticCompositionLocalOf { TacticalHaptics(null, enabled = false) }

@Composable
fun rememberTacticalHaptics(): TacticalHaptics {
    val delegate = rememberReEndHaptics()
    val level = LocalEffectsLevel.current
    return remember(delegate, level) {
        TacticalHaptics(delegate, enabled = level != EffectsLevel.Off)
    }
}
