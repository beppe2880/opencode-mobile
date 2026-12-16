package io.github.beppe2880.opencodemobile.feature.chat.imageeditor

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What a one-finger gesture does on the image. Two fingers always zoom and pan. */
internal enum class EditorTool { Pen, Arrow, Rectangle, Ellipse, Text, Redact, Marker, Crop }

/** Tools whose marks take the chosen color. */
internal val EditorTool.colored: Boolean get() = this != EditorTool.Redact && this != EditorTool.Crop

/**
 * A mark on the image. Points are in pixels of the source image, so marks follow it when it is
 * rotated or cropped; text and markers stay upright.
 */
@Immutable
internal sealed interface EditorMark {
    data class Stroke(val points: List<Offset>, val color: Color, val width: Float) : EditorMark

    data class Arrow(val start: Offset, val end: Offset, val color: Color, val width: Float) : EditorMark

    data class Shape(val start: Offset, val end: Offset, val oval: Boolean, val color: Color, val width: Float) : EditorMark

    /** An opaque box: what it covers is gone from the saved image. */
    data class Redaction(val start: Offset, val end: Offset) : EditorMark

    data class Label(val anchor: Offset, val text: String, val color: Color, val size: Float) : EditorMark

    /** A numbered dot; its number is its position among the markers (see [EditorDocument.markers]). */
    data class Marker(val anchor: Offset, val instruction: String, val color: Color, val radius: Float) : EditorMark
}

/**
 * The edits of one image: the marks in drawing order, the quarter turns clockwise and the crop,
 * a rectangle in fractions (0..1) of the turned image.
 */
@Immutable
internal data class EditorDocument(
    val marks: List<EditorMark> = emptyList(),
    val turns: Int = 0,
    val crop: Rect = FULL_CROP,
) {
    val markers: List<EditorMark.Marker> get() = marks.filterIsInstance<EditorMark.Marker>()

    val isEdited: Boolean get() = marks.isNotEmpty() || turns != 0 || crop != FULL_CROP

    fun add(mark: EditorMark) = copy(marks = marks + mark)

    /** Turns the image a quarter clockwise (or counterclockwise), the crop with it. */
    fun rotate(clockwise: Boolean): EditorDocument {
        val c = crop
        val turned = if (clockwise) Rect(1f - c.bottom, c.left, 1f - c.top, c.right) else Rect(c.top, 1f - c.right, c.bottom, 1f - c.left)
        return copy(turns = quarterTurns(turns + if (clockwise) 1 else -1), crop = turned)
    }

    fun withCrop(rect: Rect) = copy(crop = normalizedCrop(rect))

    fun replaceMarker(index: Int, instruction: String): EditorDocument {
        val marker = markers.getOrNull(index) ?: return this
        return copy(marks = marks.map { if (it === marker) marker.copy(instruction = instruction) else it })
    }

    fun removeMarker(index: Int): EditorDocument {
        val marker = markers.getOrNull(index) ?: return this
        return copy(marks = marks.filterNot { it === marker })
    }

    companion object {
        val FULL_CROP = Rect(0f, 0f, 1f, 1f)

        /** The smallest crop side, as a fraction of the image. */
        const val MIN_CROP = 0.05f

        /** [rect] ordered, inside the image and not thinner than [MIN_CROP]. */
        fun normalizedCrop(rect: Rect): Rect {
            val left = min(rect.left, rect.right).coerceIn(0f, 1f - MIN_CROP)
            val top = min(rect.top, rect.bottom).coerceIn(0f, 1f - MIN_CROP)
            val right = max(rect.left, rect.right).coerceIn(left + MIN_CROP, 1f)
            val bottom = max(rect.top, rect.bottom).coerceIn(top + MIN_CROP, 1f)
            return Rect(left, top, right, bottom)
        }
    }
}

private fun quarterTurns(turns: Int) = ((turns % 4) + 4) % 4

/** Undo and redo over whole documents, at most [limit] steps back. */
@Immutable
internal data class EditorHistory(
    val current: EditorDocument = EditorDocument(),
    val past: List<EditorDocument> = emptyList(),
    val future: List<EditorDocument> = emptyList(),
    val limit: Int = 100,
) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    fun push(document: EditorDocument): EditorHistory =
        if (document == current) this else copy(current = document, past = (past + current).takeLast(limit), future = emptyList())

    fun undo(): EditorHistory = if (past.isEmpty()) this else copy(current = past.last(), past = past.dropLast(1), future = listOf(current) + future)

    fun redo(): EditorHistory = if (future.isEmpty()) this else copy(current = future.first(), past = past + current, future = future.drop(1))
}

/**
 * Where the source image lands in the saved one: turned by [turns] quarters clockwise, then
 * cut to [crop] (fractions of the turned image).
 */
internal class EditorGeometry(val source: Size, val turns: Int, val crop: Rect) {
    val oriented: Size = if (turns % 2 == 1) Size(source.height, source.width) else source

    /** The crop in pixels of the turned image. */
    val cropPixels: Rect = Rect(crop.left * oriented.width, crop.top * oriented.height, crop.right * oriented.width, crop.bottom * oriented.height)

    /** The size of the saved image. */
    val output: Size = cropPixels.size

    /** A source pixel in the turned image. */
    fun orient(p: Offset): Offset = when (turns) {
        1 -> Offset(source.height - p.y, p.x)
        2 -> Offset(source.width - p.x, source.height - p.y)
        3 -> Offset(p.y, source.width - p.x)
        else -> p
    }

    fun unorient(p: Offset): Offset = when (turns) {
        1 -> Offset(p.y, source.height - p.x)
        2 -> Offset(source.width - p.x, source.height - p.y)
        3 -> Offset(source.width - p.y, p.x)
        else -> p
    }

    fun toOutput(p: Offset): Offset = orient(p) - cropPixels.topLeft

    fun toSource(p: Offset): Offset = unorient(p + cropPixels.topLeft)

    companion object {
        fun of(source: Size, document: EditorDocument, cropping: Boolean = false) =
            EditorGeometry(source, document.turns, if (cropping) EditorDocument.FULL_CROP else document.crop)
    }
}

/** The rectangle spanned by two corners. */
internal fun spanned(a: Offset, b: Offset) = Rect(min(a.x, b.x), min(a.y, b.y), max(a.x, b.x), max(a.y, b.y))

/** True when a drag from [a] to [b] is too short to draw anything. */
internal fun tooShort(a: Offset, b: Offset, minimum: Float) = abs(a.x - b.x) < minimum && abs(a.y - b.y) < minimum

/**
 * The numbered instructions of the markers for the prompt, under [heading]; numbers start at
 * [first] so they match the image after it was edited before. Empty without markers.
 */
internal fun markerNotes(heading: String, markers: List<EditorMark.Marker>, first: Int): String {
    if (markers.isEmpty()) return ""
    return buildString {
        append(heading)
        markers.forEachIndexed { index, marker ->
            append('\n')
            append(first + index)
            append(". ")
            append(marker.instruction.trim().replace('\n', ' '))
        }
    }
}

/** The name of the edited copy: same base name, the extension of [extension]. */
internal fun editedImageName(original: String, extension: String): String {
    val base = original.substringBeforeLast('.').ifBlank { "image" }
    val edited = if (base.endsWith(EDITED_SUFFIX)) base else base + EDITED_SUFFIX
    return "$edited.$extension"
}

private const val EDITED_SUFFIX = "-edited"
