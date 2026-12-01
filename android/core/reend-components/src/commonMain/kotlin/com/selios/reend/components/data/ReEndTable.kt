package com.selios.reend.components.data

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndCollectionAxis
import com.selios.reend.components.core.ReEndSlotTextStyle
import com.selios.reend.components.core.reEndCollection
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndEasing
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Dirección de ordenación de una columna (`asc`/`desc`/`null` de React). */
enum class ReEndSortDirection { None, Ascending, Descending }

/** Glifo que indica la dirección de ordenación (▲/▼/▲▼). */
val ReEndSortDirection.indicator: String
    get() = when (this) {
        ReEndSortDirection.Ascending -> "\u25B2"
        ReEndSortDirection.Descending -> "\u25BC"
        ReEndSortDirection.None -> "\u25B2\u25BC"
    }

/**
 * Ancho total del lienzo de la tabla.
 *
 * La web usa `w-full` + `overflow-x-auto` + `table-layout:auto`: la tabla ocupa
 * al menos el ancho visible y crece si las columnas no caben. En Compose no se
 * pueden medir todas las filas de un `LazyListScope`, así que el mínimo se
 * declara con [columnWidths] (anchos en orden). Sin anchos declarados se
 * conserva el reparto por pesos y no hay desplazamiento horizontal.
 */
internal fun resolveReEndTableWidth(
    viewportWidth: Dp,
    columnWidths: List<Dp>,
): Dp {
    if (columnWidths.isEmpty()) return viewportWidth
    var declared = 0.dp
    columnWidths.forEach { width ->
        if (width > 0.dp) declared += width
    }
    return if (declared > viewportWidth) declared else viewportWidth
}

/** `colSpan` normalizado: un `td` nunca abarca menos de una columna. */
internal fun normalizeReEndColSpan(colSpan: Int?): Int? = colSpan?.coerceAtLeast(1)

/**
 * Peso de una celda que abarca [colSpan] columnas de peso uniforme.
 *
 * El layout de [ReEndTable] es un `Row` de pesos o anchos fijos, no una tabla HTML
 * con columnas independientes. Por eso el `colSpan` visual multiplica el peso/ancho
 * de una sola columna: con columnas de peso 1, `colSpan = 2` ocupa el doble. Si las
 * columnas abarcadas tienen pesos distintos, pasa el peso ya sumado y deja
 * `colSpan = 1` (variante documentada en [ReEndTableCell]).
 */
internal fun reEndTableCellSpanWeight(weight: Float, colSpan: Int): Float =
    weight * (normalizeReEndColSpan(colSpan) ?: 1)

/**
 * Ancho de una celda que abarca [colSpan] columnas de ancho uniforme.
 *
 * @see reEndTableCellSpanWeight para la variante con pesos.
 */
internal fun reEndTableCellSpanWidth(width: Dp, colSpan: Int): Dp =
    width * (normalizeReEndColSpan(colSpan) ?: 1)

/** Semántica no visual para transportar el `colSpan` aproximado de [ReEndTableEmpty]. */
internal val ReEndTableColSpanKey = SemanticsPropertyKey<Int>("ReEndTableColSpan")
private var SemanticsPropertyReceiver.reEndTableColSpan by ReEndTableColSpanKey

/**
 * Tabla ReEnd — portada de `Table`. Cabecera sticky, filas striped y columnas
 * ordenables. Las columnas se alinean por peso (`Modifier.weight`) o por
 * `width` entre la cabecera y las filas.
 *
 * La tabla se pinta sobre un lienzo de [resolveReEndTableWidth]; cuando los
 * anchos declarados superan el ancho visible aparece un scroll horizontal real
 * compartido por cabecera, cuerpo, pie y leyenda.
 *
 * Las celdas aceptan `colSpan` visual en [ReEndTableCell] (multiplica el peso o el
 * ancho de una columna). El layout sigue siendo un `Row`, así que para columnas no
 * uniformes se documenta la variante de sumar pesos/anchos.
 *
 * @param header fila de cabecera compuesta por [ReEndTableHead] (opcional, sticky).
 * @param footer contenido opcional de pie de tabla; se pinta dentro del ancho de
 *   la tabla (normalmente un [ReEndTableFooter]).
 * @param caption contenido opcional de leyenda, debajo del pie (normalmente un
 *   [ReEndTableCaption]).
 * @param captionAtBottom posición de la leyenda: `true` (por defecto) reproduce
 *   `caption-bottom` de la web; `false` la coloca sobre la cabecera.
 * @param columnWidths anchos declarados por columna, en orden. El total se usa
 *   como mínimo del lienzo para habilitar el scroll horizontal. Para que las
 *   celdas respeten exactamente la columna, pasa también `width` a
 *   [ReEndTableHead]/[ReEndTableCell].
 * @param horizontalScrollEnabled permite desactivar el desplazamiento (útil en
 *   layouts donde el ancestro ya lo gestiona).
 * @param scrollState estado del scroll horizontal, para controlarlo desde fuera.
 * @param content filas del cuerpo vía [ReEndTableRow] (usa `items`/`itemsIndexed`).
 */
@Composable
fun ReEndTable(
    modifier: Modifier = Modifier,
    header: (@Composable RowScope.() -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    caption: (@Composable () -> Unit)? = null,
    captionAtBottom: Boolean = true,
    columnWidths: List<Dp> = emptyList(),
    horizontalScrollEnabled: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
    content: LazyListScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val headerContent = header
    val footerContent = footer
    val captionContent = caption
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tableWidth = resolveReEndTableWidth(maxWidth, columnWidths)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (horizontalScrollEnabled) {
                        Modifier.horizontalScroll(scrollState)
                    } else {
                        Modifier
                    },
                ),
        ) {
            // Un único Column de ancho fijo mantiene alineadas cabecera, filas,
            // pie y leyenda dentro del mismo lienzo desplazable.
            Column(modifier = Modifier.width(tableWidth)) {
                if (!captionAtBottom && captionContent != null) captionContent()
                if (headerContent != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface0)
                            .drawBehind {
                                val stroke = 1.dp.toPx()
                                drawLine(
                                    color = colors.border,
                                    start = Offset(0f, size.height - stroke),
                                    end = Offset(size.width, size.height - stroke),
                                    strokeWidth = stroke,
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        headerContent()
                    }
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    content()
                }
                if (footerContent != null) footerContent()
                if (captionAtBottom && captionContent != null) captionContent()
            }
        }
    }
}

/**
 * Celda de cabecera (`th`). Opcionalmente ordenable con anuncio accesible del
 * estado de ordenación.
 *
 * @param weight reparto del ancho restante cuando no se fija [width].
 * @param uppercase replica `text-transform: uppercase` de la web; el slot debe usar
 *   `ReEndSlotText` para transformar su texto.
 * @param textStyle mezcla el estilo heredado por el slot (Orbitron 11/16.5 por defecto).
 * @param width ancho exacto de la columna; debe coincidir con [ReEndTableCell]
 *   y con `ReEndTable(columnWidths = …)` para que el scroll horizontal cubra
 *   exactamente la tabla.
 */
@Composable
fun RowScope.ReEndTableHead(
    modifier: Modifier = Modifier,
    sortable: Boolean = false,
    sortDirection: ReEndSortDirection = ReEndSortDirection.None,
    onSort: (() -> Unit)? = null,
    weight: Float = 1f,
    uppercase: Boolean = true,
    textStyle: TextStyle? = null,
    width: Dp? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val onClickAction = if (sortable) onSort else null

    // `transition-colors` (150ms) en el label al hacer hover; reduced-motion ⇒ 0.
    val labelColor by animateColorAsState(
        targetValue = if (sortable && hovered) colors.foreground else colors.mutedForeground,
        animationSpec = reEndTween(ReEndDuration.fast, easing = ReEndEasing.default),
        label = "tableHeadLabel",
    )
    val arrowColor = if (sortDirection == ReEndSortDirection.None) {
        colors.mutedForeground.copy(alpha = 0.5f)
    } else {
        colors.primary
    }

    Row(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.weight(weight))
            .background(colors.surface0)
            .then(
                if (onClickAction != null) {
                    Modifier
                        .reEndFocusVisible(
                            interactionSource = interaction,
                            shape = RoundedCornerShape(0.dp),
                            color = colors.primary,
                            inset = true,
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onClickAction,
                        )
                        .semantics {
                            role = Role.Button
                            stateDescription = when (sortDirection) {
                                ReEndSortDirection.Ascending -> "Sorted ascending"
                                ReEndSortDirection.Descending -> "Sorted descending"
                                ReEndSortDirection.None -> "Sortable"
                            }
                        }
                } else Modifier,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ReEndSlotTextStyle(
            baseStyle = TextStyle(
                fontFamily = Orbitron,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                // `text-[11px]` hereda 1.5 de Tailwind (16.5px): py-3 ⇒ 40.5px.
                lineHeight = 16.5.sp,
                letterSpacing = 0.12.em,
                color = labelColor,
            ),
            textStyle = textStyle,
            uppercase = uppercase,
        ) {
            content()
            if (sortable) {
                Text(
                    text = sortDirection.indicator,
                    style = TextStyle(fontSize = 9.sp, lineHeight = 9.sp, color = arrowColor),
                    modifier = Modifier.semantics { hideFromAccessibility() },
                )
            }
        }
    }
}

/**
 * Fila de tabla (`tr`). Fila striped (par) con `even`, resaltado de selección
 * con `selected` y hover con color primario al 3%.
 *
 * @param index/count posición 0-based y total de filas para “fila X de N”. Ambos
 *   deben pasarse para publicar la semántica de colección.
 * @param isLast omite el borde inferior (`tbody [&_tr:last-child]:border-0`).
 */
@Composable
fun ReEndTableRow(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    even: Boolean = false,
    onClick: (() -> Unit)? = null,
    isLast: Boolean = false,
    index: Int? = null,
    count: Int? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val pressed by interaction.collectIsPressedAsState()

    // `transition-colors` 150ms. La web usa una sola `background-color`: hover
    // sustituye a `even` (se genera después en el CSS), y `selected` se mantiene
    // como estado semántico prioritario (la clase plana del TSX pierde frente a
    // `even`/`hover` por orden de Tailwind; se corrige ese bug de cascada).
    // `pressed` es la contraparte táctil del hover (no existe hover en táctil).
    val spec = reEndTween<Color>(ReEndDuration.fast, easing = ReEndEasing.default)
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.primary.copy(alpha = 0.06f)
            pressed -> colors.primary.copy(alpha = 0.05f)
            hovered -> colors.primary.copy(alpha = 0.03f)
            even -> colors.foreground.copy(alpha = 0.015f)
            else -> Color.Transparent
        },
        animationSpec = spec,
        label = "tableRowBackground",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .then(
                if (isLast) {
                    Modifier
                } else {
                    Modifier.drawBehind {
                        val stroke = 1.dp.toPx()
                        // `border-border/50`: el token `--border` ya incluye alfa
                        // (0.06 dark / 0.10 light). Tailwind genera
                        // `hsl(var(--border) / 0.5)` (valor CSS inválido), así que
                        // se implementa la intención: 50 % del alfa del token.
                        drawLine(
                            color = colors.border.copy(alpha = colors.border.alpha * 0.5f),
                            start = Offset(0f, size.height - stroke),
                            end = Offset(size.width, size.height - stroke),
                            strokeWidth = stroke,
                        )
                    }
                },
            )
            .then(if (selected) Modifier.semantics { this.selected = true } else Modifier)
            .then(
                if (index != null && count != null) {
                    Modifier.reEndCollection(
                        index = index,
                        count = count,
                        axis = ReEndCollectionAxis.Vertical,
                        selected = selected,
                    )
                } else {
                    Modifier
                },
            )
            .then(
                if (onClick != null) {
                    Modifier
                        .reEndFocusVisible(
                            interactionSource = interaction,
                            color = colors.primary,
                            inset = true,
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = onClick,
                        )
                } else {
                    Modifier.hoverable(interactionSource = interaction)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

/**
 * Celda de cuerpo (`td`). Se alinea con la cabecera por peso o por [width].
 *
 * @param weight reparto del ancho restante cuando no se fija [width].
 * @param width ancho exacto de la columna; debe coincidir con [ReEndTableHead].
 * @param colSpan número de columnas que ocupa visualmente (equivale a `colSpan`
 *   de la web, p. ej. el pie de `DataDisplaySection` con `colSpan = 2`). El layout
 *   de ReEnd es un `Row`, no una tabla HTML: el ancho se calcula multiplicando el
 *   peso o el ancho **de una columna**. Funciona de forma exacta con columnas de
 *   igual peso/ancho. Si las columnas abarcadas difieren, pasa como [weight] la suma
 *   de sus pesos o como [width] la suma de sus anchos y deja `colSpan = 1`.
 *   Los valores menores que 1 se normalizan a 1, así que el valor por defecto no
 *   cambia el layout existente.
 */
@Composable
fun RowScope.ReEndTableCell(
    modifier: Modifier = Modifier,
    weight: Float = 1f,
    width: Dp? = null,
    colSpan: Int = 1,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val span = normalizeReEndColSpan(colSpan) ?: 1
    Box(
        modifier = modifier
            .then(
                if (width != null) {
                    Modifier.width(reEndTableCellSpanWidth(width, span))
                } else {
                    Modifier.weight(reEndTableCellSpanWeight(weight, span))
                },
            )
            .then(
                if (span > 1) {
                    Modifier.semantics { reEndTableColSpan = span }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        ProvideTextStyle(
            TextStyle(
                fontFamily = Inter,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.foreground,
            ),
        ) {
            content()
        }
    }
}

/**
 * Fila de estado vacío (equivalente a `TableEmpty`).
 *
 * `colSpan` se aproxima a nivel semántico: Compose no tiene tablas HTML, así que
 * la fila siempre ocupa el ancho completo del lienzo de la tabla. El valor se
 * normaliza y se expone en [ReEndTableColSpanKey] para herramientas que
 * inspeccionan semántica.
 */
@Composable
fun ReEndTableEmpty(
    modifier: Modifier = Modifier,
    colSpan: Int? = null,
    content: (@Composable () -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val normalizedSpan = normalizeReEndColSpan(colSpan)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (normalizedSpan != null) {
                    Modifier.semantics { reEndTableColSpan = normalizedSpan }
                } else {
                    Modifier
                },
            )
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // `text-2xl` = 24px con line-height 2rem (32px).
        Text(
            "◇",
            fontSize = 24.sp,
            lineHeight = 32.sp,
            color = colors.mutedForeground.copy(alpha = 0.3f),
        )
        ProvideTextStyle(
            TextStyle(
                fontFamily = Orbitron,
                fontSize = 11.sp,
                lineHeight = 16.5.sp,
                letterSpacing = 0.05.em,
                color = colors.mutedForeground,
            ),
        ) {
            if (content != null) content() else Text("NO DATA AVAILABLE")
        }
    }
}

/**
 * Pie de tabla (`tfoot`): borde superior, fondo `surface-0` y overline Orbitron
 * 11px/0.08em en mayúsculas.
 *
 * @param uppercase replica `text-transform: uppercase`; usa `ReEndSlotText` en el slot.
 * @param textStyle mezcla el estilo heredado por el slot.
 */
@Composable
fun ReEndTableFooter(
    modifier: Modifier = Modifier,
    uppercase: Boolean = true,
    textStyle: TextStyle? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface0)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawLine(
                    color = colors.border,
                    start = Offset(0f, stroke / 2f),
                    end = Offset(size.width, stroke / 2f),
                    strokeWidth = stroke,
                )
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReEndSlotTextStyle(
            baseStyle = TextStyle(
                fontFamily = Orbitron,
                fontSize = 11.sp,
                lineHeight = 16.5.sp,
                letterSpacing = 0.08.em,
                color = colors.mutedForeground,
            ),
            textStyle = textStyle,
            uppercase = uppercase,
        ) {
            content()
        }
    }
}

/** Leyenda de tabla (`caption`): `mt-4`, Orbitron 11px/0.08em en mayúsculas. */
@Composable
fun ReEndTableCaption(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
) {
    val colors = ReEndTheme.colors
    Text(
        text = text.uppercase(),
        style = TextStyle(
            fontFamily = Orbitron,
            fontSize = 11.sp,
            lineHeight = 16.5.sp,
            letterSpacing = 0.08.em,
            color = colors.mutedForeground,
        ),
        // `<caption>` se centra por el estilo de usuario del navegador; el TSX
        // no añade `text-left`, así que no se debe alinear a la izquierda.
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        softWrap = softWrap,
        modifier = modifier.fillMaxWidth().padding(top = 16.dp),
    )
}

/**
 * Variante con slot de [content] para el `children` arbitrario de `TableCaption`.
 */
@Composable
fun ReEndTableCaption(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        ProvideTextStyle(
            TextStyle(
                fontFamily = Orbitron,
                fontSize = 11.sp,
                lineHeight = 16.5.sp,
                letterSpacing = 0.08.em,
                color = colors.mutedForeground,
            ),
        ) {
            content()
        }
    }
}
