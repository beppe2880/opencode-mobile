package com.selios.reend.foundation.content

/**
 * Canonical ReEnd content locales.
 *
 * The upstream Android library exposed `java.util.Locale`. The shared port keeps the same
 * language model but records BCP 47 tags instead, so date/number formatting stays
 * multiplatform and deterministic.
 */
enum class ReEndLanguage(
    /** Base BCP 47 tag (`en`, `id`). */
    val tag: String,
    /** Tag used for editorial dates. */
    val dateLocaleTag: String,
    /** Tag used for numbers, percentages and file sizes. */
    val numberLocaleTag: String,
    /** Thousands separator. */
    val groupSeparator: Char,
    /** Decimal separator. */
    val decimalSeparator: Char,
) {
    English(
        tag = "en",
        dateLocaleTag = "en-GB",
        numberLocaleTag = "en-US",
        groupSeparator = ',',
        decimalSeparator = '.',
    ),
    Indonesian(
        tag = "id",
        dateLocaleTag = "id-ID",
        numberLocaleTag = "id-ID",
        groupSeparator = '.',
        decimalSeparator = ',',
    ),
    ;

    /** Copy catalogue for this language. */
    val copy: ReEndCopy
        get() = ReEndCopy.of(this)

    companion object {
        val Default: ReEndLanguage = English

        /**
         * Resolves a language from a BCP 47 tag. Accepts the legacy `in` code for
         * Indonesian and falls back to English for unknown or blank values.
         */
        fun fromTag(tag: String?): ReEndLanguage {
            val normalized = tag?.trim()?.lowercase().orEmpty()
            return when {
                normalized == "id" ||
                    normalized.startsWith("id-") ||
                    normalized == "in" ||
                    normalized.startsWith("in-") -> Indonesian
                else -> Default
            }
        }
    }
}
