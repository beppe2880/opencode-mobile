package com.selios.reend.components.inputs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Tamaño del trigger del date picker (equivale a `size` en React). */
enum class ReEndDatePickerSize { Sm, Md, Lg }

private data class PickerMetrics(val height: Dp, val fontSize: TextUnit, val horizontalPadding: Dp)

private fun pickerMetrics(size: ReEndDatePickerSize): PickerMetrics = when (size) {
    ReEndDatePickerSize.Sm -> PickerMetrics(32.dp, 12.sp, 12.dp)
    ReEndDatePickerSize.Md -> PickerMetrics(40.dp, 14.sp, 12.dp)
    ReEndDatePickerSize.Lg -> PickerMetrics(48.dp, 16.sp, 16.dp)
}

private val ISO_DATE_REGEX = Regex("""\d{4}-\d{2}-\d{2}""")

/** Minimal year/month value object (java.time.YearMonth is JVM-only). */
internal data class YearMonth(val year: Int, val month: Int) {
    companion object {
        fun from(date: LocalDate): YearMonth = YearMonth(date.year, date.monthNumber)
    }

    fun atDay(day: Int): LocalDate = LocalDate(year, month, day)

    fun plusMonths(count: Int): YearMonth {
        val total = year * 12 + (month - 1) + count
        return YearMonth(total / 12, total % 12 + 1)
    }

    fun minusMonths(count: Int): YearMonth = plusMonths(-count)
    fun plusYears(count: Int): YearMonth = YearMonth(year + count, month)
    fun minusYears(count: Int): YearMonth = plusYears(-count)
}

private val MONTH_NAMES = arrayOf(
    "JANUARY", "FEBRUARY", "MARCH", "APRIL", "MAY", "JUNE",
    "JULY", "AUGUST", "SEPTEMBER", "OCTOBER", "NOVEMBER", "DECEMBER",
)
private val DAY_HEADERS = arrayOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")

/** Interpreta `"yyyy-MM-dd"`; devuelve `null` si no es una fecha ISO válida. */
internal fun parseReEndIsoDate(value: String): LocalDate? =
    if (value.matches(ISO_DATE_REGEX)) runCatching { LocalDate.parse(value) }.getOrNull() else null

/** Serializa a `"yyyy-MM-dd"` (mismo formato que el `value` de React). */
internal fun toReEndIso(date: LocalDate): String = date.toString()

/** Formatea para el trigger: `"yyyy.MM.dd"`. */
internal fun formatReEndDisplay(date: LocalDate): String =
    "${date.year.toString().padStart(4, '0')}.${date.monthNumber.toString().padStart(2, '0')}.${date.dayOfMonth.toString().padStart(2, '0')}"

/**
 * Construye la rejilla de 42 celdas (6 filas × 7 columnas) de un mes,
 * comenzando en lunes, incluyendo días de los meses adyacentes.
 */
internal fun buildCalendarGrid(yearMonth: YearMonth): List<LocalDate> {
    val first = yearMonth.atDay(1)
    // Lunes = 0 … Domingo = 6 (equivale a `(getDay() + 6) % 7` de JS).
    val startOffset = first.dayOfWeek.ordinal
    return (0 until 42).map { i -> first.plus(i - startOffset, DateTimeUnit.DAY) }
}

/** Diamante verdadero (`clip-path: polygon(50% 0%, 100% 50%, 50% 100%, 0% 50%)`). */
private class DiamondShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w / 2f, 0f)
            lineTo(w, h / 2f)
            lineTo(w / 2f, h)
            lineTo(0f, h / 2f)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Date picker ReEnd — portado de `DatePicker`. Calendario con el día seleccionado
 * dibujado en un diamante, navegación de mes/año y acciones TODAY / CLEAR.
 *
 * El valor se expresa en ISO `"yyyy-MM-dd"` (vacío para limpiar).
 */
@Composable
fun ReEndDatePicker(
    value: String? = null,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "YYYY.MM.DD",
    size: ReEndDatePickerSize = ReEndDatePickerSize.Md,
    label: String? = null,
    isError: Boolean = false,
    errorText: String? = null,
    minDate: LocalDate? = null,
    maxDate: LocalDate? = null,
    enabled: Boolean = true,
    focusFlash: Boolean = true,
) {
    val colors = ReEndTheme.colors
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val selectedDate = value?.let { parseReEndIsoDate(it) }

    var open by remember { mutableStateOf(false) }
    var viewYearMonth by remember { mutableStateOf(YearMonth.from(selectedDate ?: today)) }
    var focused by remember { mutableStateOf(false) }
    val flash = if (focusFlash) {
        rememberReEndFieldFlash(
            focused = focused && enabled,
            expanded = open && enabled,
        )
    } else {
        null
    }

    // Mantiene la vista sincronizada con el valor controlado.
    LaunchedEffect(value) {
        val parsed = value?.let { parseReEndIsoDate(it) }
        if (parsed != null) viewYearMonth = YearMonth.from(parsed)
    }

    fun isDisabledDate(date: LocalDate): Boolean =
        (minDate != null && date < minDate) || (maxDate != null && date > maxDate)

    fun select(date: LocalDate) {
        if (isDisabledDate(date)) return
        onChange(toReEndIso(date))
        open = false
    }

    val m = pickerMetrics(size)
    val displayValue = selectedDate?.let { formatReEndDisplay(it) }

    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label.uppercase(),
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 11.sp,
                    letterSpacing = 0.05.em,
                    color = colors.mutedForeground,
                ),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
        }

        Box {
            val triggerShape = RoundedCornerShape(0.dp)
            val triggerBorder by animateColorAsState(
                targetValue = when {
                    isError -> colors.destructive
                    focused || open -> colors.primary
                    else -> colors.border
                },
                animationSpec = reEndTween(150),
                label = "datePickerBorder",
            )
            val ringColor = when {
                isError -> colors.destructive.copy(alpha = 0.1f)
                focused || open -> colors.primary.copy(alpha = 0.1f)
                else -> null
            }
            val staticRing = if (enabled) ringColor else null
            val flashColor = if (flash != null) {
                colors.white.copy(
                    alpha = reEndFieldFlashAlpha(
                        peakAlpha = ReEndFieldFlashPeakAlpha,
                        flash = flash.alpha,
                    ),
                )
            } else {
                Color.Transparent
            }
            val ringModifier = if (flash != null) {
                Modifier.reEndFieldRings(
                    shape = triggerShape,
                    flashColor = flashColor,
                    flashProgress = flash.progress,
                    staticColor = staticRing,
                    inside = true,
                )
            } else if (staticRing != null) {
                Modifier.reEndFieldRing(triggerShape, staticRing, progress = 1f, inside = true)
            } else {
                Modifier
            }

            // ── Trigger ─────────────────────────────────────────────────────
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(m.height)
                    .then(ringModifier)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics {
                        role = Role.Button
                        stateDescription = if (open) "Expanded" else "Collapsed"
                        if (!enabled) disabled()
                    }
                    .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
                    .then(
                        if (enabled) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { open = !open },
                            )
                        } else {
                            Modifier
                        },
                    )
                    .border(
                        width = 1.dp,
                        color = triggerBorder,
                        shape = triggerShape,
                    )
                    .background(Color.Transparent)
                    .padding(horizontal = m.horizontalPadding),
            ) {
                Text(
                    text = displayValue ?: placeholder,
                    color = if (displayValue != null) colors.foreground else colors.mutedForeground,
                    style = TextStyle(
                        fontFamily = Orbitron,
                        // El span del TSX fuerza `text-sm` en todos los tamaños.
                        fontSize = 14.sp,
                        letterSpacing = 0.05.em,
                    ),
                )
                Text(
                    text = "◆",
                    color = colors.primary.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                )
            }

            // ── Panel del calendario ────────────────────────────────────────
            DropdownMenu(
                expanded = open,
                onDismissRequest = { open = false },
                offset = DpOffset(0.dp, 6.dp),
                shape = RoundedCornerShape(0.dp),
                containerColor = colors.surface2,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            ) {
                CalendarPanel(
                    yearMonth = viewYearMonth,
                    selectedDate = selectedDate,
                    today = today,
                    minDate = minDate,
                    maxDate = maxDate,
                    isDisabledDate = ::isDisabledDate,
                    onPrevYear = { viewYearMonth = viewYearMonth.minusYears(1) },
                    onPrevMonth = { viewYearMonth = viewYearMonth.minusMonths(1) },
                    onNextMonth = { viewYearMonth = viewYearMonth.plusMonths(1) },
                    onNextYear = { viewYearMonth = viewYearMonth.plusYears(1) },
                    onSelectDay = ::select,
                    onToday = { select(today) },
                    onClear = {
                        // `handleClear` del TSX limpia el valor sin cerrar el popover.
                        onChange("")
                    },
                )
            }
        }

        if (isError && errorText != null) {
            Text(
                text = errorText,
                color = colors.destructive,
                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                modifier = Modifier.padding(top = ReEndSpace.s1),
            )
        }
    }
}

@Composable
private fun CalendarPanel(
    yearMonth: YearMonth,
    selectedDate: LocalDate?,
    today: LocalDate,
    minDate: LocalDate?,
    maxDate: LocalDate?,
    isDisabledDate: (LocalDate) -> Boolean,
    onPrevYear: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onNextYear: () -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    onToday: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val grid = buildCalendarGrid(yearMonth)

    Column(
        modifier = Modifier
            .width(320.dp)
            .padding(ReEndSpace.s4),
    ) {
        // ── Navegación de mes/año ──
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = ReEndSpace.s4),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                NavButton(glyph = "◂◂", contentDescription = "Previous year", fontSize = 12.sp, onClick = onPrevYear)
                NavButton(glyph = "◂", contentDescription = "Previous month", fontSize = 16.sp, onClick = onPrevMonth)
            }
            Text(
                text = "${MONTH_NAMES[yearMonth.month - 1]} ${yearMonth.year}",
                style = TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.08.em,
                    color = colors.foreground,
                ),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                NavButton(glyph = "▸", contentDescription = "Next month", fontSize = 16.sp, onClick = onNextMonth)
                NavButton(glyph = "▸▸", contentDescription = "Next year", fontSize = 12.sp, onClick = onNextYear)
            }
        }

        // ── Cabeceras de día ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
        ) {
            DAY_HEADERS.forEach { header ->
                Box(
                    modifier = Modifier.weight(1f).height(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = header,
                        style = TextStyle(
                            fontFamily = Orbitron,
                            fontSize = 10.sp,
                            letterSpacing = 0.1.em,
                            color = colors.mutedForeground,
                        ),
                    )
                }
            }
        }

        // ── Celdas de día ──
        grid.chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    DayCell(
                        date = date,
                        inMonth = date.monthNumber == yearMonth.month,
                        isSelected = selectedDate != null && date == selectedDate,
                        isToday = date == today,
                        enabled = !isDisabledDate(date),
                        onClick = { onSelectDay(date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // ── Footer: TODAY / CLEAR ──
        Column {
            // `mt-3` antes del borde superior (`border-t`).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ReEndSpace.s3),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.border),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ReEndSpace.s3),
            ) {
                FooterButton(
                    label = "[TODAY]",
                    enabled = !isDisabledDate(today),
                    color = colors.primary,
                    hoverColor = colors.primary.copy(alpha = 0.7f),
                    onClick = onToday,
                )
                FooterButton(
                    label = "[CLEAR]",
                    enabled = true,
                    color = colors.mutedForeground,
                    hoverColor = colors.foreground,
                    onClick = onClear,
                )
            }
        }
    }
}

@Composable
private fun NavButton(
    glyph: String,
    contentDescription: String,
    fontSize: TextUnit,
    onClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val color by androidx.compose.animation.animateColorAsState(
        targetValue = if (hovered) colors.primary else colors.mutedForeground,
        animationSpec = reEndTween(150),
        label = "dateNavColor",
    )
    Box(
        modifier = Modifier
            .size(28.dp, 32.dp)
            .semantics { role = Role.Button; this.contentDescription = contentDescription }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            color = color,
            fontSize = fontSize,
            fontFamily = Inter,
        )
    }
}

@Composable
private fun FooterButton(
    label: String,
    enabled: Boolean,
    color: Color,
    hoverColor: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetColor = when {
        !enabled -> ReEndTheme.colors.mutedForeground
        hovered -> hoverColor
        else -> color
    }
    // `transition-colors`.
    val resolvedColor by androidx.compose.animation.animateColorAsState(
        targetColor,
        reEndTween(150),
        label = "dateFooterColor",
    )
    Box(
        modifier = Modifier
            .height(48.dp)
            .semantics { role = Role.Button; if (!enabled) disabled() }
            .then(
                if (enabled) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = ReEndSpace.s2),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                fontFamily = Orbitron,
                fontSize = 11.sp,
                letterSpacing = 0.05.em,
                color = resolvedColor,
            ),
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val targetTextColor = when {
        isSelected -> colors.primaryForeground
        !inMonth -> colors.mutedForeground.copy(alpha = 0.3f)
        !enabled -> colors.mutedForeground.copy(alpha = 0.3f)
        hovered -> colors.primary // hover:text-primary
        else -> colors.foreground.copy(alpha = 0.8f)
    }
    // `transition-all duration-150`.
    val textColor by androidx.compose.animation.animateColorAsState(
        targetTextColor,
        reEndTween(150),
        label = "dateDayText",
    )

    Box(
        modifier = modifier.height(36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .semantics {
                    role = Role.Button
                    this.selected = isSelected
                    if (!enabled) disabled()
                    this.contentDescription = date.toString()
                }
                .then(
                    if (enabled) {
                        Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .then(
                    when {
                        // El diamante recorta la celda completa de 36px.
                        isSelected -> Modifier.clip(DiamondShape()).background(colors.primary)
                        isToday -> Modifier.border(1.dp, colors.primary.copy(alpha = 0.4f), RoundedCornerShape(0.dp))
                        else -> Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (hovered && !isSelected && enabled) {
                Box(Modifier.matchParentSize().background(colors.primary.copy(alpha = 0.08f)))
            }
            Text(
                text = date.dayOfMonth.toString(),
                color = textColor,
                fontSize = 12.sp,
                fontFamily = Orbitron,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}
