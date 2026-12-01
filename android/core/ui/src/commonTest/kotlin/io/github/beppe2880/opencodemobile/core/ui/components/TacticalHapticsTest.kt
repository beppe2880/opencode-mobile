package io.github.beppe2880.opencodemobile.core.ui.components

import com.selios.reend.platform.ReEndHaptics
import kotlin.test.Test
import kotlin.test.assertEquals

class TacticalHapticsTest {
    private class Recorder : ReEndHaptics {
        var selections = 0
        var confirms = 0
        var rejects = 0
        var longPresses = 0

        override fun selection() {
            selections++
        }

        override fun confirm() {
            confirms++
        }

        override fun reject() {
            rejects++
        }

        override fun longPress() {
            longPresses++
        }
    }

    @Test
    fun forwardsTheWholeHapticVocabularyWhenEnabled() {
        val recorder = Recorder()
        val haptics = TacticalHaptics(recorder)
        haptics.selection()
        haptics.confirm()
        haptics.reject()
        haptics.longPress()
        assertEquals(1, recorder.selections)
        assertEquals(1, recorder.confirms)
        assertEquals(1, recorder.rejects)
        assertEquals(1, recorder.longPresses)
    }

    @Test
    fun effectsOffSilencesEveryHaptic() {
        val recorder = Recorder()
        val haptics = TacticalHaptics(recorder, enabled = false)
        haptics.selection()
        haptics.confirm()
        haptics.reject()
        haptics.longPress()
        assertEquals(0, recorder.selections)
        assertEquals(0, recorder.confirms)
        assertEquals(0, recorder.rejects)
        assertEquals(0, recorder.longPresses)
    }
}
