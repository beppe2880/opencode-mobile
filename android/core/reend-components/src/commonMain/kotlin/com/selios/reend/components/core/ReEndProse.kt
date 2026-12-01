package com.selios.reend.components.core

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/* ──────────────────────────────────────────────────────────────────────────
 * Modelo puro
 * ────────────────────────────────────────────────────────────────────────── */

/** Fragmento inline: texto normal o código entre backticks. */
sealed interface ReEndInlineSpan {
    data class Text(val text: String) : ReEndInlineSpan
    data class Code(val text: String) : ReEndInlineSpan
}

/** Bloque de prosa soportado por [ReEndProse]. */
sealed interface ReEndProseBlock {
    data class Heading(val text: String, val level: Int = 2) : ReEndProseBlock
    data class Paragraph(val text: String) : ReEndProseBlock
    data class BulletList(val items: List<String>) : ReEndProseBlock
    data class Code(val code: String, val language: String? = null) : ReEndProseBlock
}

/**
 * Divide un texto por backticks en fragmentos de texto y código inline.
 *
 * - `` `token` `` produce [ReEndInlineSpan.Code].
 * - Un backtick sin pareja se conserva como texto literal.
 * - Los backticks vacíos (` `` `) también se conservan literales para no generar
 *   fragmentos de código vacíos.
 *
 * Función pura y testeable; [ReEndProse] la usa para renderizar párrafos y listas.
 */
fun reEndParseInlineCode(text: String): List<ReEndInlineSpan> {
    if (text.isEmpty()) return emptyList()
    val spans = mutableListOf<ReEndInlineSpan>()
    var index = 0
    val plain = StringBuilder()

    fun flushPlain() {
        if (plain.isNotEmpty()) {
            spans += ReEndInlineSpan.Text(plain.toString())
            plain.clear()
        }
    }

    while (index < text.length) {
        if (text[index] == '`') {
            val close = text.indexOf('`', startIndex = index + 1)
            if (close < 0) {
                plain.append(text, index, text.length)
                index = text.length
            } else {
                val code = text.substring(index + 1, close)
                if (code.isEmpty()) {
                    plain.append("``")
                } else {
                    flushPlain()
                    spans += ReEndInlineSpan.Code(code)
                }
                index = close + 1
            }
        } else {
            plain.append(text[index])
            index += 1
        }
    }
    flushPlain()
    return spans
}

/**
 * Parser markdown mínimo para [ReEndProse].
 *
 * Soporta:
 * - `#`, `##`, `###` → [ReEndProseBlock.Heading] de nivel 1..3.
 * - `- ` o `* ` al inicio de línea → [ReEndProseBlock.BulletList].
 * - Bloques ``` ``` ``` → [ReEndProseBlock.Code] con lenguaje opcional.
 * - Líneas consecutivas no vacías → [ReEndProseBlock.Paragraph] unido por espacios.
 * - El código inline con backticks se conserva en el texto; el renderer lo resuelve.
 *
 * No implementa tablas, énfasis (`**`) ni enlaces: el alcance documentado es prosa
 * simple de documentación. Es una función pura y estable.
 */
fun reEndParseProse(markdown: String): List<ReEndProseBlock> {
    val blocks = mutableListOf<ReEndProseBlock>()
    val paragraph = mutableListOf<String>()
    val bullets = mutableListOf<String>()
    val code = mutableListOf<String>()
    var inCode = false
    var codeLanguage: String? = null

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += ReEndProseBlock.Paragraph(paragraph.joinToString(" "))
            paragraph.clear()
        }
    }

    fun flushBullets() {
        if (bullets.isNotEmpty()) {
            blocks += ReEndProseBlock.BulletList(bullets.toList())
            bullets.clear()
        }
    }

    fun flushCode() {
        if (inCode) {
            blocks += ReEndProseBlock.Code(
                code = code.joinToString("\n"),
                language = codeLanguage,
            )
            code.clear()
            codeLanguage = null
            inCode = false
        }
    }

    markdown.lineSequence().forEach { rawLine ->
        val trimmed = rawLine.trim()
        if (trimmed.startsWith("```")) {
            if (inCode) {
                flushCode()
            } else {
                flushParagraph()
                flushBullets()
                inCode = true
                codeLanguage = trimmed.removePrefix("```").trim().ifEmpty { null }
            }
            return@forEach
        }
        if (inCode) {
            code += rawLine
            return@forEach
        }
        if (trimmed.isEmpty()) {
            flushParagraph()
            flushBullets()
            return@forEach
        }

        when {
            trimmed.startsWith("### ") -> {
                flushParagraph()
                flushBullets()
                blocks += ReEndProseBlock.Heading(trimmed.removePrefix("### ").trim(), level = 3)
            }
            trimmed.startsWith("## ") -> {
                flushParagraph()
                flushBullets()
                blocks += ReEndProseBlock.Heading(trimmed.removePrefix("## ").trim(), level = 2)
            }
            trimmed.startsWith("# ") -> {
                flushParagraph()
                flushBullets()
                blocks += ReEndProseBlock.Heading(trimmed.removePrefix("# ").trim(), level = 1)
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushParagraph()
                bullets += trimmed.substring(2).trim()
            }
            else -> {
                flushBullets()
                paragraph += trimmed
            }
        }
    }
    flushParagraph()
    flushBullets()
    flushCode()
    return blocks
}

/* ──────────────────────────────────────────────────────────────────────────
 * Componentes
 * ────────────────────────────────────────────────────────────────────────── */

/**
 * Código inline del sistema (`.ef-prose code` / `:not(pre) > code`).
 *
 * Fondo `surface-2`, borde `border` de 1 dp, JetBrains Mono al 87.5 % del cuerpo y
 * color `--ef-yellow`. La web usa padding `2px 6px`; aquí se reproduce en dp.
 *
 * ```kotlin
 * Text("Instala ")
 * ReEndInlineCode("reend-foundation")
 * ```
 *
 * @param text contenido del fragmento (sin backticks).
 * @param fontSize tamaño; por defecto 14 sp (0.875 × body de 16).
 * @param color color del texto; por defecto `ReEndTheme.colors.yellow`.
 * @param background fondo; por defecto `surface-2`.
 * @param borderColor borde; por defecto `border`.
 */
@Composable
fun ReEndInlineCode(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    color: Color = Color.Unspecified,
    background: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
) {
    val colors = ReEndTheme.colors
    Box(
        modifier = modifier
            .background(if (background == Color.Unspecified) colors.surface2 else background)
            .border(
                1.dp,
                if (borderColor == Color.Unspecified) colors.border else borderColor,
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(
                fontFamily = JetBrainsMono,
                fontSize = fontSize,
                color = if (color == Color.Unspecified) colors.yellow else color,
            ),
        )
    }
}

/**
 * Renderer de prosa simple para documentación (párrafos, headings, listas y código).
 *
 * El texto admite código inline entre backticks. Los headings usan la escala
 * Orbitron del tema y publican semántica `heading` para TalkBack. Las listas usan
 * el diamante `◆` (nunca `•`) y los bloques de código se presentan en `surface-1`
 * con borde y scroll horizontal.
 *
 * ```kotlin
 * ReEndProse(
 *     markdown = """
 *         ## Instalación
 *         Añade `reend-foundation` al proyecto.
 *         - Paso uno
 *         - Paso dos
 *     """.trimIndent(),
 * )
 * ```
 */
@Composable
fun ReEndProse(
    markdown: String,
    modifier: Modifier = Modifier,
    blockSpacing: Dp = ReEndSpace.s4,
) {
    val blocks = remember(markdown) { reEndParseProse(markdown) }
    ReEndProse(blocks = blocks, modifier = modifier, blockSpacing = blockSpacing)
}

/**
 * Renderer de prosa a partir de bloques ya parseados.
 *
 * Útil cuando el contenido viene de otro parser o se construye programáticamente.
 * Ver [ReEndProse] para el contrato completo.
 */
@Composable
fun ReEndProse(
    blocks: List<ReEndProseBlock>,
    modifier: Modifier = Modifier,
    blockSpacing: Dp = ReEndSpace.s4,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(blockSpacing),
    ) {
        blocks.forEach { block ->
            when (block) {
                is ReEndProseBlock.Heading -> {
                    val base = when (block.level.coerceIn(1, 3)) {
                        1 -> typography.h3
                        2 -> typography.h4
                        else -> typography.bodyLg.copy(fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = block.text.uppercase(),
                        style = base.copy(
                            fontFamily = Orbitron,
                            color = colors.foreground,
                            letterSpacing = when (block.level) {
                                1 -> 0.03.em
                                2 -> 0.02.em
                                else -> 0.01.em
                            },
                        ),
                        modifier = Modifier.semantics { heading() },
                    )
                }
                is ReEndProseBlock.Paragraph -> {
                    Text(
                        text = reEndInlineAnnotated(block.text),
                        style = typography.body.copy(color = colors.cardForeground),
                    )
                }
                is ReEndProseBlock.BulletList -> {
                    Column(verticalArrangement = Arrangement.spacedBy(ReEndSpace.s1)) {
                        block.items.forEach { item ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = "◆",
                                    style = TextStyle(fontSize = 8.sp, color = colors.primary),
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                                Text(
                                    text = reEndInlineAnnotated(item),
                                    style = typography.body.copy(color = colors.cardForeground),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                is ReEndProseBlock.Code -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface1)
                            .border(1.dp, colors.border)
                            .padding(ReEndSpace.s3)
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = block.code,
                            style = typography.mono.copy(
                                fontFamily = JetBrainsMono,
                                color = colors.cardForeground,
                            ),
                            softWrap = false,
                            overflow = TextOverflow.Visible,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun reEndInlineAnnotated(text: String): AnnotatedString {
    val colors = ReEndTheme.colors
    val spans = remember(text) { reEndParseInlineCode(text) }
    return remember(spans, colors) {
        buildAnnotatedString {
            spans.forEach { span ->
                when (span) {
                    is ReEndInlineSpan.Text -> append(span.text)
                    is ReEndInlineSpan.Code -> withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMono,
                            color = colors.yellow,
                            background = colors.surface2,
                            fontSize = 14.sp,
                        ),
                    ) {
                        append(span.text)
                    }
                }
            }
        }
    }
}
