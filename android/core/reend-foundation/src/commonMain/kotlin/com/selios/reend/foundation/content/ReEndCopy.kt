package com.selios.reend.foundation.content

/**
 * Catálogo de cadenas canónicas de la capa de contenido ReEnd.
 *
 * La fuente de verdad son `ReEnd-components/src/locales/en/{common,strategy}.json` y su
 * paridad `id/`, junto con `ai/10-content-strategy.md`. Los términos de marca
 * (`Endministrator`, `EF-SYS`, `Endfield`, `Deploy`, `Execute`, `Initialize`, `Scan`,
 * códigos de error, tokens y claves de API) **no se traducen**.
 *
 * ```kotlin
 * val copy = ReEndCopy.of(ReEndLanguage.Indonesian)
 * copy.actions.saveChanges      // "SIMPAN PERUBAHAN"
 * copy.navigation.items         // ["HOME", "DOCS", "BLOG", "ABOUT"]
 * copy.errors.required("EMAIL") // "EMAIL wajib diisi."
 * copy.placeholders.email.placeholder // "endministrator@endfield.icu"
 * ```
 *
 * El catálogo es inmutable y no depende de Compose: se puede usar desde tests, previews,
 * ViewModels o cualquier host. Para un catálogo propio, implementa esta interfaz o parte
 * de los `data class` con `copy(...)`.
 */
interface ReEndCopy {
    /** Idioma del catálogo. */
    val language: ReEndLanguage

    /** Labels de acciones, navegación y CTAs canónicos. */
    val actions: ReEndActionCopy

    /** Labels de navegación (header/footer). */
    val navigation: ReEndNavigationCopy

    /** Mensajes de error y plantillas de validación. */
    val errors: ReEndErrorCopy

    /** Labels y placeholders de formulario. */
    val placeholders: ReEndPlaceholderCopy

    /** Constantes de voz de marca (§1.5 de `10-content-strategy.md`). */
    val voice: ReEndVoiceCopy

    /** Unidades de fechas relativas (`3 hours ago` / `3 jam yang lalu`). */
    val relative: ReEndRelativeCopy

    companion object {
        /** Catálogo inglés (EN). */
        val English: ReEndCopy
            get() = ReEndCopyEn

        /** Catálogo indonesio (ID). */
        val Indonesian: ReEndCopy
            get() = ReEndCopyId

        /** Devuelve el catálogo del [language] indicado. */
        fun of(language: ReEndLanguage): ReEndCopy = when (language) {
            ReEndLanguage.English -> English
            ReEndLanguage.Indonesian -> Indonesian
        }

        /** Devuelve el catálogo para una etiqueta BCP 47 (`en`, `id`, `id-ID`…). */
        fun of(tag: String?): ReEndCopy = of(ReEndLanguage.fromTag(tag))
    }
}

/**
 * Labels de acción canónicos.
 *
 * Los CTAs de [submitReport], [saveChanges], [deleteItem], [deleteRecord], [goBack],
 * [viewDetails], [createProject] y [deployPackage] siguen la regla “verbo + objeto, sin
 * artículos, en MAYÚSCULAS y sin punto final” (§2.2). [externalLink] conserva el glifo
 * `↗` del ejemplo canónico.
 */
data class ReEndActionCopy(
    val loading: String,
    val copy: String,
    val copied: String,
    val retry: String,
    val cancel: String,
    val delete: String,
    val close: String,
    val search: String,
    val previous: String,
    val next: String,
    val reset: String,
    val clearFilter: String,
    val skipToMain: String,
    val backToHome: String,
    val openDocs: String,
    val goToDocs: String,
    val returnHome: String,
    val submitReport: String,
    val saveChanges: String,
    val deleteItem: String,
    val deleteRecord: String,
    val goBack: String,
    val viewDetails: String,
    val createProject: String,
    val deployPackage: String,
    val externalLink: String,
)

/**
 * Labels de navegación. [items] reproduce el set canónico de la demo
 * (`HOME` `DOCS` `BLOG` `ABOUT`), que es idéntico en EN e ID.
 */
data class ReEndNavigationCopy(
    val home: String,
    val docs: String,
    val blog: String,
    val about: String,
    val components: String,
    val tokens: String,
    val patterns: String,
    val github: String,
) {
    /** Set canónico de navegación principal. */
    val items: List<String>
        get() = listOf(home, docs, blog, about)
}

/**
 * Mensajes de error canónicos (§4.2) y textos de estado del sistema.
 *
 * Las plantillas conservan los marcadores `[FIELD]` y `[X]`; usa [required],
 * [rateLimited] y [fileTooLarge] para interpolar sin concatenar traducciones.
 */
data class ReEndErrorCopy(
    val requiredTemplate: String,
    val invalidEmail: String,
    val passwordTooShort: String,
    val rateLimitedTemplate: String,
    val networkError: String,
    val serverError: String,
    val permissionDenied: String,
    val fileTooLargeTemplate: String,
    val notFound: String,
    val mismatch: String,
    val operationFailed: String,
    val sessionExpired: String,
    val sectionError: String,
    val notFoundLabel: String,
    val notFoundTitle: String,
    val notFoundDescription: String,
) {
    /** `[FIELD] is required.` con el nombre de campo recibido. */
    fun required(field: String): String = requiredTemplate.replace("[FIELD]", field)

    /** `Too many requests. Try again in [X] seconds.` */
    fun rateLimited(seconds: Long): String =
        rateLimitedTemplate.replace("[X]", seconds.toString())

    /**
     * `File exceeds the [X] MB limit. …`
     *
     * @param megabytes valor ya formateado con el locale (`12.4` / `12,4`).
     */
    fun fileTooLarge(megabytes: String): String =
        fileTooLargeTemplate.replace("[X]", megabytes)
}

/** Label y placeholder de un campo de formulario. */
data class ReEndPlaceholderFieldCopy(
    val label: String,
    val placeholder: String,
)

/**
 * Los 10 placeholders canónicos (§3.2) más los placeholders de búsqueda de la web.
 *
 * El placeholder describe formato/ejemplo y nunca sustituye al label visible.
 */
data class ReEndPlaceholderCopy(
    val email: ReEndPlaceholderFieldCopy,
    val username: ReEndPlaceholderFieldCopy,
    val password: ReEndPlaceholderFieldCopy,
    val search: ReEndPlaceholderFieldCopy,
    val url: ReEndPlaceholderFieldCopy,
    val message: ReEndPlaceholderFieldCopy,
    val code: ReEndPlaceholderFieldCopy,
    val file: ReEndPlaceholderFieldCopy,
    val date: ReEndPlaceholderFieldCopy,
    val tags: ReEndPlaceholderFieldCopy,
    val searchComponents: String,
    val filter: String,
) {
    /** Los 10 campos canónicos, en el orden de la tabla §3.2. */
    val fields: List<ReEndPlaceholderFieldCopy>
        get() = listOf(email, username, password, search, url, message, code, file, date, tags)
}

/**
 * Constantes de voz de marca (§1.5).
 *
 * [user] y [system] son valores sin comillas para usar en UI; [userLabel] y
 * [systemLabel] reproducen las cadenas entrecomilladas de la documentación.
 */
data class ReEndVoiceCopy(
    val hero: String,
    val error: String,
    val success: String,
    val warning: String,
    val cta: String,
    val user: String,
    val system: String,
    val systemShort: String,
    val operations: List<String>,
) {
    /** `"Endministrator"` (forma de documentación). */
    val userLabel: String
        get() = "\"$user\""

    /** `"Endfield System" / "EF-SYS"` (forma de documentación). */
    val systemLabel: String
        get() = "\"$system\" / \"$systemShort\""

    /** `"Deploy", "Execute", "Initialize", "Scan"` (forma de documentación). */
    val operationsLabel: String
        get() = operations.joinToString(", ") { "\"$it\"" }
}

/**
 * Unidades de fecha relativa. La estructura se localiza, pero el redondeo siempre es
 * hacia abajo (§5.2).
 *
 * ```kotlin
 * ReEndCopy.English.relative.hours(3)      // "3 hours ago"
 * ReEndCopy.Indonesian.relative.hours(3)   // "3 jam yang lalu"
 * ```
 */
data class ReEndRelativeCopy(
    val justNow: String,
    val minuteAgo: String,
    val minutesAgo: String,
    val hourAgo: String,
    val hoursAgo: String,
    val dayAgo: String,
    val daysAgo: String,
    val weekAgo: String,
    val weeksAgo: String,
    val monthAgo: String,
    val monthsAgo: String,
    val yearAgo: String,
    val yearsAgo: String,
) {
    fun minutes(count: Long): String = amount(count, minuteAgo, minutesAgo)
    fun hours(count: Long): String = amount(count, hourAgo, hoursAgo)
    fun days(count: Long): String = amount(count, dayAgo, daysAgo)
    fun weeks(count: Long): String = amount(count, weekAgo, weeksAgo)
    fun months(count: Long): String = amount(count, monthAgo, monthsAgo)
    fun years(count: Long): String = amount(count, yearAgo, yearsAgo)

    private fun amount(count: Long, one: String, many: String): String =
        if (count == 1L) one else many.replace("[X]", count.toString())
}
