package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import io.github.beppe2880.opencodemobile.feature.chat.ImageVariant
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ImageEditorModelTest {
    private val source = Size(400f, 200f)

    private fun assertNear(expected: Offset, actual: Offset) {
        assertTrue(abs(expected.x - actual.x) < 0.01f && abs(expected.y - actual.y) < 0.01f, "expected $expected, was $actual")
    }

    private fun marker(text: String) = EditorMark.Marker(Offset(1f, 1f), text, Color.Red, 10f)

    @Test
    fun turnsSwapTheSidesOfTheOutput() {
        assertEquals(Size(400f, 200f), EditorGeometry(source, 0, EditorDocument.FULL_CROP).output)
        assertEquals(Size(200f, 400f), EditorGeometry(source, 1, EditorDocument.FULL_CROP).output)
        assertEquals(Size(400f, 200f), EditorGeometry(source, 2, EditorDocument.FULL_CROP).output)
        assertEquals(Size(200f, 400f), EditorGeometry(source, 3, EditorDocument.FULL_CROP).output)
    }

    @Test
    fun aQuarterTurnClockwiseMovesTheTopLeftCornerToTheTopRight() {
        val geometry = EditorGeometry(source, 1, EditorDocument.FULL_CROP)
        assertNear(Offset(200f, 0f), geometry.toOutput(Offset.Zero))
        assertNear(Offset(0f, 400f), geometry.toOutput(Offset(400f, 200f)))
    }

    @Test
    fun outputAndSourcePointsMapBackForEveryTurnAndCrop() {
        val crop = Rect(0.1f, 0.2f, 0.7f, 0.9f)
        val point = Offset(123f, 45f)
        for (turns in 0..3) {
            val geometry = EditorGeometry(source, turns, crop)
            assertNear(point, geometry.toSource(geometry.toOutput(point)))
        }
    }

    @Test
    fun theCropIsTakenFromTheTurnedImage() {
        val geometry = EditorGeometry(source, 0, Rect(0.25f, 0.5f, 0.75f, 1f))
        assertEquals(Size(200f, 100f), geometry.output)
        assertNear(Offset.Zero, geometry.toOutput(Offset(100f, 100f)))
    }

    @Test
    fun rotatingKeepsTheSameCroppedContent() {
        val document = EditorDocument(crop = Rect(0.1f, 0.2f, 0.5f, 0.6f))
        val point = Offset(100f, 60f)
        val before = EditorGeometry.of(source, document)
        val rotated = document.rotate(clockwise = true)
        val after = EditorGeometry.of(source, rotated)
        assertEquals(1, rotated.turns)
        assertNear(Offset(before.output.height, before.output.width), Offset(after.output.width, after.output.height))
        // The same source point stays inside the crop: its turned position is inside the output.
        val out = after.toOutput(point)
        assertTrue(out.x in 0f..after.output.width && out.y in 0f..after.output.height)
    }

    @Test
    fun fourTurnsEitherWayRestoreTheDocument() {
        val document = EditorDocument(crop = Rect(0.1f, 0.2f, 0.5f, 0.6f))
        var clockwise = document
        var counter = document
        repeat(4) {
            clockwise = clockwise.rotate(clockwise = true)
            counter = counter.rotate(clockwise = false)
        }
        assertEquals(0, clockwise.turns)
        assertEquals(0, counter.turns)
        assertEquals(document.crop.left, clockwise.crop.left, 0.0001f)
        assertEquals(document.crop.bottom, counter.crop.bottom, 0.0001f)
        assertEquals(document.rotate(clockwise = true).rotate(clockwise = false).crop.top, document.crop.top, 0.0001f)
    }

    @Test
    fun cropsAreOrderedInsideTheImageAndNotTooThin() {
        assertEquals(Rect(0.2f, 0f, 0.6f, 1f), EditorDocument.normalizedCrop(Rect(0.6f, -0.5f, 0.2f, 1.5f)))
        val thin = EditorDocument.normalizedCrop(Rect(0.5f, 0.5f, 0.5f, 0.5f))
        assertEquals(EditorDocument.MIN_CROP, thin.width, 0.0001f)
        assertEquals(EditorDocument.MIN_CROP, thin.height, 0.0001f)
    }

    @Test
    fun undoAndRedoWalkThroughTheEdits() {
        val stroke = EditorMark.Stroke(listOf(Offset.Zero), Color.Red, 4f)
        var history = EditorHistory()
        assertFalse(history.canUndo)
        history = history.push(history.current.add(stroke))
        history = history.push(history.current.rotate(clockwise = true))
        assertEquals(1, history.current.turns)

        history = history.undo()
        assertEquals(0, history.current.turns)
        assertEquals(listOf<EditorMark>(stroke), history.current.marks)
        assertTrue(history.canRedo)

        history = history.redo()
        assertEquals(1, history.current.turns)
        assertFalse(history.canRedo)
    }

    @Test
    fun aNewEditDropsTheRedoStepsAndAnUnchangedOneIsNotRecorded() {
        var history = EditorHistory().push(EditorDocument(turns = 1)).undo()
        history = history.push(history.current)
        assertTrue(history.canRedo)
        history = history.push(EditorDocument(turns = 2))
        assertFalse(history.canRedo)
        assertEquals(1, history.past.size)
    }

    @Test
    fun historyKeepsAtMostItsLimit() {
        var history = EditorHistory(limit = 3)
        for (turns in 1..10) history = history.push(EditorDocument(turns = turns % 4, marks = List(turns) { marker("$it") }))
        assertEquals(3, history.past.size)
    }

    @Test
    fun markersAreEditedAndRemovedByTheirPosition() {
        val document = EditorDocument()
            .add(marker("one"))
            .add(EditorMark.Redaction(Offset.Zero, Offset(5f, 5f)))
            .add(marker("two"))
        assertEquals(listOf("one", "TWO"), document.replaceMarker(1, "TWO").markers.map { it.instruction })
        val removed = document.removeMarker(0)
        assertEquals(listOf("two"), removed.markers.map { it.instruction })
        assertEquals(2, removed.marks.size)
        assertEquals(document, document.removeMarker(5))
    }

    @Test
    fun notesNumberTheInstructionsFromTheFirstMarker() {
        val notes = markerNotes(listOf(marker(" Bigger button "), marker("Fix\ntypo")), first = 3)
        assertEquals("3. Bigger button\n4. Fix typo", notes)
        assertEquals("", markerNotes(emptyList(), 1))
    }

    @Test
    fun anEditIsOptimizedAsJpegUnlessItsPngIsSmaller() {
        fun variant(size: Int, mime: String) = ImageVariant(ByteArray(size), mime, "shot-edited", 921, 2048)
        val photo = variant(161, "image/jpeg")
        val png = variant(417, "image/png")

        assertSame(photo, optimizedEdit(photo, png))
        assertSame(photo, optimizedEdit(photo, variant(161, "image/png")))
        val flat = variant(40, "image/png")
        assertSame(flat, optimizedEdit(photo, flat))
        assertSame(png, optimizedEdit(null, png))
    }

    @Test
    fun theEditedCopyKeepsTheBaseNameOnce() {
        assertEquals("shot-edited.png", editedImageName("shot.jpg", "png"))
        assertEquals("shot-edited.jpg", editedImageName("shot-edited.png", "jpg"))
        assertEquals("image-edited.png", editedImageName(".png", "png"))
    }

    @Test
    fun onlyRealChangesCountAsEdits() {
        assertFalse(EditorDocument().isEdited)
        assertTrue(EditorDocument().rotate(clockwise = true).isEdited)
        assertTrue(EditorDocument().withCrop(Rect(0f, 0f, 0.5f, 1f)).isEdited)
    }

    @Test
    fun textAndNumbersContrastWithTheirColor() {
        assertEquals(Color.Black, contrastOn(Color.White))
        assertEquals(Color.White, contrastOn(Color.Black))
    }
}
