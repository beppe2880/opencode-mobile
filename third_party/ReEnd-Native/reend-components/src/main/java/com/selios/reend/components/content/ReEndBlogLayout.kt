package com.selios.reend.components.content

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndCard
import com.selios.reend.components.core.reEndCollection
import com.selios.reend.components.core.reEndCollectionContainer
import com.selios.reend.components.core.reEndFocusVisible
import com.selios.reend.components.core.reEndHandCursor
import com.selios.reend.components.core.reEndLinkOnClickLabel
import com.selios.reend.components.core.reEndLinkSemantics
import com.selios.reend.components.icons.ReEndIcons
import com.selios.reend.foundation.theme.Inter
import com.selios.reend.foundation.theme.JetBrainsMono
import com.selios.reend.foundation.theme.Orbitron
import com.selios.reend.foundation.theme.ReEndBreakpoint
import com.selios.reend.foundation.theme.ReEndDuration
import com.selios.reend.foundation.theme.ReEndLayout
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme
import com.selios.reend.foundation.theme.reEndTween

/** Metadatos editoriales de un artículo o card de blog. */
@Immutable
data class ReEndBlogMeta(
    /** Categoría/etiqueta (Orbitron, primary, mayúsculas). */
    val category: String? = null,
    /** Fecha editorial ya formateada (`15.02.2026`). */
    val date: String? = null,
    /** Tiempo de lectura ya formateado (`5 min read`). */
    val readTime: String? = null,
)

/** Entrada de la lista de blog usada por [ReEndBlogList]. */
data class ReEndBlogEntry(
    val title: String,
    val excerpt: String? = null,
    val meta: ReEndBlogMeta = ReEndBlogMeta(),
    val onClick: (() -> Unit)? = null,
)

/** Número de palabras separadas por espacios en blanco. */
internal fun reEndWordCount(text: String): Int {
    var count = 0
    var inWord = false
    text.forEach { character ->
        if (character.isWhitespace()) {
            inWord = false
        } else if (!inWord) {
            count += 1
            inWord = true
        }
    }
    return count
}

/**
 * Tiempo de lectura en minutos, redondeando hacia arriba.
 *
 * La web calcula 200–250 palabras/min; el port usa 220 como valor medio. Un texto
 * vacío devuelve `0` y un [wordsPerMinute] no positivo también.
 */
internal fun reEndReadingTimeMinutes(text: String, wordsPerMinute: Int = 220): Int {
    if (wordsPerMinute <= 0) return 0
    val words = reEndWordCount(text)
    if (words == 0) return 0
    return (words + wordsPerMinute - 1) / wordsPerMinute
}

/** Etiqueta de tiempo de lectura (`5 min read`). */
internal fun reEndReadingTimeLabel(text: String, wordsPerMinute: Int = 220): String =
    "${reEndReadingTimeMinutes(text, wordsPerMinute)} min read"

/** Columnas del grid de blog: una por debajo de 1024 dp, hasta [maxColumns] por encima. */
internal fun reEndBlogColumnCount(width: Dp, maxColumns: Int = 2): Int =
    if (width < ReEndBreakpoint.laptop) 1 else maxColumns.coerceIn(1, 4)

/**
 * Fila de metadatos de blog: `CATEGORÍA ◆ 15.02.2026 ◆ 5 min read`.
 *
 * El orden de lectura es el visual. La fecha llega ya formateada; la capa de
 * contenido/i18n es responsable de generarla (Compose no tiene `<time>`).
 */
@Composable
fun ReEndBlogMetaRow(
    meta: ReEndBlogMeta,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val parts = buildList {
        meta.category?.let { add(ReEndBlogMetaField.Category to it) }
        meta.date?.let { add(ReEndBlogMetaField.Date to it) }
        meta.readTime?.let { add(ReEndBlogMetaField.ReadTime to it) }
    }
    if (parts.isEmpty()) return

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        // §3.3: gap de 12 px entre categoría, fecha y tiempo de lectura.
        horizontalArrangement = Arrangement.spacedBy(ReEndSpace.s3),
    ) {
        parts.forEachIndexed { index, (field, value) ->
            if (index > 0) {
                Text(
                    text = "◆",
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 8.sp,
                        lineHeight = 8.sp,
                        color = colors.primary.copy(alpha = 0.7f),
                    ),
                )
            }
            when (field) {
                ReEndBlogMetaField.Category -> Text(
                    text = value.uppercase(),
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = Orbitron,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        letterSpacing = 0.15.em,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                    ),
                )
                ReEndBlogMetaField.Date -> ReEndBlogMetaText(value, mono = true)
                ReEndBlogMetaField.ReadTime -> ReEndBlogMetaText(value, mono = false)
            }
        }
    }
}

private enum class ReEndBlogMetaField { Category, Date, ReadTime }

@Composable
private fun ReEndBlogMetaText(text: String, mono: Boolean) {
    val colors = ReEndTheme.colors
    Text(
        text = text,
        style = androidx.compose.ui.text.TextStyle(
            fontFamily = if (mono) JetBrainsMono else Inter,
            fontSize = if (mono) 11.sp else 12.sp,
            lineHeight = if (mono) 16.sp else 17.sp,
            color = colors.mutedForeground,
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * Contenedor editorial de blog: centra el contenido en un ancho de lectura y
 * aplica el padding lateral de 24 dp.
 *
 * Úsalo como raíz de un post (`contentWidth = ReEndLayout.contentNarrow`) o de un
 * listado (`contentWidth = ReEndLayout.contentWide`) y coloca dentro
 * [ReEndBlogPost], [ReEndBlogList] o composables propios.
 */
@Composable
fun ReEndBlogLayout(
    modifier: Modifier = Modifier,
    contentWidth: Dp = ReEndLayout.contentNarrow,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ReEndLayout.containerPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = contentWidth)
                .fillMaxWidth(),
            content = content,
        )
    }
}

/**
 * Variante de listado de [ReEndBlogLayout]: envuelve [ReEndBlogList] con el ancho
 * editorial (`contentWide`) y el padding del contenedor.
 */
@Composable
fun ReEndBlogLayout(
    entries: List<ReEndBlogEntry>,
    modifier: Modifier = Modifier,
    maxColumns: Int = 2,
    cardContent: (@Composable (ReEndBlogEntry) -> Unit)? = null,
) {
    ReEndBlogLayout(
        modifier = modifier,
        contentWidth = ReEndLayout.contentWide,
    ) {
        ReEndBlogList(
            entries = entries,
            maxColumns = maxColumns,
            cardContent = cardContent,
        )
    }
}

/**
 * Artículo de blog ReEnd (`ai/07-content-media.md` §3).
 *
 * Ancho de lectura [ReEndLayout.contentNarrow] (680 dp) centrado, metadatos,
 * título con semántica de encabezado, contenido seleccionable y divisor de cierre
 * con gradiente. El contenido se pasa en [content] mediante [ReEndBlogParagraph],
 * [ReEndBlogQuote] y [ReEndBlogLink] o composables propios.
 *
 * @param contentWidth ancho máximo de lectura; por defecto 680 dp.
 */
@Composable
fun ReEndBlogPost(
    title: String,
    modifier: Modifier = Modifier,
    meta: ReEndBlogMeta = ReEndBlogMeta(),
    contentWidth: Dp = ReEndLayout.contentNarrow,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ReEndLayout.containerPadding),
        contentAlignment = Alignment.TopCenter,
    ) {
        val compact = maxWidth < 480.dp
        val titleSize = if (compact) 24.sp else 28.sp
        SelectionContainer {
            Column(
                modifier = Modifier
                    .widthIn(max = contentWidth)
                    .fillMaxWidth(),
            ) {
                ReEndBlogMetaRow(meta = meta)
                Text(
                    text = title.uppercase(),
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .semantics { heading() },
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = Orbitron,
                        fontSize = titleSize,
                        lineHeight = titleSize * 1.15f,
                        letterSpacing = 0.02.em,
                        fontWeight = FontWeight.Bold,
                        color = colors.foreground,
                    ),
                )
                Column(
                    modifier = Modifier.padding(top = 24.dp),
                    content = content,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    colors.primary.copy(alpha = 0.5f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

/** Párrafo de artículo: Inter 16 sp, line-height 1.6 y 24 dp de separación. */
@Composable
fun ReEndBlogParagraph(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    Text(
        text = text,
        modifier = modifier.padding(bottom = 24.dp),
        style = ReEndTheme.typography.body.copy(color = colors.cardForeground),
    )
}

/** Cita de artículo: borde izquierdo de 3 dp primary y fondo primary al 3 %. */
@Composable
fun ReEndBlogQuote(
    text: String,
    modifier: Modifier = Modifier,
    citation: String? = null,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    Column(
        modifier = modifier
            .padding(bottom = 24.dp)
            .drawBehind {
                drawRect(color = colors.primary.copy(alpha = 0.03f))
                drawRect(
                    color = colors.primary,
                    size = Size(width = 3.dp.toPx(), height = size.height),
                )
            }
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = text,
            style = typography.body.copy(
                color = colors.cardForeground,
                fontStyle = FontStyle.Italic,
            ),
        )
        if (citation != null) {
            Text(
                text = "— $citation",
                modifier = Modifier.padding(top = 8.dp),
                style = typography.caption.copy(
                    fontFamily = Inter,
                    color = colors.mutedForeground,
                ),
            )
        }
    }
}

/**
 * Enlace inline de artículo: azul `--ef-blue`, subrayado siempre y hover a
 * `--ef-blue-light`. Usa la semántica de enlace aproximada del DS.
 */
@Composable
fun ReEndBlogLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReEndTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val color by animateColorAsState(
        targetValue = if (hovered) colors.blueLight else colors.textLink,
        animationSpec = reEndTween(ReEndDuration.fast),
        label = "blogLinkColor",
    )

    Text(
        text = text,
        modifier = modifier
            .reEndLinkSemantics(text)
            .reEndFocusVisible(
                interactionSource = interaction,
                shape = RoundedCornerShape(0.dp),
                color = colors.primary,
                inset = true,
            )
            .reEndHandCursor()
            .hoverable(interactionSource = interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = reEndLinkOnClickLabel(text),
                onClick = onClick,
            ),
        style = ReEndTheme.typography.body.copy(
            color = color,
            textDecoration = TextDecoration.Underline,
        ),
    )
}

/**
 * Card de artículo para listados (`Blog / Content layout`).
 *
 * Usa [ReEndCard] (brackets, hover y foco) y muestra media opcional, metadatos,
 * título, extracto y un CTA de lectura. Si [onClick] es `null` la card es estática.
 */
@Composable
fun ReEndBlogCard(
    title: String,
    modifier: Modifier = Modifier,
    meta: ReEndBlogMeta = ReEndBlogMeta(),
    excerpt: String? = null,
    media: (@Composable () -> Unit)? = null,
    readMoreLabel: String = "READ MORE",
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    ReEndCard(
        modifier = modifier,
        hoverable = onClick != null,
        onClick = onClick,
    ) {
        if (media != null) {
            Box(modifier = Modifier.fillMaxWidth()) {
                media()
            }
        }
        Column(modifier = Modifier.padding(20.dp)) {
            ReEndBlogMetaRow(meta = meta)
            Text(
                text = title.uppercase(),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .semantics { heading() },
                style = androidx.compose.ui.text.TextStyle(
                    fontFamily = Orbitron,
                    fontSize = 16.sp,
                    lineHeight = 20.sp,
                    letterSpacing = 0.02.em,
                    fontWeight = FontWeight.Bold,
                    color = colors.foreground,
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (excerpt != null) {
                Text(
                    text = excerpt,
                    modifier = Modifier.padding(top = 8.dp),
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = Inter,
                        fontSize = 14.sp,
                        lineHeight = 14.sp * 1.625f,
                        color = colors.mutedForeground,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClick != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = readMoreLabel.uppercase(),
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            letterSpacing = 0.12.em,
                            color = colors.primary,
                        ),
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = ReEndIcons.ArrowRight,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * Lista/grid de artículos con cards ReEnd.
 *
 * En compacto (< 1024 dp) usa una columna; en pantallas amplias reparte hasta
 * [maxColumns] columnas con 24 dp de gutter. Cada card publica su posición de
 * colección para TalkBack ("elemento X de N").
 *
 * @param cardContent slot opcional para sustituir la card por defecto.
 */
@Composable
fun ReEndBlogList(
    entries: List<ReEndBlogEntry>,
    modifier: Modifier = Modifier,
    maxColumns: Int = 2,
    cardContent: (@Composable (ReEndBlogEntry) -> Unit)? = null,
) {
    if (entries.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .reEndCollectionContainer(entries.size),
    ) {
        val columns = reEndBlogColumnCount(maxWidth, maxColumns)
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            entries.chunked(columns).forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    row.forEachIndexed { columnIndex, entry ->
                        val index = rowIndex * columns + columnIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .reEndCollection(index = index, count = entries.size),
                        ) {
                            if (cardContent != null) {
                                cardContent(entry)
                            } else {
                                ReEndBlogCard(
                                    title = entry.title,
                                    meta = entry.meta,
                                    excerpt = entry.excerpt,
                                    onClick = entry.onClick,
                                )
                            }
                        }
                    }
                    repeat(columns - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
