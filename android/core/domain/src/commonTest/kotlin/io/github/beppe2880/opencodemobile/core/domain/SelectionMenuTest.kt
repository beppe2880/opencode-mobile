package io.github.beppe2880.opencodemobile.core.domain

import io.github.beppe2880.opencodemobile.core.domain.SelectionAction.Ask
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction.Copy
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction.LookUp
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction.OtherApps
import io.github.beppe2880.opencodemobile.core.domain.SelectionAction.Share
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SelectionMenuTest {
    private val translate = AppTextAction("com.translate", "com.translate.Tap")
    private val search = AppTextAction("org.search", ".Search")
    private val android = SelectionAction.entries - LookUp - SelectionAction.Translate

    @Test
    fun entriesComeBackFromTheirIds() {
        (SelectionAction.entries + translate).forEach { assertEquals(it, SelectionMenuItem.of(it.id)) }
        listOf("", "nope", "a/", "a/b/c").forEach { assertNull(SelectionMenuItem.of(it), it) }
    }

    @Test
    fun onlyWhatTheDeviceHasIsShown() {
        val menu = listOf(Copy, LookUp, translate, Ask, OtherApps)
        assertEquals(listOf(Copy, translate, Ask, search), menu.onDevice(android, listOf(search, translate)))
        assertEquals(listOf(Copy, LookUp, Ask), menu.onDevice(SelectionAction.entries - OtherApps, emptyList()))
    }

    @Test
    fun threeActionsAreInSightAndTheSettingIsFirstBehindTheDots() {
        val menu = SelectionAction.defaults.onDevice(android, listOf(translate))
        assertEquals(listOf(Copy, Ask, SelectionAction.SelectAll), menu.atHand())
        assertEquals(listOf(SelectionAction.Settings, Share, SelectionAction.Speak, translate), menu.underMore())
        assertEquals(listOf(Copy, Ask), listOf(Copy, Ask).atHand())
        assertEquals(emptyList(), listOf(Copy, Ask).underMore())
        // One stays in sight whatever is turned off before the dots.
        val dotsFirst = listOf(SelectionAction.More, Share, Copy)
        assertEquals(listOf(Share), dotsFirst.atHand())
        assertEquals(listOf(Copy), dotsFirst.underMore())
    }

    @Test
    fun turningOneAppOffKeepsTheOthers() {
        val menu = listOf(Copy, OtherApps, Share)
        assertEquals(listOf(Copy, search, Share), menu.without(translate, listOf(translate, search)))
        assertEquals(listOf(OtherApps, Share), menu.without(Copy, listOf(translate, search)))
    }

    @Test
    fun swappingNamesTheAppsOnlyWhenOneMoves() {
        val apps = listOf(translate, search)
        assertEquals(listOf(Ask, LookUp, Copy, OtherApps), listOf(Copy, LookUp, Ask, OtherApps).swapped(Copy, Ask, apps))
        assertEquals(listOf(Copy, translate, Ask, search), listOf(Copy, Ask, OtherApps).swapped(Ask, translate, apps))
    }
}
