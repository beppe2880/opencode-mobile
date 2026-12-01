package com.selios.reend.foundation.content

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Canonical ReEnd date, time and number formats, ported to multiplatform.
 *
 * Timestamps are always rendered in UTC. Editorial dates use English/Indonesian month
 * abbreviations; compact patterns (`yyyy.MM.dd`, `dd.MM.yyyy`) never localize.
 */
class ReEndFormat(
    val language: ReEndLanguage = ReEndLanguage.English,
    val copy: ReEndCopy = ReEndCopy.of(language),
) {

    /** BCP 47 tag used for editorial dates. */
    val dateLocale: String
        get() = language.dateLocaleTag

    /** BCP 47 tag used for numbers. */
    val numberLocale: String
        get() = language.numberLocaleTag

    private val shortMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )

    // ── Dates ────────────────────────────────────────────────────────────────────

    /** `15 Feb 2026`. */
    fun dateFull(date: LocalDate): String =
        "${date.dayOfMonth} ${shortMonths[date.monthNumber - 1]} ${date.year}"

    /** `15 Feb 2026` from a date-time (time ignored). */
    fun dateFull(dateTime: LocalDateTime): String = dateFull(dateTime.date)

    /** `2026.02.15`. */
    fun dateCompact(date: LocalDate): String =
        "${date.year.toString().padStart(4, '0')}.${date.monthNumber.two()}.${date.dayOfMonth.two()}"

    /** `2026.02.15` from a date-time (time ignored). */
    fun dateCompact(dateTime: LocalDateTime): String = dateCompact(dateTime.date)

    /** `2026.02.15 / 14:32:07 UTC`. */
    fun dateTimestamp(instant: Instant): String =
        dateTimestamp(instant.toLocalDateTime(TimeZone.UTC))

    /** `2026.02.15 / 14:32:07 UTC` from a UTC date-time. */
    fun dateTimestamp(dateTime: LocalDateTime): String =
        "${dateCompact(dateTime.date)} / ${dateTime.hour.two()}:${dateTime.minute.two()}:${dateTime.second.two()} UTC"

    /** `2026.02.15 / 14:32:07 UTC` from epoch milliseconds (UTC). */
    fun dateTimestamp(epochMillis: Long): String =
        dateTimestamp(Instant.fromEpochMilliseconds(epochMillis))

    /** `3 hours ago`; under a minute is `just now`. */
    fun dateRelative(instant: Instant, now: Instant = Clock.System.now()): String {
        val elapsedSeconds = (now - instant).inWholeSeconds.coerceAtLeast(0)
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

    /** Variant of [dateRelative] with epoch milliseconds. */
    fun dateRelative(epochMillis: Long, nowMillis: Long = Clock.System.now().toEpochMilliseconds()): String =
        dateRelative(Instant.fromEpochMilliseconds(epochMillis), Instant.fromEpochMilliseconds(nowMillis))

    /** `15.02.2026`. */
    fun dateBlogMeta(date: LocalDate): String =
        "${date.dayOfMonth.two()}.${date.monthNumber.two()}.${date.year}"

    /** `15.02.2026` from a date-time (time ignored). */
    fun dateBlogMeta(dateTime: LocalDateTime): String = dateBlogMeta(dateTime.date)

    // ── Numbers ──────────────────────────────────────────────────────────────────

    /** `1,247` (EN) / `1.247` (ID). */
    fun numberCount(value: Long): String = grouped(value.toString())

    /** `1,247` for an [Int]. */
    fun numberCount(value: Int): String = numberCount(value.toLong())

    /** `67%` from a proportion (`0.67`). */
    fun numberPercentage(fraction: Double): String =
        "${(fraction * 100.0).roundToLong()}%"

    /** `2.4.1`; never adds a `v` prefix. */
    fun numberVersion(major: Int, minor: Int, patch: Int): String = "$major.$minor.$patch"

    /** Normalizes a written version by trimming and dropping a leading `v`. */
    fun numberVersion(version: String): String =
        version.trim().removePrefix("v").removePrefix("V")

    /** `12.4 MB`; [bytes] must be >= 0. */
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

    /** Decimal number with fixed [fractionDigits], using locale separators. */
    fun numberDecimal(value: Double, fractionDigits: Int = 1): String {
        require(fractionDigits >= 0) { "fractionDigits must be >= 0" }
        if (fractionDigits == 0) return value.roundToLong().toString()
        val scale = generateSequence(1L) { it * 10 }.elementAt(fractionDigits)
        val rounded = (abs(value) * scale).roundToLong()
        val whole = rounded / scale
        val fraction = (rounded % scale).toString().padStart(fractionDigits, '0')
        val sign = if (value < 0 && rounded != 0L) "-" else ""
        return "$sign${grouped(whole.toString())}${language.decimalSeparator}$fraction"
    }

    /** `EF-404-3B2C`; the suffix is normalized but never translated. */
    fun numberErrorCode(status: Int, suffix: String): String =
        numberErrorCode(status.toString(), suffix)

    /** Variant with the status as text (`"404"`). */
    fun numberErrorCode(status: String, suffix: String): String {
        val normalizedStatus = status.trim()
        val normalizedSuffix = suffix.trim().removePrefix("#").uppercase()
        require(normalizedStatus.isNotEmpty()) { "status must not be blank" }
        require(normalizedSuffix.isNotEmpty()) { "suffix must not be blank" }
        return "EF-$normalizedStatus-$normalizedSuffix"
    }

    private fun grouped(digits: String): String {
        val negative = digits.startsWith('-')
        val body = if (negative) digits.drop(1) else digits
        val out = StringBuilder()
        body.forEachIndexed { index, ch ->
            if (index > 0 && (body.length - index) % 3 == 0) out.append(language.groupSeparator)
            out.append(ch)
        }
        return if (negative) "-$out" else out.toString()
    }

    private fun Int.two(): String = toString().padStart(2, '0')

    companion object {
        /** English format (`en-GB` dates, `en-US` numbers). */
        val English: ReEndFormat
            get() = ReEndFormat(ReEndLanguage.English)

        /** Indonesian format (`id-ID`). */
        val Indonesian: ReEndFormat
            get() = ReEndFormat(ReEndLanguage.Indonesian)

        /** Returns the formatter for [language]. */
        fun of(language: ReEndLanguage): ReEndFormat = ReEndFormat(language)

        /** Returns the formatter for a BCP 47 tag. */
        fun of(tag: String?): ReEndFormat = ReEndFormat(ReEndLanguage.fromTag(tag))
    }
}
