package com.selios.reend.components.core

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.selios.reend.components.inputs.ReEndHelperText
import com.selios.reend.components.inputs.ReEndHelperTextState
import com.selios.reend.foundation.content.ReEndValidationMessages
import com.selios.reend.foundation.theme.ReEndSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Debounce por defecto del autosave de [ReEndForm] (600 ms). */
const val ReEndFormAutosaveDelayMillis: Long = 600L

/** Estado del envío de un [ReEndForm]. */
enum class ReEndFormSubmitStatus { Idle, Submitting, Success, Error }

/**
 * Instantánea del envío de un formulario.
 *
 * - [Idle]: sin envío en curso.
 * - [Submitting]: envío en curso; la UI debe bloquear la edición y el botón.
 * - [Success]: el último envío terminó correctamente.
 * - [Error]: el último envío falló; [errorMessage] es el mensaje de formulario.
 *
 * La web no impone un shape concreto de error; este tipo solo modela el estado
 * observable para que el host decida si muestra un banner, un toast o un inline.
 */
@Immutable
data class ReEndFormSubmitState(
    val status: ReEndFormSubmitStatus = ReEndFormSubmitStatus.Idle,
    val errorMessage: String? = null,
) {
    val isIdle: Boolean get() = status == ReEndFormSubmitStatus.Idle
    val isSubmitting: Boolean get() = status == ReEndFormSubmitStatus.Submitting
    val isSuccess: Boolean get() = status == ReEndFormSubmitStatus.Success
    val isError: Boolean get() = status == ReEndFormSubmitStatus.Error

    companion object {
        val Idle = ReEndFormSubmitState(ReEndFormSubmitStatus.Idle)
        val Submitting = ReEndFormSubmitState(ReEndFormSubmitStatus.Submitting)
        val Success = ReEndFormSubmitState(ReEndFormSubmitStatus.Success)

        /** Error de envío con mensaje opcional. */
        fun error(message: String? = null): ReEndFormSubmitState =
            ReEndFormSubmitState(ReEndFormSubmitStatus.Error, message)
    }
}

/**
 * Resultado que devuelve el `onSubmit` de [ReEndForm].
 *
 * Devuelve [Success] o [Failure] en lugar de lanzar para que el formulario
 * actualice su estado sin obligar al host a conocer transiciones internas.
 * Una excepción no controlada también se traduce a [Failure] (con `message`),
 * salvo `CancellationException`, que se propaga.
 */
@Immutable
sealed interface ReEndFormSubmitResult {
    data object Success : ReEndFormSubmitResult

    /** Fallo de envío; [message] se publica como error de formulario. */
    data class Failure(val message: String? = null) : ReEndFormSubmitResult
}

/**
 * Regla declarativa de un campo del formulario. No impone ningún campo concreto:
 * el host decide ids, labels y validadores.
 *
 * @param id clave estable usada en [ReEndFormState.values] y `errors`.
 * @param label etiqueta visible que se usa en el mensaje de obligatorio.
 * @param required exige un valor no vacío.
 * @param validator validador opcional; devuelve el mensaje o `null` si es válido.
 *   No se ejecuta para un campo opcional vacío.
 */
@Immutable
data class ReEndFormField(
    val id: String,
    val label: String? = null,
    val required: Boolean = false,
    val validator: ((String) -> String?)? = null,
)

/**
 * Error de [field] para [value], o `null` si es válido.
 *
 * Reglas:
 * - Obligatorio vacío ⇒ mensaje canónico `"[FIELD] is required."`.
 * - Opcional vacío ⇒ válido, sin ejecutar el validador.
 * - Resto ⇒ resultado de [ReEndFormField.validator].
 *
 * Función pura para probar la validación sin composición.
 */
fun reEndFormFieldError(field: ReEndFormField, value: String): String? = when {
    field.required && value.isBlank() ->
        ReEndValidationMessages.required(field.label ?: field.id)
    value.isBlank() -> null
    else -> field.validator?.invoke(value)
}

/**
 * Valida todos los [fields] contra [values] y devuelve `id → mensaje` de los inválidos.
 *
 * Los campos ausentes en [values] se tratan como cadena vacía.
 */
fun reEndFormValidate(
    fields: List<ReEndFormField>,
    values: Map<String, String>,
): Map<String, String> = buildMap {
    fields.forEach { field ->
        reEndFormFieldError(field, values[field.id].orEmpty())?.let { message ->
            put(field.id, message)
        }
    }
}

/**
 * Regla pura de habilitación del submit.
 *
 * `canSubmit` es `false` mientras se envía o cuando un campo declarado no es
 * válido. No ejecuta validadores personalizados de [ReEndForm] porque pueden
 * depender de servicios externos; esos se evalúan al pulsar enviar.
 */
fun reEndFormCanSubmit(
    fields: List<ReEndFormField>,
    values: Map<String, String>,
    submitState: ReEndFormSubmitState,
    enabled: Boolean = true,
): Boolean = enabled &&
    !submitState.isSubmitting &&
    reEndFormValidate(fields, values).isEmpty()

/**
 * Estado observable de [ReEndForm], sin dependencias de Android.
 *
 * Mantiene valores, errores por campo y el estado de envío. Se puede crear en un
 * ViewModel (JVM) o recordar con [rememberReEndFormState]. No impone campos: el
 * host registra los que necesite en [ReEndFormField] y usa [setValue].
 *
 * ```kotlin
 * val form = rememberReEndFormState()
 * ReEndForm(
 *     state = form,
 *     fields = listOf(ReEndFormField("email", required = true)),
 *     onSubmit = { values -> save(values) },
 * ) {
 *     ReEndInput(
 *         value = form.value("email"),
 *         onValueChange = { form.setValue("email", it) },
 *         state = if (form.error("email") != null) ReEndFieldState.Error else ReEndFieldState.Default,
 *         keyboardActions = imeActions(),
 *     )
 * }
 * ```
 *
 * Escribir un valor limpia el error de ese campo y devuelve el envío a [Idle]
 * cuando el estado anterior era `Success`/`Error`.
 */
@Stable
class ReEndFormState(initialValues: Map<String, String> = emptyMap()) {

    private val initialSnapshot: Map<String, String> = initialValues.toMap()
    private val _values = mutableStateMapOf<String, String>().apply { putAll(initialValues) }
    private val _errors = mutableStateMapOf<String, String>()

    /** Valores actuales (solo lectura). */
    val values: Map<String, String> get() = _values

    /** Errores por campo (solo lectura). */
    val errors: Map<String, String> get() = _errors

    /** Estado del último envío. */
    var submitState by mutableStateOf(ReEndFormSubmitState.Idle)
        private set

    /** `true` si hay cambios desde el último [markSaved] o [reset]. */
    var isDirty by mutableStateOf(false)
        private set

    fun value(id: String): String = _values[id].orEmpty()

    fun error(id: String): String? = _errors[id]

    /**
     * Actualiza [id]. No hace nada si el valor no cambia; en caso contrario
     * limpia el error del campo y marca el formulario como sucio.
     */
    fun setValue(id: String, value: String) {
        if (_values[id].orEmpty() == value) return
        _values[id] = value
        _errors.remove(id)
        isDirty = true
        invalidateSubmitResult()
    }

    /** Aplica varios valores con la misma semántica que [setValue]. */
    fun setValues(values: Map<String, String>) {
        var changed = false
        values.forEach { (id, value) ->
            if (_values[id].orEmpty() != value) {
                _values[id] = value
                _errors.remove(id)
                changed = true
            }
        }
        if (changed) {
            isDirty = true
            invalidateSubmitResult()
        }
    }

    /** Publica un error inline para [id]. */
    fun setError(id: String, message: String?) {
        if (message.isNullOrBlank()) {
            _errors.remove(id)
        } else {
            _errors[id] = message
        }
    }

    /** Reemplaza todos los errores por [errors]. */
    fun setErrors(errors: Map<String, String>) {
        _errors.clear()
        errors.forEach { (id, message) ->
            if (message.isNotBlank()) _errors[id] = message
        }
    }

    fun clearErrors() {
        _errors.clear()
    }

    /**
     * Valida [fields], reemplaza los errores inline y devuelve `true` si todo es válido.
     * Un formulario válido limpia los errores previos.
     */
    fun validate(fields: List<ReEndFormField>): Boolean {
        val result = reEndFormValidate(fields, _values)
        setErrors(result)
        return result.isEmpty()
    }

    /** `true` si [fields] están completos y no hay envío en curso. */
    fun canSubmit(
        fields: List<ReEndFormField> = emptyList(),
        enabled: Boolean = true,
    ): Boolean = reEndFormCanSubmit(fields, _values, submitState, enabled)

    /**
     * Marca el inicio de un envío. Devuelve `false` si ya había uno en curso.
     * No valida: [ReEndForm] valida antes de llamar.
     */
    fun beginSubmit(): Boolean {
        if (submitState.isSubmitting) return false
        submitState = ReEndFormSubmitState.Submitting
        return true
    }

    /** Cierra el envío como correcto y limpia el flag de cambios. */
    fun succeed() {
        submitState = ReEndFormSubmitState.Success
        isDirty = false
    }

    /** Cierra el envío como fallido con [message] opcional. */
    fun fail(message: String? = null) {
        submitState = ReEndFormSubmitState.error(message)
    }

    /** Vuelve a [ReEndFormSubmitStatus.Idle] si el envío fue cancelado. */
    fun cancelSubmit() {
        if (submitState.isSubmitting) submitState = ReEndFormSubmitState.Idle
    }

    /** Marca los valores actuales como persistidos (usado por el autosave). */
    fun markSaved() {
        isDirty = false
    }

    /**
     * Vuelve a los valores iniciales (o a [values]) y limpia errores y envío.
     */
    fun reset(values: Map<String, String> = initialSnapshot) {
        _values.clear()
        _values.putAll(values)
        _errors.clear()
        submitState = ReEndFormSubmitState.Idle
        isDirty = false
    }

    private fun invalidateSubmitResult() {
        if (submitState.isSuccess || submitState.isError) {
            submitState = ReEndFormSubmitState.Idle
        }
    }
}

/** Recuerda un [ReEndFormState] con [initialValues]. */
@Composable
fun rememberReEndFormState(
    initialValues: Map<String, String> = emptyMap(),
): ReEndFormState = remember { ReEndFormState(initialValues) }

/**
 * Señal de habilitación para campos arbitrarios dentro de [ReEndForm].
 *
 * Vale `false` durante `Submitting` y cuando el formulario está deshabilitado.
 * Los campos propios de ReEnd que no leen este local deben recibir
 * `scope.fieldEnabled`/`scope.contentEnabled` en su parámetro `enabled`.
 */
val LocalReEndFormEnabled = staticCompositionLocalOf { true }

/**
 * Binding de un campo para [ReEndFormScope.field].
 *
 * Los getters leen el estado observado, así que usarlo durante la composición
 * (p. ej. `value = field("email").value`) provoca recomposición al cambiar.
 */
@Stable
class ReEndFormFieldBinding internal constructor(
    private val state: ReEndFormState,
    val id: String,
) {
    val value: String get() = state.value(id)
    val error: String? get() = state.error(id)
    val hasError: Boolean get() = error != null
    val onValueChange: (String) -> Unit = { state.setValue(id, it) }
}

/**
 * Ámbito de contenido de [ReEndForm].
 *
 * Expone helpers para conectar campos sin imponer una estructura: valores,
 * errores, acciones IME y el estado de habilitación compartido.
 */
@Stable
class ReEndFormScope internal constructor(
    val state: ReEndFormState,
    private val controller: ReEndFormController,
    private val enabled: Boolean,
) {
    /** `true` si el formulario está habilitado (aunque no esté enviando). */
    val isEnabled: Boolean get() = enabled

    /** `true` mientras hay un envío en curso. */
    val isSubmitting: Boolean get() = state.submitState.isSubmitting

    /** Estado útil para `enabled =` de inputs: `false` durante el envío. */
    val fieldEnabled: Boolean get() = enabled && !state.submitState.isSubmitting

    /** `true` si se puede enviar ahora (campos declarados válidos y sin envío). */
    val canSubmit: Boolean get() = controller.canSubmit()

    /** Envía el formulario (valida y actualiza [ReEndFormState.submitState]). */
    fun submit() {
        controller.submit()
    }

    fun value(id: String): String = state.value(id)

    fun error(id: String): String? = state.error(id)

    fun updateField(id: String, value: String) {
        state.setValue(id, value)
    }

    /** Binding de lectura/escritura para un campo. */
    fun field(id: String): ReEndFormFieldBinding = ReEndFormFieldBinding(state, id)

    /**
     * Acciones de teclado IME que envían el formulario en
     * `Done`/`Go`/`Send`/`Search`.
     *
     * @param onNext acción opcional para `Next` (normalmente mover el foco);
     *   si es `null`, `Next` conserva el comportamiento por defecto del campo.
     */
    fun imeActions(onNext: (() -> Unit)? = null): KeyboardActions {
        val submit = { controller.submit() }
        return if (onNext == null) {
            KeyboardActions(
                onDone = { submit() },
                onGo = { submit() },
                onSend = { submit() },
                onSearch = { submit() },
            )
        } else {
            KeyboardActions(
                onNext = { onNext() },
                onDone = { submit() },
                onGo = { submit() },
                onSend = { submit() },
                onSearch = { submit() },
            )
        }
    }
}

/**
 * Controlador interno que mantiene la última configuración de [ReEndForm] sin
 * recrear el [ReEndFormScope] en cada recomposición.
 */
internal class ReEndFormController(
    private val state: ReEndFormState,
    private val scope: CoroutineScope,
) {
    var fields: List<ReEndFormField> = emptyList()
    var enabled: Boolean = true
    var validate: ((Map<String, String>) -> Map<String, String>)? = null
    var onValidationFailed: ((Map<String, String>) -> Unit)? = null
    var onSubmit: suspend (Map<String, String>) -> ReEndFormSubmitResult = {
        ReEndFormSubmitResult.Success
    }

    fun canSubmit(): Boolean = enabled && state.canSubmit(fields, enabled)

    /** Devuelve `true` si el evento de envío fue atendido (aunque falle validación). */
    fun submit(): Boolean {
        if (!enabled || state.submitState.isSubmitting) return false

        val fieldErrors = reEndFormValidate(fields, state.values)
        val extraErrors = validate?.invoke(state.values.toMap()).orEmpty()
        val merged = fieldErrors + extraErrors
        if (merged.isNotEmpty()) {
            state.setErrors(merged)
            onValidationFailed?.invoke(merged)
            return true
        }

        state.clearErrors()
        if (!state.beginSubmit()) return false
        val values = state.values.toMap()
        val submit = onSubmit
        scope.launch {
            try {
                when (val result = submit(values)) {
                    ReEndFormSubmitResult.Success -> state.succeed()
                    is ReEndFormSubmitResult.Failure -> state.fail(result.message)
                }
            } catch (cancelled: CancellationException) {
                state.cancelSubmit()
                throw cancelled
            } catch (error: Throwable) {
                state.fail(error.message)
            }
        }
        return true
    }
}

/**
 * Formulario sin campos impuestos.
 *
 * Responsabilidades:
 * - validar [fields] y validadores adicionales de [validate] antes de enviar;
 * - exponer `Idle/Submitting/Success/Error` en [state] y bloquear el submit
 *   mientras `Submitting`;
 * - permitir enviar con `Enter`, `NumpadEnter` y acciones IME
 *   (`Done/Go/Send/Search`) mediante [ReEndFormScope.imeActions];
 * - autosave opcional con debounce, cancelando el guardado pendiente cuando
 *   llega un valor nuevo.
 *
 * El contenido recibe un [ReEndFormScope] y decide qué campos pintar. Durante el
 * envío, [LocalReEndFormEnabled] vale `false` y `scope.fieldEnabled` es `false`.
 *
 * ```kotlin
 * ReEndForm(
 *     state = form,
 *     fields = fields,
 *     onSubmit = { values -> if (save(values)) Success else Failure("Retry") },
 *     onAutosave = { values -> draft.save(values) },
 * ) {
 *     ReEndInput(
 *         value = field("title").value,
 *         onValueChange = field("title").onValueChange,
 *         enabled = fieldEnabled,
 *         keyboardActions = imeActions(),
 *     )
 * }
 * ```
 *
 * @param state modelo observable del formulario.
 * @param onSubmit envío suspendido; su resultado actualiza [state]. Si lanza,
 *   el mensaje de la excepción se usa como error de formulario.
 * @param modifier modifier del contenedor.
 * @param fields reglas de validación de campos. Vacío = sin validación declarativa.
 * @param enabled deshabilita el envío y publica `LocalReEndFormEnabled = false`.
 * @param submitOnEnter envía con `Enter`/`NumpadEnter` (sin `Shift`). Usa
 *   `onKeyEvent` (burbuja), por lo que un campo multilínea puede consumir Enter antes.
 * @param autosaveDelayMillis debounce del autosave; se ignora si [onAutosave] es `null`.
 * @param onAutosave guardado automático opcional. El formulario lo cancela si llega
 *   otro cambio antes del debounce.
 * @param onAutosaveError recibe fallos del autosave; el formulario sigue `isDirty`.
 * @param validate validadores adicionales que dependen de varios campos; se suman a
 *   los de [fields] al enviar.
 * @param onValidationFailed recibe el mapa de errores cuando la validación bloquea el envío.
 * @param showFormError pinta el mensaje de `submitState.errorMessage` como live region.
 * @param formError slot opcional para el error de formulario (recibe el mensaje).
 * @param content campos y controles del formulario.
 */
@Composable
fun ReEndForm(
    state: ReEndFormState,
    onSubmit: suspend (Map<String, String>) -> ReEndFormSubmitResult,
    modifier: Modifier = Modifier,
    fields: List<ReEndFormField> = emptyList(),
    enabled: Boolean = true,
    submitOnEnter: Boolean = true,
    autosaveDelayMillis: Long = ReEndFormAutosaveDelayMillis,
    onAutosave: (suspend (Map<String, String>) -> Unit)? = null,
    onAutosaveError: ((Throwable) -> Unit)? = null,
    validate: ((Map<String, String>) -> Map<String, String>)? = null,
    onValidationFailed: ((Map<String, String>) -> Unit)? = null,
    showFormError: Boolean = true,
    formError: (@Composable (String) -> Unit)? = null,
    content: @Composable ReEndFormScope.() -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val controller = remember(state, coroutineScope) {
        ReEndFormController(state, coroutineScope)
    }
    controller.fields = fields
    controller.enabled = enabled
    controller.validate = validate
    controller.onValidationFailed = onValidationFailed
    controller.onSubmit = onSubmit

    val formScope = remember(controller, enabled) {
        ReEndFormScope(state, controller, enabled)
    }
    val currentOnAutosave by rememberUpdatedState(onAutosave)
    val currentOnAutosaveError by rememberUpdatedState(onAutosaveError)

    // Autosave con debounce: `collectLatest` cancela el guardado anterior cuando
    // llega un valor nuevo antes de que expire el delay.
    LaunchedEffect(state, onAutosave != null, autosaveDelayMillis, enabled) {
        if (currentOnAutosave == null || !enabled || autosaveDelayMillis < 0) return@LaunchedEffect
        snapshotFlow { state.values.toMap() }
            .drop(1)
            .collectLatest { values ->
                if (autosaveDelayMillis > 0) delay(autosaveDelayMillis)
                try {
                    currentOnAutosave?.invoke(values)
                    state.markSaved()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    currentOnAutosaveError?.invoke(error)
                }
            }
    }

    val controlsEnabled = enabled && !state.submitState.isSubmitting
    val errorMessage = state.submitState.errorMessage

    CompositionLocalProvider(
        LocalReEndFormEnabled provides controlsEnabled,
    ) {
        Column(
            modifier = modifier.onKeyEvent { event ->
                if (!submitOnEnter || event.type != KeyEventType.KeyDown) {
                    false
                } else if (
                    (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                    !event.isShiftPressed
                ) {
                    controller.submit()
                } else {
                    false
                }
            },
            verticalArrangement = Arrangement.spacedBy(ReEndSpace.s4),
        ) {
            formScope.content()

            if (showFormError && errorMessage != null) {
                if (formError != null) {
                    formError(errorMessage)
                } else {
                    ReEndHelperText(
                        text = errorMessage,
                        state = ReEndHelperTextState.Error,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Assertive
                        },
                    )
                }
            }
        }
    }
}
