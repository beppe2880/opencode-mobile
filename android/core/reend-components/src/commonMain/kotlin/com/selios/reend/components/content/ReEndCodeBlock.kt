package com.selios.reend.components.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.ReEndMotionSpecs
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndInfiniteFloat
import com.selios.reend.platform.rememberReEndClipboard
import kotlinx.coroutines.delay

/** Variante del bloque: fragmento de código o consola/terminal. */
enum class ReEndCodeBlockVariant { Code, Terminal }

/** Tipo de token del resaltado de sintaxis. */
enum class ReEndCodeTokenKind { Default, Keyword, String, Function, Operator, Type, Comment, Warning }

/** Token de código con su clasificación semántica. */
data class ReEndCodeToken(val text: String, val kind: ReEndCodeTokenKind)

/**
 * Colores del resaltado, derivados de [com.selios.reend.foundation.theme.ReEndColors].
 *
 * La tabla de tokens es la de `ai/07-content-media.md` §2.4: las keywords usan `--ef-blue`,
 * los strings `--ef-green`, las funciones/props JSX `primary`, los operadores `--ef-red`,
 * los tipos `--ef-blue-light` y los comentarios `muted-foreground`.
 */
@Immutable
internal data class ReEndCodeBlockColors(
    val keyword: Color,
    val string: Color,
    val function: Color,
    val operator: Color,
    val type: Color,
    val comment: Color,
    val default: Color,
    val warning: Color,
) {
    internal fun colorFor(kind: ReEndCodeTokenKind): Color = when (kind) {
        ReEndCodeTokenKind.Keyword -> keyword
        ReEndCodeTokenKind.String -> string
        ReEndCodeTokenKind.Function -> function
        ReEndCodeTokenKind.Operator -> operator
        ReEndCodeTokenKind.Type -> type
        ReEndCodeTokenKind.Comment -> comment
        ReEndCodeTokenKind.Warning -> warning
        ReEndCodeTokenKind.Default -> default
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Tokenizador (puro, testeable sin composición)
 * ────────────────────────────────────────────────────────────────────────── */

private enum class ReEndCodeFamily { CLike, Kotlin, Css, Xml, Bash, Json, Plain }

private val cLikeKeywords = setOf(
    "import", "from", "export", "default", "const", "let", "var", "function", "return",
    "if", "else", "for", "while", "do", "new", "class", "extends", "implements", "interface",
    "type", "enum", "async", "await", "try", "catch", "finally", "throw", "switch", "case",
    "break", "continue", "typeof", "instanceof", "in", "of", "as", "void", "null", "undefined",
    "true", "false", "this", "super", "static", "public", "private", "protected", "readonly",
    "declare", "namespace", "using", "yield", "delete", "interface",
)

private val kotlinKeywords = setOf(
    "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum", "when",
    "is", "as", "in", "out", "by", "companion", "init", "constructor", "override", "open",
    "abstract", "private", "public", "protected", "internal", "suspend", "inline", "reified",
    "return", "if", "else", "for", "while", "do", "try", "catch", "finally", "throw", "null",
    "true", "false", "this", "super", "package", "import", "typealias", "lateinit", "const",
    "crossinline", "noinline", "vararg", "where", "break", "continue", "object",
)

private val bashKeywords = setOf(
    "if", "then", "else", "elif", "fi", "for", "while", "until", "do", "done", "case", "esac",
    "function", "in", "select", "time", "coproc", "export", "local", "readonly", "declare",
    "unset", "alias", "unalias", "source", "eval", "exec", "exit", "return", "shift", "trap",
    "set", "true", "false", "sudo", "cd", "echo", "printf",
)

private val jsonKeywords = setOf("true", "false", "null")

private fun reEndCodeFamilyOf(key: String): ReEndCodeFamily = when (key) {
    "tsx", "ts", "jsx", "js", "javascript", "typescript", "mjs", "cjs" -> ReEndCodeFamily.CLike
    "kotlin", "kt", "kts" -> ReEndCodeFamily.Kotlin
    "css", "scss", "less" -> ReEndCodeFamily.Css
    "xml", "html", "svg" -> ReEndCodeFamily.Xml
    "bash", "sh", "shell", "zsh", "console", "terminal" -> ReEndCodeFamily.Bash
    "json", "jsonc" -> ReEndCodeFamily.Json
    else -> ReEndCodeFamily.Plain
}

/** Clave normalizada del lenguaje (`TSX`/`tsx` → `tsx`). */
internal fun reEndCodeLanguageKey(language: String): String =
    language.trim().lowercase().ifEmpty { "plaintext" }

/** Etiqueta de cabecera del lenguaje (`tsx` → `TSX`, `bash` → `BASH`). */
internal fun reEndCodeLanguageLabel(language: String): String {
    val key = reEndCodeLanguageKey(language)
    return when (key) {
        "tsx" -> "TSX"
        "ts" -> "TS"
        "jsx" -> "JSX"
        "js", "javascript", "mjs", "cjs" -> "JS"
        "typescript" -> "TS"
        "kotlin", "kt", "kts" -> "KOTLIN"
        "css", "scss", "less" -> key.uppercase()
        "xml" -> "XML"
        "html" -> "HTML"
        "svg" -> "SVG"
        "bash", "sh", "shell", "zsh", "console", "terminal" -> "BASH"
        "json", "jsonc" -> "JSON"
        "plaintext", "text", "plain" -> "TEXT"
        else -> key.uppercase()
    }
}

/** Número de líneas que ocupa [code] (un texto vacío cuenta como una línea). */
internal fun reEndCodeLineCount(code: String): Int = code.count { it == '\n' } + 1

/** Texto de la gutter de números de línea (`1\n2\n3`). */
internal fun reEndCodeLineNumbers(code: String): String =
    (1..reEndCodeLineCount(code)).joinToString("\n")

private fun appendToken(
    out: MutableList<ReEndCodeToken>,
    text: String,
    kind: ReEndCodeTokenKind,
) {
    if (text.isEmpty()) return
    val last = out.lastOrNull()
    if (last != null && last.kind == kind) {
        out[out.lastIndex] = last.copy(text = last.text + text)
    } else {
        out.add(ReEndCodeToken(text = text, kind = kind))
    }
}

private fun nextNonWhitespace(code: String, from: Int): Char? {
    var index = from
    while (index < code.length && code[index].isWhitespace()) index++
    return code.getOrNull(index)
}

/** `true` si el identificador va seguido de una asignación simple (`=`), no `==`/`=>`. */
private fun isAssignmentFollow(code: String, from: Int): Boolean {
    var index = from
    while (index < code.length && code[index].isWhitespace()) index++
    if (code.getOrNull(index) != '=') return false
    val next = code.getOrNull(index + 1)
    return next != '=' && next != '>'
}

private fun classifyWord(
    word: String,
    family: ReEndCodeFamily,
    code: String,
    endIndex: Int,
    lineStart: Boolean,
): ReEndCodeTokenKind = when (family) {
    ReEndCodeFamily.CLike -> when {
        word in cLikeKeywords -> ReEndCodeTokenKind.Keyword
        code.getOrNull(endIndex) == '(' -> ReEndCodeTokenKind.Function
        // `variant=` / `App =` de JSX: la web pinta el identificador como prop/función.
        isAssignmentFollow(code, endIndex) -> ReEndCodeTokenKind.Function
        word.firstOrNull()?.isUpperCase() == true -> ReEndCodeTokenKind.Type
        else -> ReEndCodeTokenKind.Default
    }
    ReEndCodeFamily.Kotlin -> when {
        word in kotlinKeywords -> ReEndCodeTokenKind.Keyword
        word.firstOrNull()?.isUpperCase() == true -> ReEndCodeTokenKind.Type
        code.getOrNull(endIndex) == '(' -> ReEndCodeTokenKind.Function
        isAssignmentFollow(code, endIndex) -> ReEndCodeTokenKind.Function
        else -> ReEndCodeTokenKind.Default
    }
    ReEndCodeFamily.Css -> when {
        word.startsWith("--") -> ReEndCodeTokenKind.Function
        nextNonWhitespace(code, endIndex) == ':' -> ReEndCodeTokenKind.Function
        else -> ReEndCodeTokenKind.Default
    }
    ReEndCodeFamily.Xml -> when (word.lowercase()) {
        "true", "false" -> ReEndCodeTokenKind.Keyword
        else -> ReEndCodeTokenKind.Type
    }
    ReEndCodeFamily.Bash -> when {
        word.lowercase() in bashKeywords -> ReEndCodeTokenKind.Keyword
        lineStart -> ReEndCodeTokenKind.Function
        else -> ReEndCodeTokenKind.Default
    }
    ReEndCodeFamily.Json -> when (word) {
        in jsonKeywords -> ReEndCodeTokenKind.Keyword
        else -> ReEndCodeTokenKind.Default
    }
    ReEndCodeFamily.Plain -> ReEndCodeTokenKind.Default
}

/**
 * Tokeniza [code] para [language] conservando el texto exacto.
 *
 * No interpreta ni ejecuta el código: solo separa comentarios, strings, números,
 * identificadores y operadores para aplicar color. La concatenación de todos los
 * tokens es siempre igual a [code], incluidos espacios y saltos de línea.
 */
internal fun tokenizeReEndCode(code: String, language: String): List<ReEndCodeToken> {
    if (code.isEmpty()) return emptyList()
    val family = reEndCodeFamilyOf(reEndCodeLanguageKey(language))
    val out = ArrayList<ReEndCodeToken>()
    var index = 0
    var lineStart = true

    fun push(text: String, kind: ReEndCodeTokenKind, keepLineStart: Boolean = false) {
        if (text.isEmpty()) return
        appendToken(out, text, kind)
        if (!keepLineStart && text.any { !it.isWhitespace() }) lineStart = false
    }

    while (index < code.length) {
        val c = code[index]

        if (c == '\n') {
            push("\n", ReEndCodeTokenKind.Default)
            index++
            lineStart = true
            continue
        }
        if (c.isWhitespace()) {
            val start = index
            while (index < code.length && code[index].isWhitespace() && code[index] != '\n') {
                index++
            }
            push(code.substring(start, index), ReEndCodeTokenKind.Default)
            continue
        }

        // Comentarios.
        if (family != ReEndCodeFamily.Json && family != ReEndCodeFamily.Plain) {
            if (code.startsWith("//", index) && family != ReEndCodeFamily.Xml) {
                val end = code.indexOf('\n', index).let { if (it < 0) code.length else it }
                push(code.substring(index, end), ReEndCodeTokenKind.Comment)
                index = end
                continue
            }
            if (family == ReEndCodeFamily.Xml && code.startsWith("<!--", index)) {
                val close = code.indexOf("-->", index + 4)
                val end = if (close < 0) code.length else close + 3
                push(code.substring(index, end), ReEndCodeTokenKind.Comment)
                index = end
                continue
            }
            if (family == ReEndCodeFamily.Bash && c == '#' &&
                (lineStart || index == 0 || code[index - 1].isWhitespace())
            ) {
                val end = code.indexOf('\n', index).let { if (it < 0) code.length else it }
                push(code.substring(index, end), ReEndCodeTokenKind.Comment)
                index = end
                continue
            }
            if (code.startsWith("/*", index)) {
                val close = code.indexOf("*/", index + 2)
                val end = if (close < 0) code.length else close + 2
                push(code.substring(index, end), ReEndCodeTokenKind.Comment)
                index = end
                continue
            }
        }

        // Strings (incluye comillas triples de Kotlin).
        if (family != ReEndCodeFamily.Plain) {
            if (family == ReEndCodeFamily.Kotlin && code.startsWith("\"\"\"", index)) {
                val close = code.indexOf("\"\"\"", index + 3)
                val end = if (close < 0) code.length else close + 3
                push(code.substring(index, end), ReEndCodeTokenKind.String)
                index = end
                continue
            }
            val quotes = when (family) {
                ReEndCodeFamily.Json, ReEndCodeFamily.Xml -> "\""
                else -> "\"'`"
            }
            if (quotes.indexOf(c) >= 0) {
                val start = index
                val quote = c
                index++
                while (index < code.length) {
                    val d = code[index]
                    if (d == '\\') {
                        index = (index + 2).coerceAtMost(code.length)
                        continue
                    }
                    if (d == quote) {
                        index++
                        break
                    }
                    if (d == '\n') break
                    index++
                }
                push(code.substring(start, index), ReEndCodeTokenKind.String)
                continue
            }
        }

        // Variables y prompt de shell.
        if (family == ReEndCodeFamily.Bash && c == '$') {
            if (index + 1 >= code.length || code[index + 1].isWhitespace()) {
                push("$", ReEndCodeTokenKind.Default, keepLineStart = true)
                index++
                continue
            }
            val start = index
            index++
            while (index < code.length &&
                (
                    code[index].isLetterOrDigit() || code[index] == '_' ||
                        code[index] == '{' || code[index] == '}'
                    )
            ) {
                index++
            }
            push(code.substring(start, index), ReEndCodeTokenKind.Keyword)
            continue
        }

        // At-rules y custom properties de CSS.
        if (family == ReEndCodeFamily.Css && c == '@') {
            val start = index
            index++
            while (index < code.length && (code[index].isLetterOrDigit() || code[index] == '-')) index++
            push(code.substring(start, index), ReEndCodeTokenKind.Keyword)
            continue
        }
        if (family == ReEndCodeFamily.Css && code.startsWith("--", index) &&
            index + 2 < code.length && code[index + 2].isLetter()
        ) {
            val start = index
            index += 2
            while (index < code.length && (code[index].isLetterOrDigit() || code[index] == '-')) index++
            push(code.substring(start, index), ReEndCodeTokenKind.Function)
            continue
        }
        if (family == ReEndCodeFamily.Css && c == '#') {
            val start = index
            index++
            while (index < code.length && code[index].isLetterOrDigit()) index++
            if (index > start + 1) {
                push(code.substring(start, index), ReEndCodeTokenKind.String)
                continue
            }
            index = start
        }

        // Números y unidades.
        if (c.isDigit()) {
            val start = index
            while (index < code.length &&
                (code[index].isLetterOrDigit() || code[index] == '.' || code[index] == '_')
            ) {
                index++
            }
            push(code.substring(start, index), ReEndCodeTokenKind.Default)
            continue
        }

        // Identificadores y keywords.
        val identifierStart = c.isLetter() || c == '_' ||
            (family == ReEndCodeFamily.CLike && c == '$')
        if (identifierStart) {
            val start = index
            index++
            while (index < code.length) {
                val d = code[index]
                val valid = d.isLetterOrDigit() || d == '_' || d == '$' ||
                    (family == ReEndCodeFamily.Css && d == '-')
                if (!valid) break
                index++
            }
            val word = code.substring(start, index)
            push(
                word,
                classifyWord(
                    word = word,
                    family = family,
                    code = code,
                    endIndex = index,
                    lineStart = lineStart,
                ),
            )
            continue
        }

        // Operadores. `<`, `>` y `/` se dejan en color por defecto para no teñir JSX/XML.
        val operator = listOf(
            "===", "!==", "=>", "->", "==", "!=", "<=", ">=", "&&", "||",
            "+=", "-=", "*=", "/=", "=", "+", "-", "*", "%", "!", "&", "|", "^", "~",
        ).firstOrNull { code.startsWith(it, index) }
        if (operator != null) {
            val kind = if (operator == "=>" || operator == "->") {
                ReEndCodeTokenKind.Keyword
            } else {
                ReEndCodeTokenKind.Operator
            }
            push(operator, kind)
            index += operator.length
            continue
        }

        push(c.toString(), ReEndCodeTokenKind.Default)
        index++
    }

    return out
}

/* ──────────────────────────────────────────────────────────────────────────
 * Tono de líneas de terminal (puro, testeable sin composición)
 * ────────────────────────────────────────────────────────────────────────── */

/** Tono semántico de una línea de terminal (`ai/07-content-media.md` §2.3). */
internal enum class ReEndTerminalLineTone { Default, Prompt, Success, Error, Warning, Info }

/**
 * Clasifica una línea de consola por su prefijo visible.
 *
 * El catálogo distingue prompts (`$`), éxito (`✓`/`success`), errores
 * (`✗`/`error`), avisos (`⚠`/`warning`) e información (`ℹ`/`info`). El resto de
 * líneas se consideran salida normal y se pintan en `muted-foreground`.
 */
internal fun reEndTerminalLineTone(line: String): ReEndTerminalLineTone {
    val trimmed = line.trimStart()
    if (trimmed.isEmpty()) return ReEndTerminalLineTone.Default
    if (trimmed.startsWith("\$")) return ReEndTerminalLineTone.Prompt
    val lower = trimmed.lowercase()
    return when {
        trimmed.startsWith("✓") || trimmed.startsWith("✔") || trimmed.startsWith("√") ||
            lower.startsWith("success") || lower.startsWith("done") ->
            ReEndTerminalLineTone.Success

        trimmed.startsWith("✗") || trimmed.startsWith("×") || trimmed.startsWith("✘") ||
            lower.startsWith("error") || lower.startsWith("failed") ||
            lower.startsWith("fail") ->
            ReEndTerminalLineTone.Error

        trimmed.startsWith("⚠") || lower.startsWith("warning") || lower.startsWith("warn") ->
            ReEndTerminalLineTone.Warning

        trimmed.startsWith("ℹ") || lower.startsWith("info") ->
            ReEndTerminalLineTone.Info

        else -> ReEndTerminalLineTone.Default
    }
}

private fun appendPromptLine(out: MutableList<ReEndCodeToken>, line: String) {
    val leading = line.takeWhile { it.isWhitespace() }
    appendToken(out, leading, ReEndCodeTokenKind.Comment)

    val rest = line.drop(leading.length)
    if (!rest.startsWith("\$")) {
        appendToken(out, rest, ReEndCodeTokenKind.Comment)
        return
    }
    appendToken(out, "\$", ReEndCodeTokenKind.Comment)

    val afterDollar = rest.drop(1)
    val spacing = afterDollar.takeWhile { it.isWhitespace() }
    appendToken(out, spacing, ReEndCodeTokenKind.Comment)

    val commandAndArgs = afterDollar.drop(spacing.length)
    if (commandAndArgs.isEmpty()) return
    val command = commandAndArgs.takeWhile { !it.isWhitespace() }
    appendToken(out, command, ReEndCodeTokenKind.String)
    appendToken(out, commandAndArgs.drop(command.length), ReEndCodeTokenKind.Comment)
}

/**
 * Tokeniza una salida de terminal conservando el texto exacto.
 *
 * - Prompt `$` → muted; primer token del comando → verde; argumentos → muted.
 * - Línea de éxito → verde; error → rojo; aviso → naranja; info → azul.
 * - Salida normal → muted, como la consola de la web.
 */
internal fun tokenizeReEndTerminal(code: String): List<ReEndCodeToken> {
    if (code.isEmpty()) return emptyList()
    val out = ArrayList<ReEndCodeToken>()
    var index = 0
    while (index < code.length) {
        val newline = code.indexOf('\n', index)
        val end = if (newline < 0) code.length else newline
        val line = code.substring(index, end)

        when (reEndTerminalLineTone(line)) {
            ReEndTerminalLineTone.Prompt -> appendPromptLine(out, line)
            ReEndTerminalLineTone.Success -> appendToken(out, line, ReEndCodeTokenKind.String)
            ReEndTerminalLineTone.Error -> appendToken(out, line, ReEndCodeTokenKind.Operator)
            ReEndTerminalLineTone.Warning -> appendToken(out, line, ReEndCodeTokenKind.Warning)
            ReEndTerminalLineTone.Info -> appendToken(out, line, ReEndCodeTokenKind.Keyword)
            ReEndTerminalLineTone.Default -> appendToken(out, line, ReEndCodeTokenKind.Comment)
        }

        if (newline < 0) {
            index = code.length
        } else {
            appendToken(out, "\n", ReEndCodeTokenKind.Default)
            index = newline + 1
        }
    }
    return out
}

/** Convierte los tokens en un [AnnotatedString] con los colores del tema. */
internal fun reEndCodeAnnotatedString(
    tokens: List<ReEndCodeToken>,
    colors: ReEndCodeBlockColors,
): AnnotatedString = buildAnnotatedString {
    tokens.forEach { token ->
        withStyle(SpanStyle(color = colors.colorFor(token.kind))) {
            append(token.text)
        }
    }
}

@Composable
private fun rememberReEndCodeBlockColors(): ReEndCodeBlockColors {
    val colors = ReEndTheme.colors
    return remember(colors) {
        ReEndCodeBlockColors(
            keyword = colors.blue,
            string = colors.green,
            function = colors.primary,
            operator = colors.red,
            type = colors.blueLight,
            comment = colors.mutedForeground,
            default = colors.foreground,
            warning = colors.orange,
        )
    }
}

/* ──────────────────────────────────────────────────────────────────────────
 * Componente
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Bloque de código / terminal ReEnd, portado de `Code Block & Terminal`
 * (`ai/07-content-media.md` §2).
 *
 * - `variant = Code` usa superficie `surface-0` y cabecera con el lenguaje.
 * - `variant = Terminal` usa `surface-1`, cabecera `TERMINAL` y cursor parpadeante
 *   (estático con reduce-motion). Las líneas se tiñen por tono: prompt `$` muted,
 *   comando verde, éxito verde, error rojo, aviso naranja e info azul.
 * - El cuerpo hace scroll horizontal y nunca rompe palabras (`softWrap = false`).
 * - [copyable] copia el código plano **sin** números de línea y muestra feedback
 *   `✓` durante 2 s con anuncio accesible.
 *
 * @param code texto completo del fragmento.
 * @param language lenguaje para tokenizar y etiquetar la cabecera (`tsx`, `kotlin`,
 *   `bash`, `css`, `xml`, `json`, `plaintext`…). En terminal, si se omite, se usa `bash`.
 * @param title etiqueta de cabecera; si es `null` se deriva de [language] o `TERMINAL`.
 * @param showLineNumbers gutter de números (no se copia).
 * @param copyable muestra el botón de copiar.
 * @param showCursor fuerza/oculta el cursor de terminal; por defecto solo en terminal.
 * @param onCopy callback tras copiar (recibe el texto plano).
 */
@Composable
fun ReEndCodeBlock(
    code: String,
    modifier: Modifier = Modifier,
    language: String = "tsx",
    variant: ReEndCodeBlockVariant = ReEndCodeBlockVariant.Code,
    title: String? = null,
    showLineNumbers: Boolean = false,
    copyable: Boolean = true,
    showCursor: Boolean = variant == ReEndCodeBlockVariant.Terminal,
    onCopy: ((String) -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val reduceMotion = ReEndTheme.reduceMotion
    val syntax = rememberReEndCodeBlockColors()
    val effectiveLanguage = if (variant == ReEndCodeBlockVariant.Terminal && language == "tsx") {
        "bash"
    } else {
        language
    }
    val tokens = remember(code, effectiveLanguage, variant) {
        if (variant == ReEndCodeBlockVariant.Terminal) {
            tokenizeReEndTerminal(code)
        } else {
            tokenizeReEndCode(code, effectiveLanguage)
        }
    }
    val annotated = remember(tokens, syntax) {
        reEndCodeAnnotatedString(tokens, syntax)
    }
    val background = if (variant == ReEndCodeBlockVariant.Terminal) colors.surface1 else colors.surface0
    val headerLabel = title ?: when (variant) {
        ReEndCodeBlockVariant.Terminal -> "TERMINAL"
        ReEndCodeBlockVariant.Code -> reEndCodeLanguageLabel(effectiveLanguage)
    }
    val codeStyle = TextStyle(
        fontFamily = JetBrainsMono,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        color = colors.foreground,
    )
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(0.dp))
            .background(background)
            .border(1.dp, colors.border, RoundedCornerShape(0.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val y = size.height - 0.5.dp.toPx()
                    drawLine(
                        color = colors.border,
                        start = androidx.compose.ui.geometry.Offset(0f, y),
                        end = androidx.compose.ui.geometry.Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = headerLabel.uppercase(),
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.12.em,
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.mutedForeground,
                modifier = Modifier.weight(1f),
            )
            if (copyable) {
                CodeCopyButton(
                    text = code,
                    onCopy = onCopy,
                )
            }
        }

        SelectionContainer {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .focusable()
                    .padding(16.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                if (showLineNumbers) {
                    Text(
                        text = reEndCodeLineNumbers(code),
                        style = codeStyle.copy(color = colors.mutedForeground.copy(alpha = 0.6f)),
                        textAlign = TextAlign.End,
                        softWrap = false,
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 12.dp)
                            .width(1.dp)
                            .height((22.dp * reEndCodeLineCount(code).toFloat()).coerceAtMost(10_000.dp))
                            .background(colors.border),
                    )
                }
                Text(
                    text = annotated,
                    style = codeStyle,
                    softWrap = false,
                )
                if (showCursor) {
                    TerminalCursor(
                        color = colors.primary,
                        reduceMotion = reduceMotion,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeCopyButton(
    text: String,
    onCopy: ((String) -> Unit)?,
) {
    val colors = ReEndTheme.colors
    val clipboard = rememberReEndClipboard()
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var copied by remember { mutableStateOf(false) }
    var copyCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(copyCount) {
        if (copyCount > 0) {
            delay(2000L)
            copied = false
        }
    }

    val tint = when {
        copied -> colors.green
        hovered -> colors.primary
        else -> colors.mutedForeground
    }
    val label = if (copied) "Copied" else "Copy code"

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = RoundedCornerShape(0.dp),
                color = colors.primary,
                inset = true,
            )
            .reEndHandCursor()
            .hoverable(interactionSource = interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = label,
            ) {
                clipboard.copy(label = "code", text = text)
                copied = true
                copyCount += 1
                onCopy?.invoke(text)
            }
            .semantics {
                role = Role.Button
                contentDescription = label
                if (copied) liveRegion = LiveRegionMode.Polite
            }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (copied) ReEndIcons.Check else ReEndIcons.Copy,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = if (copied) "COPIED" else "COPY",
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.1.em,
                ),
                color = tint,
            )
        }
    }
}

@Composable
private fun TerminalCursor(
    color: Color,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    // `cursorBlink 1s step-end`: a timer toggles the alpha twice a second instead of an
    // animation clock repainting the block on every frame.
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        while (true) {
            delay(500)
            visible = !visible
        }
    }
    val alpha = if (reduceMotion || visible) 1f else 0f
    Box(
        modifier = modifier
            .size(width = 8.dp, height = 16.dp)
            .graphicsLayer { this.alpha = alpha }
            .background(color)
            .clearAndSetSemantics {},
    )
}
