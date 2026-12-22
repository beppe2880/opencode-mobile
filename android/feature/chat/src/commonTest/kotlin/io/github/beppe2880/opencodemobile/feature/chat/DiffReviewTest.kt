package io.github.beppe2880.opencodemobile.feature.chat

import io.github.beppe2880.opencodemobile.core.domain.ChangesScope
import io.github.beppe2880.opencodemobile.core.domain.FileDiff
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLine
import io.github.beppe2880.opencodemobile.core.ui.diff.DiffLineKind
import io.github.beppe2880.opencodemobile.core.ui.diff.UnifiedDiff
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DiffReviewTest {
    private val patch = """
        @@ -10,4 +10,5 @@ class Session
         data class Session(
        -    val id: String,
        +    val id: SessionId,
        +    val title: String,
             val directory: String,
        @@ -40,2 +41,2 @@
         fun close() {
        -    stop()
        +    stop(now = true)
    """.trimIndent()

    private val file = FileDiff("/w/app/Session.kt", "modified", 3, 2, patch)
    private val lines = UnifiedDiff.parse(patch)

    private fun state(vararg files: FileDiff, scope: ChangesScope = ChangesScope.Session) =
        ChatState(directory = "/w", changes = ChangesPanel(scope, files.toList(), loading = false))

    private fun note(id: String, path: String, range: IntRange, comment: String = "c$id", scope: ChangesScope = ChangesScope.Session) =
        ReviewNote(id, path, scope, lines.reviewLines(range)!!, comment)

    @Test
    fun aTapSelectsALineASecondTapARangeAndATapOnTheOnlyLineClearsIt() {
        var s = state(file)
        s = s.selectDiffLine(file.path, 2)
        assertEquals(2..2, s.diffSelection!!.range)
        s = s.selectDiffLine(file.path, 4)
        assertEquals(2..4, s.diffSelection!!.range)
        // A range starts over where tapped.
        s = s.selectDiffLine(file.path, 1)
        assertEquals(1..1, s.diffSelection!!.range)
        // Upwards works the same.
        assertEquals(2..4, state(file).selectDiffLine(file.path, 4).selectDiffLine(file.path, 2).diffSelection?.range)
        assertNull(s.selectDiffLine(file.path, 1).diffSelection)
    }

    @Test
    fun hunkHeadersAndUnknownFilesCannotBeSelected() {
        val s = state(file)
        assertNull(s.selectDiffLine(file.path, 0).diffSelection)
        assertNull(s.selectDiffLine("/w/other.kt", 2).diffSelection)
        assertNull(s.selectDiffLine(file.path, 99).diffSelection)
        assertNull(ChatState().selectDiffLine(file.path, 2).diffSelection)
    }

    @Test
    fun aTapInAnotherFileWithTheSameNameStartsItsOwnSelection() {
        val twin = FileDiff("/w/lib/Session.kt", "modified", 3, 2, patch)
        val s = state(file, twin).selectDiffLine(file.path, 1).selectDiffLine(twin.path, 3)
        assertEquals(DiffSelection(twin.path, ChangesScope.Session, patch, 3, 3), s.diffSelection)
    }

    @Test
    fun commentingKeepsTheExactLinesAndReopensTheNoteOnTheSameLines() {
        var s = state(file).selectDiffLine(file.path, 2).selectDiffLine(file.path, 4).commentOnSelection()
        val editor = s.reviewEditor!!
        assertNull(editor.noteId)
        assertEquals(
            listOf(
                DiffLine(DiffLineKind.Removed, 11, null, "    val id: String,"),
                DiffLine(DiffLineKind.Added, null, 11, "    val id: SessionId,"),
                DiffLine(DiffLineKind.Added, null, 12, "    val title: String,"),
            ),
            editor.lines,
        )
        s = s.copy(review = listOf(ReviewNote("n1", file.path, ChangesScope.Session, editor.lines, "Why?")), reviewEditor = null)
        val again = s.selectDiffLine(file.path, 2).selectDiffLine(file.path, 4).commentOnSelection().reviewEditor!!
        assertEquals("n1", again.noteId)
        assertEquals("Why?", again.comment)
    }

    @Test
    fun onlyACurrentNoteOfTheSameScopeIsReopened() {
        val lines = lines.reviewLines(2..4)!!
        val folder = ReviewNote("f", file.path, ChangesScope.Folder, lines, "From the folder")
        val outdated = ReviewNote("o", file.path, ChangesScope.Session, lines, "Old", outdated = true)
        val selected = state(file).selectDiffLine(file.path, 2).selectDiffLine(file.path, 4)

        val fresh = selected.copy(review = listOf(folder, outdated)).commentOnSelection().reviewEditor!!
        assertNull(fresh.noteId)
        assertEquals("", fresh.comment)
        assertEquals(ChangesScope.Session, fresh.scope)

        val current = outdated.copy(id = "c", outdated = false)
        assertEquals("c", selected.copy(review = listOf(folder, outdated, current)).commentOnSelection().reviewEditor?.noteId)
    }

    @Test
    fun anOutdatedNoteMarksNothingWhereAnotherScopeStillShowsItsLines() {
        val outdated = note("1", file.path, 2..3, scope = ChangesScope.Folder).copy(outdated = true)
        assertEquals(emptySet(), lines.notedIndices(file.path, listOf(outdated)))
        assertEquals(setOf(2, 3), lines.notedIndices(file.path, listOf(outdated.copy(outdated = false))))
    }

    @Test
    fun aSelectionMustStartAndEndOnCodeLinesButMaySpanAGap() {
        assertNull(lines.reviewLines(0..2))
        assertNull(lines.reviewLines(3..6))
        val across = lines.reviewLines(5..8)!!
        assertEquals(DiffLineKind.Hunk, across[1].kind)
        assertEquals(12..41, across.oldSpan())
        assertEquals(13..41, across.newSpan())
    }

    @Test
    fun locationsNameBothSidesAndRemovedLines() {
        assertEquals("old line 11, new lines 11-12", note("a", file.path, 2..4).location())
        assertEquals("old line 11 (removed)", note("b", file.path, 2..2).location())
        assertEquals("new line 12", note("c", file.path, 4..4).location())
        assertEquals("old line 10, new line 10", note("d", file.path, 1..1).location())
    }

    @Test
    fun thePromptKeepsPathsLineNumbersExcerptsAndCommentsInOrder() {
        val notes = listOf(
            note("2", "/w/lib/Session.kt", 9..9, "Name the flag"),
            note("1", file.path, 2..4, "Keep the old type?\nIt is public."),
            note("3", file.path, 1..1, "Fine"),
        )
        assertEquals(
            """
            Review comments on the changes:

            1. `lib/Session.kt` new line 42
            ```diff
            +    stop(now = true)
            ```
            Name the flag

            2. `app/Session.kt` old line 10, new line 10
            ```diff
             data class Session(
            ```
            Fine

            3. `app/Session.kt` old line 11, new lines 11-12
            ```diff
            -    val id: String,
            +    val id: SessionId,
            +    val title: String,
            ```
            Keep the old type?
            It is public.
            """.trimIndent(),
            reviewPrompt(notes, "/w"),
        )
    }

    @Test
    fun thePromptShowsGapsOutdatedNotesAndFencesLongerThanTheCode() {
        val gap = note("1", file.path, 5..8).copy(outdated = true)
        val ticks = ReviewNote("2", "/elsewhere/a.md", ChangesScope.Folder, listOf(DiffLine(DiffLineKind.Added, null, 1, "```kotlin\tx")), "Fence")
        val prompt = reviewPrompt(listOf(gap, ticks), "/w")
        assertTrue("`app/Session.kt` old lines 12-41, new lines 13-41 (the diff has changed since)" in prompt, prompt)
        assertTrue("     val directory: String,\n@@ -40,2 +41,2 @@\n fun close() {\n-    stop()" in prompt, prompt)
        // Outside the folder the path stays absolute; tabs and backticks are kept as they are.
        assertTrue("`/elsewhere/a.md` new line 1\n````diff\n+```kotlin\tx\n````\nFence" in prompt, prompt)
    }

    @Test
    fun theReviewAlwaysGoesAfterTheText() {
        val review = "Review comments on the changes:\n\n1. x"
        assertEquals(review, withReview("", review))
        assertEquals(review, withReview("  \n", review))
        assertEquals("Please fix\n\n$review", withReview("Please fix  \n", review))
        assertEquals("/undo\n\n$review", withReview("/undo", review))
    }

    @Test
    fun aSentReviewIsReadBackWithItsTextLinesAndComments() {
        val notes = listOf(
            note("1", file.path, 2..4, "Keep the old type?\n\nIt is public."),
            note("2", "/w/lib/Session.kt", 9..9, "Name the flag"),
            note("3", file.path, 5..8).copy(outdated = true),
            ReviewNote("4", "/elsewhere/a`b.md", ChangesScope.Folder, listOf(DiffLine(DiffLineKind.Added, null, 1, "```kotlin")), "Fence"),
        )
        val sent = withReview("Please look\n> quoted", reviewPrompt(notes, "/w"))
        val read = parseReviewMessage(sent)!!
        assertEquals("Please look\n> quoted", read.text)
        assertEquals(notes.ordered().map { relativePath(it.path, "/w") }, read.notes.map { it.path })
        assertEquals(notes.ordered().map { it.comment }, read.notes.map { it.comment })
        assertEquals(notes.ordered().map { it.lines }, read.notes.map { it.lines })
        assertEquals(notes.ordered().map { it.outdated }, read.notes.map { it.outdated })
        assertEquals("", parseReviewMessage(reviewPrompt(notes.take(1), "/w"))!!.text)
    }

    @Test
    fun textWithoutAWellFormedReviewStaysPlain() {
        assertNull(parseReviewMessage("Just a prompt"))
        assertNull(parseReviewMessage("Review comments on the changes:"))
        assertNull(parseReviewMessage("Review comments on the changes:\n\nnot a note"))
        assertNull(parseReviewMessage("Review comments on the changes:\n\n1. `a` new line 1\n```diff\n+x"))
    }

    @Test
    fun currentNotesSitUnderTheirLastLine() {
        val a = note("a", file.path, 2..4)
        val b = note("b", file.path, 4..4)
        val outdated = note("c", file.path, 1..1).copy(outdated = true)
        val other = note("d", "/w/lib/Session.kt", 1..1)
        assertEquals(mapOf(4 to listOf(a, b)), lines.notesByEnd(file.path, listOf(a, b, outdated, other)))
    }

    @Test
    fun marksNeedTheSameLinesAtTheSameNumbersInTheSameFile() {
        val noted = note("1", file.path, 2..3)
        assertEquals(setOf(2, 3), lines.notedIndices(file.path, listOf(noted)))
        assertEquals(emptySet(), lines.notedIndices("/w/lib/Session.kt", listOf(noted)))
        // The same text further down is another place: the note's numbers would be wrong there.
        val shifted = UnifiedDiff.parse(patch.replace("@@ -10,4 +10,5 @@", "@@ -12,4 +12,5 @@"))
        assertEquals(emptySet(), shifted.notedIndices(file.path, listOf(noted)))
        // A changed line is no longer the commented one.
        val edited = UnifiedDiff.parse(patch.replace("+    val id: SessionId,", "+    val id: Id,"))
        assertEquals(emptySet(), edited.notedIndices(file.path, listOf(noted)))
    }

    @Test
    fun aReloadOutdatesOnlyNotesOfItsScopeAndBringsThemBack() {
        val session = note("1", file.path, 2..3)
        val folder = note("2", file.path, 2..3, scope = ChangesScope.Folder)
        val gone = listOf(session, folder).checkedAgainst(ChangesScope.Session, emptyList())
        assertTrue(gone[0].outdated)
        assertFalse(gone[1].outdated)
        val back = gone.checkedAgainst(ChangesScope.Session, listOf(file))
        assertFalse(back[0].outdated)
        val edited = file.copy(patch = patch.replace("    val id: String,", "    val id: Long,"))
        assertTrue(back.checkedAgainst(ChangesScope.Session, listOf(edited))[0].outdated)
    }

    @Test
    fun aSelectionSurvivesOnlyAnUnchangedDiffOfItsScope() {
        val selection = DiffSelection(file.path, ChangesScope.Session, patch, 2, 3)
        assertEquals(selection, selection.keptIn(ChangesScope.Session, listOf(file)))
        assertNull(selection.keptIn(ChangesScope.Folder, listOf(file)))
        assertNull(selection.keptIn(ChangesScope.Session, listOf(file.copy(patch = "$patch\n+more"))))
        assertNull(selection.keptIn(ChangesScope.Session, emptyList()))
    }

    @Test
    fun notesAreKeptPerServerAndSession() {
        val memory = DiffReviewMemory()
        val a = note(memory.newId(), file.path, 2..2)
        memory.update("server1", "s1") { it + a }
        assertEquals(listOf(a), memory.get("server1", "s1"))
        assertEquals(emptyList(), memory.get("server1", "s2"))
        assertEquals(emptyList(), memory.get("server2", "s1"))
        assertTrue(memory.newId() != a.id)
        memory.retainServers(setOf("server2"))
        assertEquals(emptyList(), memory.get("server1", "s1"))
    }
}
