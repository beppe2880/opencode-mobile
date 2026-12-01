package com.selios.reend.foundation.content

import java.util.Locale

/**
 * Locales canónicos de la capa de contenido ReEnd (`ai/10-content-strategy.md` §7.4).
 *
 * El sistema usa **EN / ID** (inglés e indonesio), no EN/ES. Cada idioma declara dos
 * locales distintos a propósito:
 *
 * - [dateLocale]: fechas editoriales con orden `d MMM yyyy` (`en-GB`). El orden
 *   `yyyy.MM.dd` de los formatos compactos no se localiza.
 * - [numberLocale]: números de referencia del design system (`en-US`: `1,247`). En ID
 *   el separador cambia a `.` (`1.247`) y el decimal a `,` (`12,4 MB`).
 *
 * ```kotlin
 * ReEndLanguage.fromTag("id-ID") // ReEndLanguage.Indonesian
 * ReEndLanguage.English.dateLocale // Locale.UK
 * ReEndLanguage.English.numberLocale // Locale.US
 * ```
 */
enum class ReEndLanguage(
    /** Etiqueta BCP 47 base del locale (`en`, `id`). */
    val tag: String,
    /** Locale para fechas editoriales (`d MMM yyyy`). */
    val dateLocale: Locale,
    /** Locale para números, porcentajes y tamaños de archivo. */
    val numberLocale: Locale,
) {
    /** Inglés: fechas `en-GB`, números `en-US`. */
    English(
        tag = "en",
        dateLocale = Locale.UK,
        numberLocale = Locale.US,
    ),

    /** Bahasa Indonesia: fechas y números con locale `id-ID`. */
    Indonesian(
        tag = "id",
        dateLocale = Locale.forLanguageTag("id-ID"),
        numberLocale = Locale.forLanguageTag("id-ID"),
    ),
    ;

    /** Catálogo de copy canónico para este idioma. */
    val copy: ReEndCopy
        get() = ReEndCopy.of(this)

    companion object {
        /** Idioma por defecto del design system: inglés. */
        val Default: ReEndLanguage = English

        /**
         * Resuelve un idioma desde una etiqueta BCP 47 (`en`, `en-GB`, `id`, `id-ID`).
         *
         * Acepta el código legacy `in` de Android/Java para indonesio. Cualquier valor
         * desconocido o vacío cae en [Default] (inglés), igual que el fallback de la web.
         */
        fun fromTag(tag: String?): ReEndLanguage {
            val normalized = tag?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return when {
                normalized == "id" ||
                    normalized.startsWith("id-") ||
                    normalized == "in" ||
                    normalized.startsWith("in-") -> Indonesian
                else -> Default
            }
        }

        /** Resuelve un idioma desde un [Locale] de la plataforma. */
        fun fromLocale(locale: Locale): ReEndLanguage = fromTag(locale.toLanguageTag())
    }
}
