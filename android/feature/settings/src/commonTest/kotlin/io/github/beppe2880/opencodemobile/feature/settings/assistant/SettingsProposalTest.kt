package io.github.beppe2880.opencodemobile.feature.settings.assistant

import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.ChatHeaderLine
import io.github.beppe2880.opencodemobile.core.domain.ChatSwipe
import io.github.beppe2880.opencodemobile.core.domain.UnfoldedLayout
import io.github.beppe2880.opencodemobile.core.ui.platform.ScreenCapabilities
import io.github.beppe2880.opencodemobile.feature.settings.customize.SettingOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsProposalTest {

    private val phone = SettingsDevice(ScreenCapabilities.Phone, notifications = true, notificationsAllowed = true, updatedByStore = false)
    private val defaults = AppSettings()

    private fun draft(vararg changes: Pair<String, String>) = ProposalDraft("Done", changes.map { DraftChange(it.first, it.second, "why") })
    private fun SettingsProposal.values() = changes.map { it.option to it.value }
    private fun SettingsProposal.reasons() = discarded.map { it.setting to it.reason }

    @Test
    fun `only allowed changes are kept and the rest says why`() {
        val proposal = draft(
            "ShowCost" to "false",
            "Turbo" to "true",
            "AppLock" to "false",
            "VoiceKey" to "sk-x",
            "Notifications" to "false",
            "ChatTextSize" to "9000",
            "ListWidth" to "40",
            "ShowReasoning" to "true",
        ).validated(defaults, phone)

        assertEquals(listOf(SettingOption.ShowCost to "false"), proposal.values())
        assertEquals(
            listOf(
                "Turbo" to DiscardReason.Unknown,
                "AppLock" to DiscardReason.Protected,
                "VoiceKey" to DiscardReason.Protected,
                "Notifications" to DiscardReason.Protected,
                "ChatTextSize" to DiscardReason.InvalidValue,
                "ListWidth" to DiscardReason.Unavailable,
                "ShowReasoning" to DiscardReason.Unchanged,
            ),
            proposal.reasons(),
        )
        assertEquals(defaults.copy(showCost = false), proposal.applyTo(defaults))
    }

    @Test
    fun `nothing changes without an accepted change`() {
        val proposal = draft("ShowCost" to "false", "LiveReads" to "true").validated(defaults, phone)
        assertEquals(defaults, proposal.toggledAll(false).applyTo(defaults))
        val one = proposal.toggled(SettingOption.ShowCost, false, defaults, phone)
        assertEquals(defaults.copy(liveReads = true), one.applyTo(defaults))
    }

    @Test
    fun `a change brings the parents that are off`() {
        val settings = AppSettings(followRunningTools = false, liveShell = false)
        val proposal = draft("LiveInterval" to "300").validated(settings, phone)
        assertEquals(
            listOf(SettingOption.FollowRunning to "true", SettingOption.LiveShell to "true", SettingOption.LiveInterval to "300"),
            proposal.values(),
        )
        assertEquals(listOf(SettingOption.LiveInterval, SettingOption.LiveInterval, null), proposal.changes.map { it.neededBy })

        // Without a parent the change has no effect: it goes with it, and brings it back.
        val without = proposal.toggled(SettingOption.FollowRunning, false, settings, phone)
        assertEquals(emptyList(), without.accepted.map { it.option }.filter { it == SettingOption.LiveInterval })
        val again = without.toggled(SettingOption.LiveInterval, true, settings, phone)
        assertTrue(again.changes.all { it.accepted })
    }

    @Test
    fun `parents that are a choice take the one that applies`() {
        val drawer = draft("SwipeSensitivity" to "High").validated(AppSettings(chatSwipe = ChatSwipe.Off), phone)
        assertEquals(ChatSwipe.SessionDrawer, drawer.applyTo(AppSettings(chatSwipe = ChatSwipe.Off)).chatSwipe)

        val folder = AppSettings(chatHeaderLine = ChatHeaderLine.Folder)
        assertEquals(ChatHeaderLine.FolderBranchFiles, draft("HeaderStyle" to "Full").validated(folder, phone).applyTo(folder).chatHeaderLine)

        val panel = AppSettings(splitView = false, unfoldedLayout = UnfoldedLayout.ListPanel, listPaneHandle = false)
        val foldable = phone.copy(screen = ScreenCapabilities.Foldable)
        val split = draft("BackShowsList" to "false").validated(panel, foldable).applyTo(panel)
        assertEquals(AppSettings(backShowsList = false), split)
    }

    @Test
    fun `a change whose parent the proposal turns off is a conflict`() {
        val proposal = draft("FollowRunning" to "false", "LiveReads" to "true").validated(defaults, phone)
        assertEquals(listOf(SettingOption.FollowRunning to "false"), proposal.values())
        assertEquals(listOf("LiveReads" to DiscardReason.Conflict), proposal.reasons())
    }

    @Test
    fun `options that need something out of reach are not offered`() {
        val offered = offeredOptions(defaults, phone)
        // The cloud voice is never turned on from here, notifications need the system.
        assertFalse(SettingOption.VoiceHold in offered)
        assertTrue(SettingOption.NotifyFinished in offered)
        assertFalse(SettingOption.NotifyFinished in offeredOptions(AppSettings(notifications = false), phone))
        assertFalse(SettingOption.NotifyFinished in offeredOptions(defaults, phone.copy(notificationsAllowed = false)))
        assertFalse(SettingOption.NotifyFinished in offeredOptions(defaults, phone.copy(notifications = false)))
        assertFalse(SettingOption.SplitView in offered)
        assertTrue(SettingOption.SplitView in offeredOptions(defaults, phone.copy(screen = ScreenCapabilities.Tablet)))
        assertTrue(SettingOption.UpdateNotice in offered)
        assertFalse(SettingOption.UpdateNotice in offeredOptions(defaults, phone.copy(updatedByStore = true)))
        // Reachable by turning its parent on.
        assertTrue(SettingOption.LiveReads in offeredOptions(AppSettings(followRunningTools = false), phone))
    }

    @Test
    fun `the size of all text goes before the size of one kind`() {
        val proposal = draft("CodeTextSize" to "100", "TextSize" to "85", "ChatTextSize" to "85").validated(defaults, phone)
        // Code stays at 100 while everything else shrinks; the chat is already part of it.
        assertEquals(listOf(SettingOption.TextSize to "85", SettingOption.CodeTextSize to "100"), proposal.values())
        assertEquals(listOf("ChatTextSize" to DiscardReason.Unchanged), proposal.reasons())
        val applied = proposal.applyTo(defaults)
        assertEquals(0.85f, applied.interfaceTextScale)
        assertEquals(1f, applied.codeTextScale)
    }

    @Test
    fun `undo restores the values before and keeps later changes`() {
        val before = AppSettings(chatTextScale = 0.8123f, terminalFontFile = "mine", followRunningTools = false)
        val proposal = draft("TextSize" to "115", "TerminalFont" to "System", "LiveReads" to "true").validated(before, phone)
        val after = proposal.applyTo(before)
        val applied = AppliedChanges(proposal.accepted.map { it.option }, before)
        assertEquals(before, after.undoing(applied))
        assertEquals(before.copy(showCost = false), after.copy(showCost = false).undoing(applied))
    }

    @Test
    fun `the last value of a repeated setting counts and texts are made plain`() {
        val proposal = ProposalDraft(
            "One\n\ntwo\u0007 " + "x".repeat(900),
            listOf(DraftChange("ShowCost", "true", ""), DraftChange("ShowCost", " false ", "a\n\tb"), DraftChange("z".repeat(500), "y".repeat(500), "")),
        ).validated(defaults, phone)
        assertEquals("false", proposal.changes.single().value)
        assertEquals("a b", proposal.changes.single().reason)
        assertTrue(proposal.summary.startsWith("One two x") && proposal.summary.length <= 400)
        assertTrue(proposal.discarded.single().let { it.setting.length <= 60 && it.value.length <= 60 })
    }

    @Test
    fun `answers are read leniently and anything else is refused`() {
        val json = """{"summary":"S","changes":[{"setting":"ShowCost","value":false,"reason":"r"},{"setting":"LiveReads"},"x",{"value":"1"}]}"""
        val expected = ProposalDraft("S", listOf(DraftChange("ShowCost", "false", "r")))
        assertEquals(expected, parseDraft(json))
        assertEquals(expected, parseDraft("```json\n$json\n```"))
        listOf("", "Sure! Here you go", "[]", "{}", """{"changes":{}}""", """{"summary":"S","chan""").forEach { assertNull(parseDraft(it), it) }
    }

    /** The card of a chat grows with the answer: at every character it is a start of the final list. */
    @Test
    fun `an answer still being written gives its complete changes`() {
        val answer = """{"summary": "Say \"hi\"", "changes": [""" +
            """{"setting":"ShowCost","value":"false","reason":"a } ] \" b"}, {"setting":"LiveReads","value":"true","reason":"r"}]}"""
        val whole = parseDraft(answer)!!
        var seen = 0
        for (end in 0..answer.length) {
            val partial = parsePartialDraft(answer.take(end))
            assertEquals(whole.changes.take(partial.changes.size), partial.changes)
            assertTrue(partial.changes.size >= seen, "at $end")
            assertTrue(partial.summary == "" || partial.summary == whole.summary)
            seen = partial.changes.size
        }
        assertEquals(whole, parsePartialDraft(answer))
        assertEquals(ProposalDraft("", emptyList()), parsePartialDraft("Sure, "))
    }

    @Test
    fun `an adjustment repeats the checked proposal and says what was rejected`() {
        val proposal = draft("ShowCost" to "false", "Turbo" to "1", "LiveReads" to "true").validated(defaults, phone)
        val again = parseDraft(proposal.asAnswer())!!.validated(defaults, phone)
        assertEquals(proposal.values(), again.values())
        assertEquals("smaller", proposal.adjustment("smaller"))
        assertEquals("smaller\n\n(Changes I rejected: ShowCost)", proposal.toggled(SettingOption.ShowCost, false, defaults, phone).adjustment("smaller"))
    }
}
