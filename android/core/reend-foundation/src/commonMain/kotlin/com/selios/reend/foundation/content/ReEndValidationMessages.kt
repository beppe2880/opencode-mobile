package com.selios.reend.foundation.content

/**
 * Error de validación tipado para producir el mensaje inline canónico.
 *
 * La UI sigue siendo responsabilidad del host: `ReEndInput(isError = true)`,
 * `ReEndHelperText(state = Error, text = …)` y `aria-describedby`/`semantics` para
 * anunciar el error una sola vez. Este tipo solo resuelve el copy.
 */
sealed interface ReEndValidationError {
    /** Campo obligatorio vacío. [field] es el label visible (p. ej. `EMAIL`). */
    data class Required(val field: String) : ReEndValidationError

    /** Email con formato inválido. */
    data object InvalidEmail : ReEndValidationError

    /** Contraseña por debajo del mínimo canónico de 8 caracteres. */
    data object PasswordTooShort : ReEndValidationError

    /** Límite de peticiones; [seconds] es el tiempo de espera real. */
    data class RateLimited(val seconds: Long) : ReEndValidationError

    /** Sin conexión o conexión interrumpida. */
    data object Network : ReEndValidationError

    /** Fallo del servidor. */
    data object Server : ReEndValidationError

    /** Permisos insuficientes. */
    data object PermissionDenied : ReEndValidationError

    /** Archivo por encima del límite; [megabytes] es el límite en MB. */
    data class FileTooLarge(val megabytes: Double) : ReEndValidationError

    /** Recurso no encontrado. */
    data object NotFound : ReEndValidationError

    /** Confirmación que no coincide. */
    data object Mismatch : ReEndValidationError
}

/**
 * Helper de errores inline: convierte un [ReEndValidationError] en la cadena canónica
 * del catálogo, interpolando `[FIELD]` y `[X]` sin concatenar traducciones.
 *
 * ```kotlin
 * ReEndValidationMessages.required("EMAIL")
 * // "EMAIL is required."
 *
 * ReEndValidationMessages.message(
 *     ReEndValidationError.FileTooLarge(12.4),
 *     ReEndCopy.Indonesian,
 * )
 * // "File melebihi batas 12,4 MB. Kompres atau pilih file lebih kecil."
 * ```
 *
 * Con `ReEndInput`:
 *
 * ```kotlin
 * ReEndInput(
 *     value = email,
 *     onValueChange = { email = it },
 *     isError = emailError != null,
 *     errorText = emailError?.let(ReEndValidationMessages::message),
 * )
 * ```
 */
object ReEndValidationMessages {

    /**
     * Resuelve el mensaje de [error] con el catálogo [copy] (EN por defecto).
     *
     * El límite de archivo se formatea con el locale del catálogo (`12.4` / `12,4`).
     */
    fun message(
        error: ReEndValidationError,
        copy: ReEndCopy = ReEndCopy.English,
    ): String = when (error) {
        is ReEndValidationError.Required -> required(error.field, copy)
        ReEndValidationError.InvalidEmail -> copy.errors.invalidEmail
        ReEndValidationError.PasswordTooShort -> copy.errors.passwordTooShort
        is ReEndValidationError.RateLimited -> rateLimited(error.seconds, copy)
        ReEndValidationError.Network -> copy.errors.networkError
        ReEndValidationError.Server -> copy.errors.serverError
        ReEndValidationError.PermissionDenied -> copy.errors.permissionDenied
        is ReEndValidationError.FileTooLarge -> fileTooLarge(error.megabytes, copy)
        ReEndValidationError.NotFound -> copy.errors.notFound
        ReEndValidationError.Mismatch -> copy.errors.mismatch
    }

    /** `[FIELD] is required.` / `[FIELD] wajib diisi.` */
    fun required(field: String, copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.required(field)

    /** `Enter a valid email address.` */
    fun invalidEmail(copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.invalidEmail

    /** `Password must be at least 8 characters.` */
    fun passwordTooShort(copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.passwordTooShort

    /** `Too many requests. Try again in [X] seconds.` */
    fun rateLimited(seconds: Long, copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.rateLimited(seconds)

    /** `Connection lost. Check your network status.` */
    fun networkError(copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.networkError

    /** `System malfunction. Our team has been notified.` */
    fun serverError(copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.serverError

    /** `Access restricted. Insufficient clearance level.` */
    fun permissionDenied(copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.permissionDenied

    /**
     * `File exceeds the [X] MB limit. …`
     *
     * @param megabytes límite en MB; se formatea con un decimal del locale.
     */
    fun fileTooLarge(megabytes: Double, copy: ReEndCopy = ReEndCopy.English): String {
        val formatted = ReEndFormat(copy.language).numberDecimal(megabytes, fractionDigits = 1)
        return copy.errors.fileTooLarge(formatted)
    }

    /** `Target not located. Verify the ID and try again.` */
    fun notFound(copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.notFound

    /** `Confirmation does not match. Re-enter to verify.` */
    fun mismatch(copy: ReEndCopy = ReEndCopy.English): String =
        copy.errors.mismatch
}
