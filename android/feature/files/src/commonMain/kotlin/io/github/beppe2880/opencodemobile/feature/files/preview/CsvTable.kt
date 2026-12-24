package io.github.beppe2880.opencodemobile.feature.files.preview

/** The rows of a CSV file, all with the same columns; the first one is usually the header. [widths] are in characters, up to a limit. */
data class CsvTable(val rows: List<List<String>>, val widths: List<Int>)

/**
 * Reads comma, semicolon, tab or bar separated text, with quoted fields that may hold separators,
 * line breaks and doubled quotes. With [cut] the text ends anywhere: its last, partial row is left
 * out. Null when it has a single column, which reads better as text.
 */
internal fun parseCsv(text: String, tabs: Boolean = false, cut: Boolean = false): CsvTable? {
    val body = text.removePrefix("\uFEFF")
    val separator = if (tabs) '\t' else separatorOf(body)
    val rows = ArrayList<List<String>>()
    var row = ArrayList<String>()
    val field = StringBuilder()
    var quoted = false
    var at = 0
    fun endField() {
        row.add(field.toString())
        field.clear()
    }
    fun endRow() {
        endField()
        // An empty line is not a row of one empty cell.
        if (row.size > 1 || row[0].isNotEmpty()) rows.add(row)
        row = ArrayList()
    }
    while (at < body.length) {
        val char = body[at]
        when {
            quoted -> when {
                char != '"' -> field.append(char)
                body.getOrNull(at + 1) == '"' -> {
                    field.append('"')
                    at++
                }
                else -> quoted = false
            }
            char == '"' && field.isEmpty() -> quoted = true
            char == separator -> endField()
            char == '\n' -> endRow()
            char == '\r' -> if (body.getOrNull(at + 1) != '\n') endRow()
            else -> field.append(char)
        }
        at++
    }
    if (!cut && (field.isNotEmpty() || row.isNotEmpty())) endRow()
    val columns = minOf(rows.maxOfOrNull { it.size } ?: 0, MAX_COLUMNS)
    if (columns < 2) return null
    val widths = List(columns) { column ->
        rows.maxOf { cells -> cells.getOrNull(column)?.lineSequence()?.maxOf(String::length) ?: 0 }.coerceIn(MIN_WIDTH, MAX_WIDTH)
    }
    return CsvTable(rows.map { cells -> List(columns) { cells.getOrElse(it) { "" } } }, widths)
}

/** The separator found most in the first line, outside quotes; a comma when there is none. */
private fun separatorOf(text: String): Char {
    val counts = HashMap<Char, Int>()
    var quoted = false
    for (char in text) {
        if (char == '"') quoted = !quoted
        if (quoted) continue
        if (char == '\n' && counts.isNotEmpty()) break
        if (char in SEPARATORS) counts[char] = (counts[char] ?: 0) + 1
    }
    return SEPARATORS.maxByOrNull { counts[it] ?: 0 } ?: ','
}

private val SEPARATORS = listOf(',', ';', '\t', '|')
private const val MAX_COLUMNS = 100
private const val MIN_WIDTH = 3
private const val MAX_WIDTH = 32
