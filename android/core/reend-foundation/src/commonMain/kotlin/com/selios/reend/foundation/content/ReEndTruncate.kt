package com.selios.reend.foundation.content

/**
 * Helpers puros de truncado y normalización (`ai/10-content-strategy.md` §6).
 *
 * | Técnica | API | Uso |
 * |---|---|---|
 * | Single line / `truncate` | [end] | labels, nav, celdas, tags |
 * | Middle | [middle] | IDs, rutas y códigos donde importan ambos extremos |
 * | Multi-line clamp | [lines] | títulos (2) y descripciones (3) separados por `\n` |
 * | Word clamp | [words] | resúmenes sin partir palabras |
 *
 * Reglas:
 * - El truncado usa la elipsis tipográfica `…` (U+2026), no tres puntos.
 * - `maxChars` cuenta **code points** del resultado completo, elipsis incluida. Esto
 *   evita partir pares sustitutos (emoji) y mantiene el resultado dentro del límite.
 * - [lines] no puede medir el ancho visual de Compose: cuenta saltos de línea reales.
 *   Para clamp por ancho de layout usa `Text(maxLines = n, overflow = TextOverflow.Ellipsis)`.
 * - Ninguna función trunca información crítica sin dejar una vía para el valor completo:
 *   el host debe aportar tooltip/long-press o detalle expandible.
 *
 * ```kotlin
 * ReEndTruncate.end("DEPLOYMENT LOG", 8)                    // "DEPLOYM…"
 * ReEndTruncate.middle("ABCDEFGHIJKLMNOPQRSTUVWXYZ", 10)    // "ABCDE…VWXYZ"
 * ReEndTruncate.lines("one\ntwo\nthree", 2)                 // "one\ntwo…"
 * ReEndTruncate.words("deploy the package now", 2)          // "deploy the…"
 * ```
 */
object ReEndTruncate {

    /** Elipsis tipográfica U+2026. */
    const val Ellipsis: String = "\u2026"

    /**
     * Trunca al final, conservando como máximo [maxChars] code points.
     *
     * Si el texto ya cabe se devuelve intacto. Si no, se recorta en un límite de code
     * point seguro y se añade [ellipsis]. Los espacios finales antes de la elipsis se
     * eliminan.
     *
     * @throws IllegalArgumentException si [maxChars] es negativo.
     */
    fun end(text: String, maxChars: Int, ellipsis: String = Ellipsis): String {
        require(maxChars >= 0) { "maxChars must be >= 0" }
        if (maxChars == 0) return ""

        val total = text.codePointLength()
        if (total <= maxChars) return text

        val ellipsisLength = ellipsis.codePointLength()
        if (ellipsisLength >= maxChars) return ellipsis.takeCodePoints(maxChars)

        val keep = maxChars - ellipsisLength
        return text.takeCodePoints(keep).trimEnd() + ellipsis
    }

    /**
     * Trunca por el centro: conserva el inicio y el final y coloca [ellipsis] en medio.
     *
     * Útil para identificadores, rutas y códigos. El resultado no supera [maxChars]
     * code points. La mitad sobrante se asigna al prefijo.
     *
     * @throws IllegalArgumentException si [maxChars] es negativo.
     */
    fun middle(text: String, maxChars: Int, ellipsis: String = Ellipsis): String {
        require(maxChars >= 0) { "maxChars must be >= 0" }
        if (maxChars == 0) return ""

        val total = text.codePointLength()
        if (total <= maxChars) return text

        val ellipsisLength = ellipsis.codePointLength()
        if (ellipsisLength >= maxChars) return ellipsis.takeCodePoints(maxChars)

        val keep = maxChars - ellipsisLength
        val prefixLength = (keep + 1) / 2
        val suffixLength = keep - prefixLength

        val prefix = text.takeCodePoints(prefixLength)
        val suffix = text.takeLastCodePoints(suffixLength)
        return prefix + ellipsis + suffix
    }

    /**
     * Clamp por líneas reales: conserva las primeras [maxLines] líneas y añade la
     * elipsis a la última.
     *
     * Normaliza finales de línea (`\r\n` y `\r` → `\n`), elimina espacios finales de
     * cada línea y recorta líneas vacías al inicio/final. No hace wrap automático:
     * [maxLines] cuenta solo los `\n` presentes.
     *
     * @throws IllegalArgumentException si [maxLines] < 1.
     */
    fun lines(text: String, maxLines: Int, ellipsis: String = Ellipsis): String {
        require(maxLines >= 1) { "maxLines must be >= 1" }
        val normalized = normalizeLines(text)
        if (normalized.isEmpty()) return ""

        val lines = normalized.split('\n')
        if (lines.size <= maxLines) return normalized

        val kept = lines.take(maxLines).toMutableList()
        val lastIndex = kept.lastIndex
        kept[lastIndex] = kept[lastIndex].withEllipsis(ellipsis)
        return kept.joinToString("\n")
    }

    /**
     * Clamp por palabras: normaliza el espaciado a una sola línea y conserva como
     * máximo [maxWords] palabras.
     *
     * Si hay más palabras, la elipsis se añade a la última conservada. No parte
     * palabras; para cadenas técnicas sin espacios usa [end] o [middle], o deja que
     * el layout aplique `break-all`.
     *
     * @throws IllegalArgumentException si [maxWords] < 1.
     */
    fun words(text: String, maxWords: Int, ellipsis: String = Ellipsis): String {
        require(maxWords >= 1) { "maxWords must be >= 1" }
        val normalized = normalizeSingleLine(text)
        if (normalized.isEmpty()) return ""

        val words = normalized.split(' ')
        if (words.size <= maxWords) return normalized
        return words.take(maxWords).joinToString(" ").withEllipsis(ellipsis)
    }

    /**
     * Normaliza a una sola línea: convierte cualquier secuencia de espacios, tabs y
     * saltos de línea en un espacio y recorta extremos.
     */
    fun normalizeSingleLine(text: String): String =
        text.replace(whitespaceRegex, " ").trim()

    /**
     * Normaliza saltos de línea a `\n`, elimina espacios finales por línea y recorta
     * líneas vacías al inicio y al final. Conserva los espacios iniciales (indentación).
     */
    fun normalizeLines(text: String): String {
        val unified = text.replace("\r\n", "\n").replace('\r', '\n')
        return unified
            .split('\n')
            .joinToString("\n") { it.trimEnd() }
            .trim('\n')
    }

    private val whitespaceRegex = Regex("\\s+")

    private fun String.codePointLength(): Int {
        var index = 0
        var count = 0
        while (index < length) {
            index += if (index + 1 < length && this[index].isHighSurrogate() && this[index + 1].isLowSurrogate()) 2 else 1
            count++
        }
        return count
    }

    private fun String.takeCodePoints(count: Int): String {
        if (count <= 0) return ""
        var index = 0
        var taken = 0
        while (index < length && taken < count) {
            index += if (index + 1 < length && this[index].isHighSurrogate() && this[index + 1].isLowSurrogate()) 2 else 1
            taken++
        }
        return substring(0, index)
    }

    private fun String.takeLastCodePoints(count: Int): String {
        if (count <= 0) return ""
        var index = length
        var taken = 0
        while (index > 0 && taken < count) {
            index -= if (index >= 2 && this[index - 2].isHighSurrogate() && this[index - 1].isLowSurrogate()) 2 else 1
            taken++
        }
        return substring(index)
    }

    private fun String.withEllipsis(ellipsis: String): String {
        val trimmed = trimEnd()
        return if (trimmed.endsWith(ellipsis)) trimmed else trimmed + ellipsis
    }
}
