package com.selios.reend.components.inputs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Modo de visualización del editor (`RichTextEditorProps.mode`). */
enum class ReEndEditorMode { Markdown, Preview }

/* ─────────────────────────────── Markdown puro ─────────────────────────────── */

/**
 * `wrapSelection` de `rich-text-editor.tsx`: envuelve la selección con [before]/[after].
 * Sin selección inserta [placeholder], igual que la web.
 */
internal fun applyInlineFormatting(
    value: TextFieldValue,
    before: String,
    after: String = before,
    placeholder: String = "text",
): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val end = value.selection.max.coerceIn(start, text.length)
    val selected = text.substring(start, end).ifEmpty { placeholder }
    val newText = text.substring(0, start) + before + selected + after + text.substring(end)
    val newCursor = start + before.length + selected.length
    return TextFieldValue(newText, TextRange(newCursor))
}

/**
 * `insertBlock` de `rich-text-editor.tsx`: inserta el bloque en una línea nueva si
 * el cursor no está ya al principio de una línea.
 */
internal fun applyBlockFormatting(value: TextFieldValue, block: String): TextFieldValue {
    val text = value.text
    val start = value.selection.min.coerceIn(0, text.length)
    val needsNewline = start > 0 && text.getOrNull(start - 1) != '\n'
    val insertion = (if (needsNewline) "\n" else "") + block + "\n"
    val newText = text.substring(0, start) + insertion + text.substring(start)
    val newCursor = start + insertion.length
    return TextFieldValue(newText, TextRange(newCursor))
}

internal sealed interface MdBlock {
    data class Heading(val level: Int, val inline: String) : MdBlock
    data class Paragraph(val inline: String) : MdBlock
    data class Quote(val inline: String) : MdBlock
    data class ListItem(val ordered: Boolean, val inline: String) : MdBlock
    data object Divider : MdBlock
}

private val OrderedItem = Regex("""^\d+\.\s+(.+)$""")

/**
 * Equivalente a `renderMarkdown` del TSX. La web genera HTML; aquí se generan
 * bloques tipados con el mismo orden de reglas y se agrupan las líneas de un
 * párrafo (HTML colapsa los saltos simples en un espacio).
 */
internal fun parseReEndMarkdown(md: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = StringBuilder()

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += MdBlock.Paragraph(paragraph.toString())
            paragraph.clear()
        }
    }

    for (line in md.split('\n')) {
        val block: MdBlock? = when {
            line.trim() == "---" -> MdBlock.Divider
            line.startsWith("### ") -> MdBlock.Heading(3, line.removePrefix("### "))
            line.startsWith("## ") -> MdBlock.Heading(2, line.removePrefix("## "))
            line.startsWith("# ") -> MdBlock.Heading(1, line.removePrefix("# "))
            line.startsWith("> ") -> MdBlock.Quote(line.removePrefix("> "))
            line.startsWith("- ") -> MdBlock.ListItem(false, line.removePrefix("- "))
            line.startsWith("* ") -> MdBlock.ListItem(false, line.removePrefix("* "))
            OrderedItem.matches(line) -> {
                val value = OrderedItem.matchEntire(line)?.groupValues?.getOrNull(1).orEmpty()
                MdBlock.ListItem(true, value)
            }
            line.isBlank() -> null
            else -> MdBlock.Paragraph(line.trim())
        }

        if (block is MdBlock.Paragraph) {
            if (paragraph.isNotEmpty()) paragraph.append(' ')
            paragraph.append(block.inline)
        } else {
            flushParagraph()
            if (block != null) blocks += block
        }
    }
    flushParagraph()
    return blocks
}

/**
 * Formato inline del TSX: `***`→bold+italic, `**`→bold, `_`→italic,
 * `__`→underline, `~~`→strike, `` ` ``→code y `[texto](url)`→enlace.
 */
private fun annotateInline(text: String, colors: ReEndColors): AnnotatedString {
    val builder = AnnotatedString.Builder()

    fun closeIndex(open: Int, delimiter: String): Int =
        text.indexOf(delimiter, open + delimiter.length)

    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("***", i) -> {
                val close = closeIndex(i, "***")
                if (close > i) {
                    builder.pushStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
                    )
                    builder.append(text.substring(i + 3, close))
                    builder.pop()
                    i = close + 3
                } else {
                    builder.append(text[i]); i++
                }
            }
            text.startsWith("**", i) -> {
                val close = closeIndex(i, "**")
                if (close > i) {
                    builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    builder.append(text.substring(i + 2, close))
                    builder.pop()
                    i = close + 2
                } else {
                    builder.append("**"); i += 2
                }
            }
            text.startsWith("__", i) -> {
                val close = closeIndex(i, "__")
                if (close > i) {
                    builder.pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                    builder.append(text.substring(i + 2, close))
                    builder.pop()
                    i = close + 2
                } else {
                    builder.append("__"); i += 2
                }
            }
            text.startsWith("~~", i) -> {
                val close = closeIndex(i, "~~")
                if (close > i) {
                    builder.pushStyle(
                        SpanStyle(
                            textDecoration = TextDecoration.LineThrough,
                            color = colors.mutedForeground.copy(alpha = 0.7f),
                        ),
                    )
                    builder.append(text.substring(i + 2, close))
                    builder.pop()
                    i = close + 2
                } else {
                    builder.append("~~"); i += 2
                }
            }
            text.startsWith("`", i) -> {
                val close = text.indexOf('`', i + 1)
                if (close > i) {
                    builder.pushStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = 14.sp,
                            background = colors.surface2,
                        ),
                    )
                    builder.append(text.substring(i + 1, close))
                    builder.pop()
                    i = close + 1
                } else {
                    builder.append(text[i]); i++
                }
            }
            text.startsWith("[", i) -> {
                val closeBracket = text.indexOf("](", i + 1)
                val closeParen = if (closeBracket > i) text.indexOf(')', closeBracket + 2) else -1
                if (closeBracket > i && closeParen > closeBracket) {
                    val linkText = text.substring(i + 1, closeBracket)
                    builder.pushStyle(
                        SpanStyle(
                            color = colors.blueLight,
                            textDecoration = TextDecoration.Underline,
                        ),
                    )
                    builder.append(linkText)
                    builder.pop()
                    i = closeParen + 1
                } else {
                    builder.append(text[i]); i++
                }
            }
            text[i] == '*' -> {
                val close = text.indexOf('*', i + 1)
                if (close > i) {
                    builder.pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    builder.append(text.substring(i + 1, close))
                    builder.pop()
                    i = close + 1
                } else {
                    builder.append(text[i]); i++
                }
            }
            else -> {
                builder.append(text[i]); i++
            }
        }
    }
    return builder.toAnnotatedString()
}

/* ─────────────────────────────── UI ─────────────────────────────── */

/** Bordes por lado: la toolbar y el footer comparten borde con el contenido. */
private fun Modifier.reEndBorderSides(
    color: Color,
    top: Boolean = false,
    bottom: Boolean = false,
    start: Boolean = false,
    end: Boolean = false,
): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    if (top) drawLine(color, Offset(0f, stroke / 2f), Offset(size.width, stroke / 2f), strokeWidth = stroke)
    if (bottom) drawLine(color, Offset(0f, size.height - stroke / 2f), Offset(size.width, size.height - stroke / 2f), strokeWidth = stroke)
    if (start) drawLine(color, Offset(stroke / 2f, 0f), Offset(stroke / 2f, size.height), strokeWidth = stroke)
    if (end) drawLine(color, Offset(size.width - stroke / 2f, 0f), Offset(size.width - stroke / 2f, size.height), strokeWidth = stroke)
}

/**
 * Editor Markdown de ReEnd — port 1:1 de `rich-text-editor.tsx`.
 *
 * - [value] `null` = no controlado (estado interno), como `controlledValue` en React.
 * - [mode] `null` = no controlado; el toggle interno cambia Markdown/Preview.
 * - `maxLength` rechaza tecleo por encima del límite y recorta las inserciones de
 *   toolbar (`newVal.slice(0, maxLength)`).
 * - El preview no tiene scroll propio: crece con el contenido y lo desplaza la página.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReEndRichTextEditor(
    value: TextFieldValue? = null,
    onValueChange: (TextFieldValue) -> Unit = {},
    modifier: Modifier = Modifier,
    placeholder: String = "Type your content here...",
    maxLength: Int? = null,
    minHeight: Dp = 240.dp,
    mode: ReEndEditorMode? = null,
    onModeChange: (ReEndEditorMode) -> Unit = {},
    enabled: Boolean = true,
    focusFlash: Boolean = true,
) {
    val colors = ReEndTheme.colors
    var internalValue by remember { mutableStateOf(TextFieldValue("")) }
    var internalMode by remember { mutableStateOf(ReEndEditorMode.Markdown) }
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val flash = if (focusFlash) {
        rememberReEndFieldFlash(focused = focused && enabled)
    } else {
        null
    }
    val staticRing = if (focused && enabled) colors.primary.copy(alpha = 0.1f) else null
    val flashColor = if (flash != null) {
        colors.white.copy(
            alpha = reEndFieldFlashAlpha(
                peakAlpha = ReEndFieldFlashPeakAlpha,
                flash = flash.alpha,
            ),
        )
    } else {
        Color.Transparent
    }
    val ringModifier = if (flash != null || staticRing != null) {
        Modifier.reEndFieldRings(
            shape = RectangleShape,
            flashColor = flashColor,
            flashProgress = flash?.progress ?: 0f,
            staticColor = staticRing,
            inside = true,
        )
    } else {
        Modifier
    }

    val current = value ?: internalValue
    val effectiveMode = mode ?: internalMode
    val charCount = current.text.length

    fun emit(next: TextFieldValue) {
        if (value == null) internalValue = next
        onValueChange(next)
    }

    fun capped(next: TextFieldValue): TextFieldValue {
        val limit = maxLength ?: return next
        if (next.text.length <= limit) return next
        val text = next.text.take(limit)
        return TextFieldValue(text, TextRange(text.length.coerceAtMost(next.selection.end)))
    }

    fun applyInline(before: String, after: String = before, ph: String = "text") {
        if (!enabled || effectiveMode != ReEndEditorMode.Markdown) return
        emit(capped(applyInlineFormatting(current, before, after, ph)))
        focusRequester.requestFocus()
    }

    fun applyBlock(block: String) {
        if (!enabled || effectiveMode != ReEndEditorMode.Markdown) return
        emit(capped(applyBlockFormatting(current, block)))
        focusRequester.requestFocus()
    }

    fun changeMode(next: ReEndEditorMode) {
        if (mode == null) internalMode = next
        onModeChange(next)
    }

    Column(
        modifier = modifier.graphicsLayer {
            // disabled && "opacity-38 pointer-events-none"
            alpha = if (enabled) 1f else 0.38f
        },
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface1)
                .reEndBorderSides(colors.border, top = true, start = true, end = true)
                .padding(horizontal = ReEndSpace.s3, vertical = ReEndSpace.s2),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            ToolbarButton("B", "Bold (**text**)", enabled) { applyInline("**", "**", "bold") }
            ToolbarButton("I", "Italic (*text*)", enabled) { applyInline("*", "*", "italic") }
            ToolbarButton("U", "Underline (__text__)", enabled) { applyInline("__", "__", "text") }
            ToolbarButton("S", "Strikethrough (~~text~~)", enabled) { applyInline("~~", "~~", "text") }

            ToolbarSeparator()

            ToolbarButton("H1", "Heading 1", enabled) { applyBlock("# Heading 1") }
            ToolbarButton("H2", "Heading 2", enabled) { applyBlock("## Heading 2") }
            ToolbarButton("H3", "Heading 3", enabled) { applyBlock("### Heading 3") }

            ToolbarSeparator()

            ToolbarButton("❝", "Blockquote", enabled) { applyBlock("> Quote") }
            ToolbarButton("≡", "Unordered list", enabled) { applyBlock("- Item") }
            ToolbarButton("≡·", "Ordered list", enabled) { applyBlock("1. Item") }

            ToolbarSeparator()

            ToolbarButton("url", "Link", enabled) { applyInline("[", "](https://)", "link text") }
            ToolbarButton("img", "Image", enabled) { applyInline("![", "](https://)", "alt text") }
            ToolbarButton("⎯", "Horizontal divider (---)", enabled) { applyBlock("---") }
            ToolbarButton("`", "Inline code", enabled) { applyInline("`", "`", "code") }
        }

        if (effectiveMode == ReEndEditorMode.Markdown) {
            Box(
                modifier = ringModifier,
            ) {
                BasicTextField(
                    value = current,
                    onValueChange = { next ->
                        if (maxLength == null || next.text.length <= maxLength) emit(next)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minHeight)
                        .background(colors.surface0)
                        .border(1.dp, if (focused) colors.primary else colors.border)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                        .padding(horizontal = ReEndSpace.s5, vertical = ReEndSpace.s4)
                        .semantics { contentDescription = "Rich text editor content" },
                    enabled = enabled,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 14.sp,
                        lineHeight = 22.75.sp,
                        color = colors.foreground,
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    decorationBox = { inner ->
                        Box {
                            if (current.text.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    color = colors.mutedForeground.copy(alpha = 0.4f),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontSize = 14.sp,
                                        lineHeight = 22.75.sp,
                                    ),
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        } else {
            PreviewContent(
                markdown = current.text,
                placeholder = placeholder,
                minHeight = minHeight,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface1)
                .reEndBorderSides(colors.border, bottom = true, start = true, end = true)
                .padding(horizontal = ReEndSpace.s3, vertical = ReEndSpace.s2),
        ) {
            val count = charCount.toString()
            val label = buildAnnotatedString {
                append(count)
                if (maxLength != null) {
                    append(" / ")
                    append(maxLength.toString())
                }
                append(" ")
                pushStyle(SpanStyle(color = colors.mutedForeground.copy(alpha = 0.35f)))
                append("characters")
                pop()
            }
            Text(
                text = label,
                color = colors.mutedForeground.copy(alpha = 0.7f),
                style = TextStyle(fontSize = 12.sp),
            )
            Row {
                ModeButton(
                    label = "MARKDOWN",
                    active = effectiveMode == ReEndEditorMode.Markdown,
                    enabled = enabled,
                    onClick = { changeMode(ReEndEditorMode.Markdown) },
                )
                ModeButton(
                    label = "PREVIEW",
                    active = effectiveMode == ReEndEditorMode.Preview,
                    enabled = enabled,
                    onClick = { changeMode(ReEndEditorMode.Preview) },
                )
            }
        }
    }
}

@Composable
private fun ToolbarButton(
    label: String,
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetBg = when {
        hovered && enabled -> colors.surfaceHover
        else -> Color.Transparent
    }
    val targetFg = when {
        hovered && enabled -> colors.foreground
        else -> colors.mutedForeground
    }
    val spec = ReEndMotionSpecs.transition<Color>(
        reduceMotion = ReEndTheme.reduceMotion,
        durationMillis = ReEndDuration.fast,
    )
    val bg by androidx.compose.animation.animateColorAsState(targetBg, spec, label = "rteToolbarBg")
    val fg by androidx.compose.animation.animateColorAsState(targetFg, spec, label = "rteToolbarFg")

    Box(
        modifier = Modifier
            .size(32.dp)
            .semantics {
                role = Role.Button
                contentDescription = title
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.matchParentSize().background(bg))
        Text(
            text = label,
            color = fg,
            style = TextStyle(fontFamily = JetBrainsMono, fontSize = 13.sp),
        )
    }
}

@Composable
private fun ToolbarSeparator() {
    Box(
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .width(1.dp)
            .height(20.dp)
            .background(ReEndTheme.colors.border),
    )
}

@Composable
private fun ModeButton(
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetColor = when {
        active -> colors.primary
        hovered && enabled -> colors.mutedForeground
        else -> colors.mutedForeground.copy(alpha = 0.7f)
    }
    val textColor by androidx.compose.animation.animateColorAsState(
        targetColor,
        ReEndMotionSpecs.transition<Color>(
            reduceMotion = ReEndTheme.reduceMotion,
            durationMillis = ReEndDuration.fast,
        ),
        label = "rteModeColor",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(IntrinsicSize.Max),
    ) {
        Box(
            modifier = Modifier
                .semantics {
                    role = Role.Button
                    selected = active
                    contentDescription = label
                }
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = onClick,
                )
                .padding(horizontal = ReEndSpace.s3, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = textColor,
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 11.sp,
                    letterSpacing = 0.05.em,
                ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(if (active) colors.primary else Color.Transparent),
        )
    }
}

@Composable
private fun PreviewContent(
    markdown: String,
    placeholder: String,
    minHeight: Dp,
) {
    val colors = ReEndTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(colors.surface0)
            .border(1.dp, colors.border)
            .padding(horizontal = ReEndSpace.s5, vertical = ReEndSpace.s4)
            .semantics {
                contentDescription = "Preview"
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.Top,
    ) {
        if (markdown.isBlank()) {
            Text(
                text = placeholder,
                color = colors.mutedForeground.copy(alpha = 0.4f),
                style = TextStyle(fontSize = 16.sp, lineHeight = 26.4.sp),
            )
            return@Column
        }

        val blocks = parseReEndMarkdown(markdown)
        var i = 0
        while (i < blocks.size) {
            when (val block = blocks[i]) {
                is MdBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 24.sp
                        2 -> 20.sp
                        else -> 18.sp
                    }
                    val lineHeight = when (block.level) {
                        1 -> 32.sp
                        else -> 28.sp
                    }
                    val weight = if (block.level == 1) FontWeight.Bold else FontWeight.SemiBold
                    val topPadding = when (block.level) {
                        1 -> ReEndSpace.s6 // mt-6
                        2 -> 20.dp // mt-5
                        else -> ReEndSpace.s4 // mt-4
                    }
                    val bottomPadding = when (block.level) {
                        1 -> ReEndSpace.s3 // mb-3
                        2 -> 10.dp // mb-2.5
                        else -> ReEndSpace.s2 // mb-2
                    }
                    Text(
                        text = annotateInline(
                            if (block.level <= 2) block.inline.uppercase() else block.inline,
                            colors,
                        ),
                        style = TextStyle(
                            fontFamily = Orbitron,
                            fontSize = size,
                            lineHeight = lineHeight,
                            fontWeight = weight,
                            color = colors.foreground,
                        ),
                        modifier = Modifier.padding(top = topPadding, bottom = bottomPadding),
                    )
                    i++
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = annotateInline(block.inline, colors),
                        style = TextStyle(fontSize = 16.sp, lineHeight = 26.4.sp, color = colors.foreground),
                        modifier = Modifier.padding(bottom = ReEndSpace.s3),
                    )
                    i++
                }
                is MdBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .background(colors.primary.copy(alpha = 0.03f)),
                    ) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(colors.primary))
                        Text(
                            text = annotateInline(block.inline, colors),
                            color = colors.foreground.copy(alpha = 0.7f),
                            style = TextStyle(fontSize = 16.sp, lineHeight = 26.4.sp),
                            modifier = Modifier.padding(horizontal = ReEndSpace.s4, vertical = ReEndSpace.s2),
                        )
                    }
                    i++
                }
                is MdBlock.Divider -> {
                    Box(
                        modifier = Modifier
                            .padding(vertical = ReEndSpace.s6)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        colors.primary.copy(alpha = 0.3f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    i++
                }
                is MdBlock.ListItem -> {
                    val group = mutableListOf<MdBlock.ListItem>()
                    while (i < blocks.size && blocks[i] is MdBlock.ListItem) {
                        group += blocks[i] as MdBlock.ListItem
                        i++
                    }
                    group.forEachIndexed { index, item ->
                        Row(modifier = Modifier.padding(bottom = ReEndSpace.s2)) {
                            Text(
                                text = if (item.ordered) "${index + 1}." else "•",
                                // Web: `ul li marker:text-primary`; `ol` hereda el texto.
                                color = if (item.ordered) colors.foreground else colors.primary,
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 16.sp),
                                modifier = Modifier.width(ReEndSpace.s5),
                            )
                            Text(
                                text = annotateInline(item.inline, colors),
                                style = TextStyle(fontSize = 16.sp, lineHeight = 26.4.sp, color = colors.foreground),
                            )
                        }
                    }
                }
            }
        }
    }
}
