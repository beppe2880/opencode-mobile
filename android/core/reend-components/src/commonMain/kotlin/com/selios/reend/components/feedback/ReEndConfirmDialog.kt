package com.selios.reend.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndColors
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

/** Severidad visual y semántica de [ReEndConfirmDialog]. */
enum class ReEndConfirmDialogSeverity { Default, Danger, Warning }

/** Destino del foco inicial de [ReEndConfirmDialog]. */
internal enum class ReEndConfirmFocusTarget { Confirm, Cancel }

/**
 * Variante del botón de confirmación: `Danger` para acciones destructivas y
 * `Primary` para el resto. La severidad `Warning` no cambia el color del botón
 * (el acento naranja se aplica al encabezado), salvo que sea destructiva.
 */
internal fun reEndConfirmButtonVariant(
    severity: ReEndConfirmDialogSeverity,
    destructive: Boolean,
): ReEndButtonVariant = if (destructive || severity == ReEndConfirmDialogSeverity.Danger) {
    ReEndButtonVariant.Danger
} else {
    ReEndButtonVariant.Primary
}

/** Acento del encabezado: primario, rojo destructivo o naranja de advertencia. */
internal fun reEndConfirmSeverityColor(
    colors: ReEndColors,
    severity: ReEndConfirmDialogSeverity,
): Color = when (severity) {
    ReEndConfirmDialogSeverity.Default -> colors.primary
    ReEndConfirmDialogSeverity.Danger -> colors.destructive
    ReEndConfirmDialogSeverity.Warning -> colors.orange
}

/**
 * Foco inicial seguro:
 * - sin cancelar ⇒ confirmar;
 * - confirmar deshabilitado ⇒ cancelar;
 * - acción destructiva ⇒ cancelar por defecto;
 * - el resto ⇒ confirmar.
 *
 * [initialFocusOnCancel] permite forzar la elección (`true`/`false`).
 */
internal fun reEndConfirmFocusTarget(
    destructive: Boolean,
    initialFocusOnCancel: Boolean?,
    hasCancel: Boolean,
    confirmEnabled: Boolean,
): ReEndConfirmFocusTarget = when {
    !hasCancel -> ReEndConfirmFocusTarget.Confirm
    !confirmEnabled -> ReEndConfirmFocusTarget.Cancel
    initialFocusOnCancel != null ->
        if (initialFocusOnCancel) ReEndConfirmFocusTarget.Cancel else ReEndConfirmFocusTarget.Confirm
    destructive -> ReEndConfirmFocusTarget.Cancel
    else -> ReEndConfirmFocusTarget.Confirm
}

/** Texto de estado que anuncia una acción destructiva; `null` si no lo es. */
internal fun reEndConfirmStateDescription(destructive: Boolean): String? =
    if (destructive) "Destructive action" else null

/**
 * Diálogo de confirmación reutilizable sobre [ReEndDialog].
 *
 * Aporta:
 * - severidad visual `Default`/`Danger`/`Warning` (acento de 3 dp en el título);
 * - mensaje, cancelar y confirmar con etiquetas configurables;
 * - semántica destructiva: variante `Danger`, `stateDescription` “Destructive
 *   action” y foco inicial en cancelar;
 * - foco explícito al botón seguro tras abrir, compatible con teclado/TalkBack.
 *
 * El host controla el ciclo de vida con [open]; el diálogo no se cierra solo al
 * confirmar para permitir estados de carga o errores del servidor.
 *
 * ```kotlin
 * ReEndConfirmDialog(
 *     open = showDelete,
 *     title = "DELETE FILE",
 *     message = "This action cannot be undone.",
 *     severity = ReEndConfirmDialogSeverity.Danger,
 *     confirmLabel = "DELETE",
 *     onConfirm = { delete() },
 *     onDismiss = { showDelete = false },
 * )
 * ```
 *
 * @param open visibilidad controlada.
 * @param title título (se pinta en mayúsculas como heading).
 * @param message cuerpo; puede ir vacío si [content] aporta el contenido.
 * @param onConfirm acción de confirmación.
 * @param onDismiss cierre por scrim/back o botón cancelar (si [onCancel] es `null`).
 * @param modifier modifier del panel.
 * @param severity severidad visual y semántica.
 * @param confirmLabel etiqueta del botón de confirmación.
 * @param cancelLabel etiqueta del botón de cancelar.
 * @param destructive fuerza la semántica destructiva; por defecto solo `Danger`.
 * @param showCancel muestra el botón cancelar. Con `false`, el foco va a confirmar.
 * @param confirmEnabled deshabilita confirmar (p. ej. mientras valida).
 * @param loading muestra el estado de carga del botón y bloquea confirmar.
 * @param initialFocusOnCancel fuerza el foco inicial; `null` aplica la regla segura.
 * @param dismissOnBackPress permite cerrar con atrás.
 * @param dismissOnClickOutside permite cerrar al pulsar el scrim; por defecto se
 *   desactiva en acciones destructivas.
 * @param onCancel acción específica de cancelar; si es `null` usa [onDismiss].
 * @param inAppOverlay renderiza el diálogo en línea para permitir backdrop blur
 *   con `ReEndOverlayHost` (ver [ReEndDialog]).
 * @param content contenido adicional bajo el mensaje.
 */
@Composable
fun ReEndConfirmDialog(
    open: Boolean,
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    severity: ReEndConfirmDialogSeverity = ReEndConfirmDialogSeverity.Default,
    confirmLabel: String = "CONFIRM",
    cancelLabel: String = "CANCEL",
    destructive: Boolean = severity == ReEndConfirmDialogSeverity.Danger,
    showCancel: Boolean = true,
    confirmEnabled: Boolean = true,
    loading: Boolean = false,
    initialFocusOnCancel: Boolean? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = !destructive,
    onCancel: (() -> Unit)? = null,
    inAppOverlay: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    if (!open) return

    val colors = ReEndTheme.colors
    val accent = reEndConfirmSeverityColor(colors, severity)
    val confirmFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val canConfirm = confirmEnabled && !loading
    val focusTarget = reEndConfirmFocusTarget(
        destructive = destructive,
        initialFocusOnCancel = initialFocusOnCancel,
        hasCancel = showCancel,
        confirmEnabled = canConfirm,
    )

    // El foco se pide tras la composición para que los FocusRequester ya estén
    // attached al árbol del diálogo.
    LaunchedEffect(open, focusTarget, showCancel) {
        if (!open) return@LaunchedEffect
        val requester = when (focusTarget) {
            ReEndConfirmFocusTarget.Confirm -> if (canConfirm) confirmFocus else null
            ReEndConfirmFocusTarget.Cancel -> if (showCancel) cancelFocus else null
        }
        requester?.let { runCatching { it.requestFocus() } }
    }

    ReEndDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = null,
        text = message.takeIf { it.isNotBlank() },
        showCloseButton = false,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside,
        header = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
            ) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(accent)
                        .clearAndSetSemantics {},
                )
                Text(
                    text = title.uppercase(),
                    fontFamily = Orbitron,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    letterSpacing = 0.05.em,
                    color = colors.foreground,
                    modifier = Modifier.semantics { heading() },
                )
            }
        },
        footer = {
            if (showCancel) {
                ReEndButton(
                    onClick = onCancel ?: onDismiss,
                    modifier = Modifier.focusRequester(cancelFocus),
                    variant = ReEndButtonVariant.Secondary,
                    size = ReEndButtonSize.Md,
                ) {
                    Text(cancelLabel.uppercase())
                }
            }
            val stateDescription = reEndConfirmStateDescription(destructive)
            ReEndButton(
                onClick = onConfirm,
                modifier = Modifier
                    .focusRequester(confirmFocus)
                    .then(
                        if (stateDescription != null) {
                            Modifier.semantics { this.stateDescription = stateDescription }
                        } else {
                            Modifier
                        },
                    ),
                variant = reEndConfirmButtonVariant(severity, destructive),
                size = ReEndButtonSize.Md,
                enabled = confirmEnabled,
                loading = loading,
            ) {
                Text(confirmLabel.uppercase())
            }
        },
        inAppOverlay = inAppOverlay,
        content = {
            if (content != null) {
                if (message.isNotBlank()) Spacer(Modifier.height(ReEndSpace.s3))
                content()
            }
        },
    )
}
