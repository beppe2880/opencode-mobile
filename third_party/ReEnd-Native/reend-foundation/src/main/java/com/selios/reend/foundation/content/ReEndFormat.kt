package com.selios.reend.foundation.content

import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Formatos canónicos de fecha, hora y número (`ai/10-content-strategy.md` §5).
 *
 * | Fecha | Ejemplo EN | Patrón |
 * |---|---|---|
 * | [dateFull] | `15 Feb 2026` | `d MMM yyyy` (`en-GB`) |
 * | [dateCompact] | `2026.02.15` | `yyyy.MM.dd` |
 * | [dateTimestamp] | `2026.02.15 / 14:32:07 UTC` | compacto + `HH:mm:ss 'UTC'` |
 * | [dateRelative] | `3 hours ago` | unidades de [ReEndCopy.relative] |
 * | [dateBlogMeta] | `15.02.2026` | `dd.MM.yyyy` |
 *
 * | Número | Ejemplo EN | Regla |
 * |---|---|---|
 * | [numberCount] | `1,247` | separador de miles del locale |
 * | [numberPercentage] | `67%` | entero, sin espacio |
 * | [numberVersion] | `2.4.1` | SemVer, sin `v` |
 * | [numberFileSize] | `12.4 MB` | un decimal, base 1024 |
 * | [numberErrorCode] | `EF-404-3B2C` | sufijo hex en mayúsculas |
 *
 * ```kotlin
 * val fmt = ReEndFormat.of(ReEndLanguage.English)
 * fmt.dateFull(LocalDate.of(2026, 2, 15))                  // "15 Feb 2026"
 * fmt.dateTimestamp(Instant.parse("2026-02-15T14:32:07Z")) // "2026.02.15 / 14:32:07 UTC"
 * fmt.numberCount(1_247)                                   // "1,247"
 * fmt.numberFileSize(13_002_342)                           // "12.4 MB"
 * ```
 *
 * Los timestamps siempre se muestran en UTC. Las fechas editoriales usan el locale del
 * idioma; los patrones `yyyy.MM.dd` y `dd.MM.yyyy` no se localizan. Los códigos de error
 * y las versiones nunca se traducen.
 *
 * @param language idioma que define los locales de fecha/número y las unidades relativas.
 * @param copy catálogo usado para [dateRelative]; por defecto el de [language].
 */
class ReEndFormat(
    val language: ReEndLanguage = ReEndLanguage.English,
    val copy: ReEndCopy = ReEndCopy.of(language),
) {

    /** Locale de fechas editoriales (`en-GB` o `id-ID`). */
    val dateLocale: Locale
        get() = language.dateLocale

    /** Locale de números (`en-US` o `id-ID`). */
    val numberLocale: Locale
        get() = language.numberLocale

    private val fullFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", dateLocale)
    private val compactFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd", dateLocale)
    private val timestampFormatter =
        DateTimeFormatter.ofPattern("yyyy.MM.dd / HH:mm:ss 'UTC'", dateLocale)
    private val blogMetaFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", dateLocale)

    // ---------------------------------------------------------------------------------
    // Fechas
    // ---------------------------------------------------------------------------------

    /** `15 Feb 2026` — mes abreviado de 3 letras, sin ordinales. */
    fun dateFull(date: LocalDate): String = date.format(fullFormatter)

    /** `15 Feb 2026` a partir de un [LocalDateTime] (se ignora la hora). */
    fun dateFull(dateTime: LocalDateTime): String = dateFull(dateTime.toLocalDate())

    /** `2026.02.15` — cero a la izquierda, separador punto. */
    fun dateCompact(date: LocalDate): String = date.format(compactFormatter)

    /** `2026.02.15` a partir de un [LocalDateTime] (se ignora la hora). */
    fun dateCompact(dateTime: LocalDateTime): String = dateCompact(dateTime.toLocalDate())

    /**
     * `2026.02.15 / 14:32:07 UTC` — el [Instant] se convierte a UTC antes de formatear.
     */
    fun dateTimestamp(instant: Instant): String =
        instant.atZone(ZoneOffset.UTC).format(timestampFormatter)

    /** `2026.02.15 / 14:32:07 UTC` — el [LocalDateTime] se interpreta como UTC. */
    fun dateTimestamp(dateTime: LocalDateTime): String = dateTime.format(timestampFormatter)

    /** `2026.02.15 / 14:32:07 UTC` desde epoch millis (UTC). */
    fun dateTimestamp(epochMillis: Long): String =
        dateTimestamp(Instant.ofEpochMilli(epochMillis))

    /**
     * `3 hours ago` — redondeo hacia abajo; menos de un minuto es `just now`.
     *
     * @param instant instante pasado que se describe.
     * @param now referencia; inyectable para tests deterministas.
     */
    fun dateRelative(instant: Instant, now: Instant = Instant.now()): String {
        val elapsedSeconds = Duration.between(instant, now).seconds.coerceAtLeast(0)
        val relative = copy.relative
        return when {
            elapsedSeconds < 60 -> relative.justNow
            elapsedSeconds < 3_600 -> relative.minutes(elapsedSeconds / 60)
            elapsedSeconds < 86_400 -> relative.hours(elapsedSeconds / 3_600)
            elapsedSeconds < 604_800 -> relative.days(elapsedSeconds / 86_400)
            elapsedSeconds < 2_592_000 -> relative.weeks(elapsedSeconds / 604_800)
            elapsedSeconds < 31_536_000 -> relative.months(elapsedSeconds / 2_592_000)
            else -> relative.years(elapsedSeconds / 31_536_000)
        }
    }

    /** Variante de [dateRelative] con epoch millis. */
    fun dateRelative(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String =
        dateRelative(Instant.ofEpochMilli(epochMillis), Instant.ofEpochMilli(nowMillis))

    /** `15.02.2026` — solo metadatos de blog/archivo. */
    fun dateBlogMeta(date: LocalDate): String = date.format(blogMetaFormatter)

    /** `15.02.2026` a partir de un [LocalDateTime] (se ignora la hora). */
    fun dateBlogMeta(dateTime: LocalDateTime): String = dateBlogMeta(dateTime.toLocalDate())

    // ---------------------------------------------------------------------------------
    // Números
    // ---------------------------------------------------------------------------------

    /** `1,247` (EN) / `1.247` (ID): entero con separador de miles del locale. */
    fun numberCount(value: Long): String =
        NumberFormat.getIntegerInstance(numberLocale).format(value)

    /** `1,247` para un [Int]. */
    fun numberCount(value: Int): String = numberCount(value.toLong())

    /**
     * `67%` — [fraction] es una proporción (`0.67`), redondeada al entero más cercano.
     * Sin espacio antes del signo `%`.
     */
    fun numberPercentage(fraction: Double): String =
        "${(fraction * 100.0).roundToLong()}%"

    /** `2.4.1` — SemVer `major.minor.patch`; no añade prefijo `v`. */
    fun numberVersion(major: Int, minor: Int, patch: Int): String =
        "$major.$minor.$patch"

    /** Normaliza una versión ya escrita quitando espacios y un posible prefijo `v`. */
    fun numberVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V")

    /**
     * `12.4 MB` — un decimal y espacio antes de la unidad. [bytes] debe ser ≥ 0.
     *
     * @param binary `true` usa base 1024 (B/KB/MB/GB/TB/PB); `false` usa base 1000.
     */
    fun numberFileSize(bytes: Long, binary: Boolean = true): String {
        require(bytes >= 0) { "bytes must be >= 0" }
        val base = if (binary) 1024.0 else 1000.0
        val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")

        var value = bytes.toDouble()
        var unitIndex = 0
        while (value >= base && unitIndex < units.lastIndex) {
            value /= base
            unitIndex++
        }

        val digits = if (unitIndex == 0) 0 else 1
        return "${numberDecimal(value, digits)} ${units[unitIndex]}"
    }

    /**
     * Número decimal con [fractionDigits] fijos, usando el separador del locale.
     *
     * Se usa internamente para tamaños de archivo y por
     * [ReEndValidationMessages] para interpolar límites en MB.
     */
    fun numberDecimal(value: Double, fractionDigits: Int = 1): String {
        require(fractionDigits >= 0) { "fractionDigits must be >= 0" }
        val format = NumberFormat.getNumberInstance(numberLocale).apply {
            minimumFractionDigits = fractionDigits
            maximumFractionDigits = fractionDigits
        }
        return format.format(value)
    }

    /**
     * `EF-404-3B2C` — `EF-` + status + `-` + sufijo hex en mayúsculas.
     *
     * El sufijo se normaliza (trim, sin `#`, mayúsculas) pero el código no se traduce.
     */
    fun numberErrorCode(status: Int, suffix: String): String =
        numberErrorCode(status.toString(), suffix)

    /** Variante con el status como texto (`"404"`). */
    fun numberErrorCode(status: String, suffix: String): String {
        val normalizedStatus = status.trim()
        val normalizedSuffix = suffix.trim().removePrefix("#").uppercase(Locale.ROOT)
        require(normalizedStatus.isNotEmpty()) { "status must not be blank" }
        require(normalizedSuffix.isNotEmpty()) { "suffix must not be blank" }
        return "EF-$normalizedStatus-$normalizedSuffix"
    }

    companion object {
        /** Formato inglés (`en-GB` fechas, `en-US` números). */
        val English: ReEndFormat
            get() = ReEndFormat(ReEndLanguage.English)

        /** Formato indonesio (`id-ID`). */
        val Indonesian: ReEndFormat
            get() = ReEndFormat(ReEndLanguage.Indonesian)

        /** Devuelve el formateador del [language] indicado. */
        fun of(language: ReEndLanguage): ReEndFormat = ReEndFormat(language)

        /** Devuelve el formateador para una etiqueta BCP 47 (`en`, `id`, `id-ID`…). */
        fun of(tag: String?): ReEndFormat = ReEndFormat(ReEndLanguage.fromTag(tag))
    }
}
