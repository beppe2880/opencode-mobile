package com.selios.reend.patterns

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

// ─── Modelo ──────────────────────────────────────────────────────────────────

/**
 * Idioma del selector. [label] es la etiqueta canónica que se muestra (por defecto
 * el código en mayúsculas: `EN`, `ID`); no debe traducirse para mantener consistencia.
 */
@Immutable
data class ReEndLanguage(
    val code: String,
    val label: String = code.uppercase(),
)

/** Dirección de navegación por teclado del selector. */
internal enum class ReEndLanguageDirection { Previous, Next, First, Last }

// ─── Lógica pura (testable) ──────────────────────────────────────────────────

/**
 * Índice destino al navegar con flechas/Home/End. Devuelve `null` si no hay idiomas.
 * Las flechas envuelven en los extremos, como un grupo de radios.
 */
internal fun reEndLanguageNextIndex(
    currentIndex: Int,
    count: Int,
    direction: ReEndLanguageDirection,
): Int? {
    if (count <= 0) return null
    return when (direction) {
        ReEndLanguageDirection.First -> 0
        ReEndLanguageDirection.Last -> count - 1
        ReEndLanguageDirection.Previous -> when {
            currentIndex !in 0 until count -> count - 1
            else -> (currentIndex - 1 + count) % count
        }
        ReEndLanguageDirection.Next -> when {
            currentIndex !in 0 until count -> 0
            else -> (currentIndex + 1) % count
        }
    }
}

/** Etiqueta visible normalizada; nunca queda vacía. */
internal fun reEndLanguageLabel(language: ReEndLanguage): String =
    language.label.ifBlank { language.code }.uppercase()

/** Índice del idioma seleccionado, o `-1` si [selectedCode] no está en la lista. */
internal fun reEndLanguageSelectedIndex(
    languages: List<ReEndLanguage>,
    selectedCode: String,
): Int = languages.indexOfFirst { it.code == selectedCode }

// ─── Componente ──────────────────────────────────────────────────────────────

/**
 * Selector de idioma controlado, portado de `PatternsSection` (`#language-switcher`).
 *
 * El componente no cambia recursos ni navega: solo notifica [onSelect]. El host debe
 * persistir el idioma (por ejemplo `ef-lang` en DataStore/SharedPreferences), aplicar
 * el locale y recrear la actividad solo si es necesario.
 *
 * ## Accesibilidad
 *
 * El grupo usa `selectableGroup`; cada idioma es un `RadioButton` con estado
 * `selected`, foco visible y área táctil de 44 dp. Con teclado, `←`/`→` cambian la
 * selección y `Home`/`End` van al primer/último idioma.
 *
 * ## Estilo
 *
 * Activo: borde y texto `primary` con fondo `primary` al 8 %. Inactivo: `border` y
 * `mutedForeground`; hover con borde `primary` al 40 %. Las transiciones respetan
 * [ReEndTheme.reduceMotion].
 *
 * @param languages idiomas disponibles en orden.
 * @param selectedCode código activo.
 * @param onSelect petición de cambio de idioma.
 * @param label etiqueta del grupo (`LANGUAGE:`).
 * @param showLabel muestra u oculta la etiqueta.
 * @param enabled deshabilita todo el selector.
 */
@Composable
fun ReEndLanguageSwitcher(
    languages: List<ReEndLanguage>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "LANGUAGE:",
    showLabel: Boolean = true,
    enabled: Boolean = true,
) {
    if (languages.isEmpty()) return

    val colors = ReEndTheme.colors
    val selectedIndex = reEndLanguageSelectedIndex(languages, selectedCode)
    val focusRequesters = remember(languages.size) {
        List(languages.size) { FocusRequester() }
    }

    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s2),
    ) {
        if (showLabel && label.isNotBlank()) {
            Text(
                text = label.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.15f.em,
                ),
                color = colors.mutedForeground,
                modifier = Modifier.padding(end = ReEndSpace.s1),
            )
        }

        languages.forEachIndexed { index, language ->
            ReEndLanguageButton(
                language = language,
                selected = index == selectedIndex,
                enabled = enabled,
                focusRequester = focusRequesters[index],
                onClick = { onSelect(language.code) },
                onNavigate = { direction ->
                    val target = reEndLanguageNextIndex(
                        currentIndex = selectedIndex,
                        count = languages.size,
                        direction = direction,
                    ) ?: return@ReEndLanguageButton
                    onSelect(languages[target].code)
                    runCatching { focusRequesters[target].requestFocus() }
                },
            )
        }
    }
}

@Composable
private fun ReEndLanguageButton(
    language: ReEndLanguage,
    selected: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    onNavigate: (ReEndLanguageDirection) -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            colors.primary
        } else if (hovered) {
            colors.primary.copy(alpha = 0.4f)
        } else {
            colors.border
        },
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "languageBorder",
    )
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "languageBackground",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected || hovered) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, ReEndEasing.sharp),
        label = "languageForeground",
    )

    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .focusRequester(focusRequester)
            .reEndFocusVisible(
                interactionSource = interaction,
                enabled = enabled,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp),
                color = colors.primary,
                inset = true,
            )
            .background(background)
            .border(1.dp, borderColor)
            .hoverable(interaction, enabled = enabled)
            .reEndHandCursor()
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .onPreviewKeyEvent { event ->
                if (!enabled || event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                val direction = when (event.key) {
                    Key.DirectionLeft -> ReEndLanguageDirection.Previous
                    Key.DirectionRight -> ReEndLanguageDirection.Next
                    Key.MoveHome -> ReEndLanguageDirection.First
                    Key.MoveEnd -> ReEndLanguageDirection.Last
                    else -> return@onPreviewKeyEvent false
                }
                onNavigate(direction)
                true
            }
            .padding(horizontal = ReEndSpace.s3, vertical = ReEndSpace.s2),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = reEndLanguageLabel(language),
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 0.1f.em,
            ),
            color = foreground,
        )
    }
}
