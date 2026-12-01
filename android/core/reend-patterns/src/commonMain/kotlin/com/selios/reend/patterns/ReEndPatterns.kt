package com.selios.reend.patterns

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.selios.reend.components.core.ReEndBadge
import com.selios.reend.components.core.ReEndBadgeVariant
import com.selios.reend.components.core.ReEndButton
import com.selios.reend.components.core.ReEndButtonSize
import com.selios.reend.components.core.ReEndButtonVariant
import com.selios.reend.components.core.ReEndCard
import com.selios.reend.components.core.ReEndCardBody
import com.selios.reend.foundation.theme.ReEndBreakpoint
import com.selios.reend.foundation.theme.ReEndLayout
import com.selios.reend.foundation.theme.ReEndSpace
import com.selios.reend.foundation.theme.ReEndTheme

// ─── Breakpoints compartidos ──────────────────────────────────────────────────

/** Ancho por debajo del cual los patrones usan composición compacta (móvil). */
private val CompactBreakpoint = 640.dp

/** Columnas de los grids adaptativos (1 → 2 → 3). */
enum class ReEndGridColumns { Auto, One, Two, Three }

private fun resolveColumns(preference: ReEndGridColumns, width: Dp): Int = when (preference) {
    ReEndGridColumns.One -> 1
    ReEndGridColumns.Two -> 2
    ReEndGridColumns.Three -> 3
    ReEndGridColumns.Auto -> when {
        width < ReEndBreakpoint.tablet -> 1
        width < ReEndBreakpoint.laptop -> 2
        else -> 3
    }
}

// ─── Page layout ──────────────────────────────────────────────────────────────

/**
 * Plantillas de página portadas de `PatternsSection` (`homepage`, `documentation`,
 * `blog-list`, `blog-post`, `error`).
 */
enum class ReEndPageTemplate { Home, Docs, BlogList, BlogPost, Error }

/**
 * Layout raíz de página con slots de `header`, `sidebar`, `footer` y `content`.
 *
 * El ancho útil se adapta a la plantilla: [ReEndPageTemplate.Home] es full-bleed,
 * [ReEndPageTemplate.Docs] usa 1280.dp + sidebar de 280.dp, [ReEndPageTemplate.BlogList]
 * 1200.dp y [ReEndPageTemplate.BlogPost] / [ReEndPageTemplate.Error] 680.dp.
 *
 * Responsive: la sidebar solo se muestra fija a partir de 1024.dp. En compacto se
 * colapsa en un disclosure accesible sobre el contenido. El slot solo se usa con
 * [ReEndPageTemplate.Docs].
 */
@Composable
fun ReEndPageLayout(
    modifier: Modifier = Modifier,
    template: ReEndPageTemplate = ReEndPageTemplate.Home,
    header: (@Composable () -> Unit)? = null,
    sidebar: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    sidebarInitiallyExpanded: Boolean = false,
    sidebarToggleLabel: String = "SIDEBAR",
    maxContentWidth: Dp? = null,
    content: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    var sidebarExpanded by rememberSaveable { mutableStateOf(sidebarInitiallyExpanded) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background),
    ) {
        val compact = maxWidth < ReEndBreakpoint.laptop
        val horizontalPadding = if (compact) ReEndSpace.s4 else ReEndSpace.s6

        Column(modifier = Modifier.fillMaxWidth()) {
            header?.invoke()

            when (template) {
                ReEndPageTemplate.Home -> {
                    val width = maxContentWidth
                    if (width == null) {
                        content()
                    } else {
                        PageContainer(
                            maxWidth = width,
                            horizontalPadding = horizontalPadding,
                            verticalPadding = 0.dp,
                            content = content,
                        )
                    }
                }

                ReEndPageTemplate.Docs -> PageContainer(
                    maxWidth = maxContentWidth ?: ReEndLayout.containerMax,
                    horizontalPadding = horizontalPadding,
                    verticalPadding = ReEndSpace.s8,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        val side = sidebar
                        if (!compact && side != null) {
                            Box(modifier = Modifier.width(ReEndLayout.sidebarWidth)) {
                                side()
                            }
                            Spacer(Modifier.width(ReEndSpace.s8))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            if (compact && side != null) {
                                CompactSidebar(
                                    expanded = sidebarExpanded,
                                    onToggle = { sidebarExpanded = !sidebarExpanded },
                                    label = sidebarToggleLabel,
                                    sidebar = side,
                                )
                            }
                            content()
                        }
                    }
                }

                ReEndPageTemplate.BlogList -> PageContainer(
                    maxWidth = maxContentWidth ?: ReEndLayout.contentWide,
                    horizontalPadding = horizontalPadding,
                    verticalPadding = ReEndSpace.s10,
                    content = content,
                )

                ReEndPageTemplate.BlogPost -> PageContainer(
                    maxWidth = maxContentWidth ?: ReEndLayout.contentNarrow,
                    horizontalPadding = horizontalPadding,
                    verticalPadding = ReEndSpace.s12,
                    content = content,
                )

                ReEndPageTemplate.Error -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 480.dp)
                        .padding(
                            horizontal = horizontalPadding,
                            vertical = ReEndSpace.s12,
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = maxContentWidth ?: ReEndLayout.contentNarrow)
                            .fillMaxWidth(),
                    ) {
                        content()
                    }
                }
            }

            footer?.invoke()
        }
    }
}

/** Contenedor centrado con ancho máximo y padding responsive. */
@Composable
private fun PageContainer(
    maxWidth: Dp,
    horizontalPadding: Dp,
    verticalPadding: Dp,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(
                    horizontal = horizontalPadding,
                    vertical = verticalPadding,
                ),
        ) {
            content()
        }
    }
}

/** Disclosure compacto de la sidebar de documentación. */
@Composable
private fun CompactSidebar(
    expanded: Boolean,
    onToggle: () -> Unit,
    label: String,
    sidebar: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = ReEndSpace.s6),
    ) {
        ReEndButton(
            onClick = onToggle,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    stateDescription = if (expanded) "Expanded" else "Collapsed"
                },
            variant = ReEndButtonVariant.Ghost,
            size = ReEndButtonSize.Lg,
        ) {
            Text(text = (if (expanded) "- " else "+ ") + label.uppercase())
        }
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = ReEndSpace.s3),
            ) {
                sidebar()
            }
        }
    }
}

// ─── Section ──────────────────────────────────────────────────────────────────

/**
 * Sección editorial: overline mono, línea de gradiente, título, subtítulo y slot
 * de contenido. El bloque de título pasa a composición vertical por debajo de 640.dp.
 */
@Composable
fun ReEndSection(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    overline: String? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography

    Column(modifier = modifier.fillMaxWidth()) {
        if (overline != null) {
            Text(
                text = overline.uppercase(),
                style = typography.overline,
                color = colors.primary,
            )
            Box(
                modifier = Modifier
                    .padding(top = ReEndSpace.s2, bottom = ReEndSpace.s4)
                    .fillMaxWidth()
                    .height(1.dp)
                    .alpha(0.5f)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, colors.primary, Color.Transparent),
                        ),
                    ),
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val compact = maxWidth < CompactBreakpoint
            val titleStyle = if (compact) typography.h3 else typography.h2

            if (compact) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = title.uppercase(),
                        style = titleStyle,
                        color = colors.foreground,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = typography.bodySm,
                            color = colors.mutedForeground,
                            modifier = Modifier.padding(top = ReEndSpace.s2),
                        )
                    }
                    if (action != null) {
                        Spacer(Modifier.height(ReEndSpace.s4))
                        action()
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title.uppercase(),
                            style = titleStyle,
                            color = colors.foreground,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = typography.bodySm,
                                color = colors.mutedForeground,
                                modifier = Modifier.padding(top = ReEndSpace.s2),
                            )
                        }
                    }
                    if (action != null) {
                        Spacer(Modifier.width(ReEndSpace.s6))
                        action()
                    }
                }
            }
        }

        Spacer(Modifier.height(ReEndSpace.s6))
        content()
    }
}

// ─── Feature grid ─────────────────────────────────────────────────────────────

/** Modelo de una feature del [ReEndFeatureGrid]. */
@Immutable
data class ReEndFeature(
    val title: String,
    val description: String? = null,
    /** Etiqueta numérica custom; si es `null` se usa el índice ("01", "02"...). */
    val numberLabel: String? = null,
    val badge: String? = null,
    val badgeVariant: ReEndBadgeVariant = ReEndBadgeVariant.Primary,
)

/**
 * Grid adaptativo de features: 1 columna por debajo de 768.dp, 2 hasta 1024.dp y
 * 3 a partir de ahí. Las tarjetas de una misma fila comparten altura.
 */
@Composable
fun ReEndFeatureGrid(
    modifier: Modifier = Modifier,
    features: List<ReEndFeature>,
    columns: ReEndGridColumns = ReEndGridColumns.Auto,
    onFeatureClick: ((ReEndFeature) -> Unit)? = null,
) {
    if (features.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val resolved = resolveColumns(columns, maxWidth)
        val spacing = ReEndSpace.s4

        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            features.chunked(resolved).forEachIndexed { rowIndex, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    row.forEachIndexed { columnIndex, feature ->
                        ReEndFeatureCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            title = feature.title,
                            description = feature.description,
                            index = rowIndex * resolved + columnIndex,
                            numberLabel = feature.numberLabel,
                            badge = feature.badge,
                            badgeVariant = feature.badgeVariant,
                            onClick = onFeatureClick?.let { callback ->
                                { callback(feature) }
                            },
                        )
                    }
                    repeat(resolved - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Variante de [ReEndFeatureGrid] con contenido libre por índice. Útil para mezclar
 * tarjetas custom manteniendo el mismo grid adaptativo.
 */
@Composable
fun ReEndFeatureGrid(
    modifier: Modifier = Modifier,
    itemCount: Int,
    columns: ReEndGridColumns = ReEndGridColumns.Auto,
    itemContent: @Composable (index: Int) -> Unit,
) {
    if (itemCount <= 0) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val resolved = resolveColumns(columns, maxWidth)
        val spacing = ReEndSpace.s4

        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            (0 until itemCount).chunked(resolved).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    row.forEach { index ->
                        Box(modifier = Modifier.weight(1f)) {
                            itemContent(index)
                        }
                    }
                    repeat(resolved - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta de feature numerada sobre [ReEndCard]. Si [onClick] no es `null` la tarjeta
 * es interactiva (hover + foco + semántica de botón).
 *
 * @param index índice base 0; se muestra como "01", "02"... si [numberLabel] es `null`.
 */
@Composable
fun ReEndFeatureCard(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    index: Int? = null,
    numberLabel: String? = null,
    badge: String? = null,
    badgeVariant: ReEndBadgeVariant = ReEndBadgeVariant.Primary,
    onClick: (() -> Unit)? = null,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val action = onClick
    val clickModifier = if (action != null) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClickLabel = "View $title",
            onClick = action,
        )
    } else {
        Modifier
    }

    val resolvedNumber = numberLabel
        ?: index?.let { (it + 1).toString().padStart(2, '0') }

    ReEndCard(
        modifier = modifier.then(clickModifier),
        hoverable = action != null,
    ) {
        ReEndCardBody(modifier = Modifier.fillMaxWidth()) {
            if (resolvedNumber != null || badge != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    if (resolvedNumber != null) {
                        Text(
                            text = resolvedNumber,
                            style = typography.h3,
                            color = colors.primary.copy(alpha = 0.3f),
                        )
                    }
                    if (badge != null) {
                        ReEndBadge(variant = badgeVariant) {
                            Text(text = badge.uppercase())
                        }
                    }
                }
                Spacer(Modifier.height(ReEndSpace.s2))
            }

            Text(
                text = title.uppercase(),
                style = typography.h4.copy(fontSize = 14.sp, lineHeight = 18.sp),
                color = colors.foreground,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = typography.bodySm,
                    color = colors.mutedForeground,
                    modifier = Modifier.padding(top = ReEndSpace.s1),
                )
            }
        }
    }
}

// ─── Pricing ──────────────────────────────────────────────────────────────────

/** Modelo de un plan de precios. El orden de la lista se respeta tal cual. */
@Immutable
data class ReEndPricingPlanData(
    val id: String,
    val name: String,
    val price: String,
    val period: String? = null,
    val description: String? = null,
    val features: List<String> = emptyList(),
    val ctaLabel: String = "GET STARTED",
    val recommended: Boolean = false,
    val badgeLabel: String? = null,
    val badgeVariant: ReEndBadgeVariant = ReEndBadgeVariant.Primary,
)

/**
 * Grid de planes de precios con selección controlada. El estado vive en el consumidor:
 * [selectedPlanId] + [onPlanSelect]. El CTA dispara [onPlanCtaClick] sin alterar la
 * selección (el consumidor decide si también debe seleccionar).
 */
@Composable
fun ReEndPricingPlans(
    modifier: Modifier = Modifier,
    plans: List<ReEndPricingPlanData>,
    selectedPlanId: String?,
    onPlanSelect: (String) -> Unit,
    onPlanCtaClick: (String) -> Unit,
    columns: ReEndGridColumns = ReEndGridColumns.Auto,
) {
    if (plans.isEmpty()) return

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
    ) {
        val resolved = resolveColumns(columns, maxWidth)
        val spacing = ReEndSpace.s4

        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            plans.chunked(resolved).forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    row.forEach { plan ->
                        ReEndPricingPlan(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            plan = plan,
                            selected = plan.id == selectedPlanId,
                            onSelect = { onPlanSelect(plan.id) },
                            onCtaClick = { onPlanCtaClick(plan.id) },
                        )
                    }
                    repeat(resolved - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta de plan sobre [ReEndCard]. La tarjeta completa es seleccionable
 * (`Role.RadioButton`) y expone el estado `selected` a accesibilidad.
 */
@Composable
fun ReEndPricingPlan(
    modifier: Modifier = Modifier,
    plan: ReEndPricingPlanData,
    selected: Boolean,
    onSelect: () -> Unit,
    onCtaClick: () -> Unit,
) {
    val colors = ReEndTheme.colors
    val typography = ReEndTheme.typography
    val interaction = remember { MutableInteractionSource() }

    ReEndCard(
        modifier = modifier,
        hoverable = true,
        selected = selected,
    ) {
        ReEndCardBody(modifier = Modifier.fillMaxWidth()) {
            // El área seleccionable excluye el CTA: si envuelve toda la tarjeta,
            // `selectable` fusiona el botón y TalkBack no puede activarlo.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = selected,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = onSelect,
                    ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = plan.name.uppercase(),
                        style = typography.overline,
                        color = colors.primary,
                    )
                    if (plan.badgeLabel != null || plan.recommended) {
                        ReEndBadge(variant = plan.badgeVariant) {
                            Text(text = (plan.badgeLabel ?: "RECOMMENDED").uppercase())
                        }
                    }
                }

                Spacer(Modifier.height(ReEndSpace.s3))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = plan.price,
                        style = typography.h2,
                        color = colors.foreground,
                    )
                    if (plan.period != null) {
                        Text(
                            text = plan.period,
                            style = typography.label,
                            color = colors.mutedForeground,
                            modifier = Modifier.padding(start = ReEndSpace.s2, bottom = ReEndSpace.s1),
                        )
                    }
                }

                if (plan.description != null) {
                    Text(
                        text = plan.description,
                        style = typography.bodySm,
                        color = colors.mutedForeground,
                        modifier = Modifier.padding(top = ReEndSpace.s2),
                    )
                }

                if (plan.features.isNotEmpty()) {
                    Spacer(Modifier.height(ReEndSpace.s4))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.border),
                    )
                    Spacer(Modifier.height(ReEndSpace.s4))
                    Column(verticalArrangement = Arrangement.spacedBy(ReEndSpace.s2)) {
                        plan.features.forEach { feature ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "◆",
                                    style = typography.label,
                                    color = colors.primary,
                                    modifier = Modifier.padding(end = ReEndSpace.s2),
                                )
                                Text(
                                    text = feature,
                                    style = typography.bodySm,
                                    color = colors.mutedForeground,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(ReEndSpace.s6))

            ReEndButton(
                onClick = onCtaClick,
                modifier = Modifier.fillMaxWidth(),
                variant = if (selected || plan.recommended) {
                    ReEndButtonVariant.Primary
                } else {
                    ReEndButtonVariant.Secondary
                },
                size = ReEndButtonSize.Lg,
            ) {
                Text(text = plan.ctaLabel.uppercase())
            }
        }
    }
}

// ─── Auth layout ──────────────────────────────────────────────────────────────

/**
 * Layout de autenticación split 40 / 60: panel de formulario a la izquierda y slot
 * de arte a la derecha. Por debajo de 640.dp el arte se oculta y el formulario ocupa
 * toda la pantalla.
 *
 * @param art slot visual (imagen, ilustración, gradiente); decorativo.
 * @param background capa full-bleed dibujada detrás de ambos paneles.
 * @param formPaneWidthFraction proporción del panel de formulario (0.3..0.6, default 0.4).
 */
@Composable
fun ReEndAuthLayout(
    modifier: Modifier = Modifier,
    art: (@Composable () -> Unit)? = null,
    background: (@Composable () -> Unit)? = null,
    formPaneWidthFraction: Float = 0.4f,
    form: @Composable () -> Unit,
) {
    val colors = ReEndTheme.colors
    val fraction = formPaneWidthFraction.coerceIn(0.3f, 0.6f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val compact = maxWidth < CompactBreakpoint

        if (background != null) {
            Box(modifier = Modifier.matchParentSize()) {
                background()
            }
        }

        if (compact || art == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.surface1),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        .padding(
                            horizontal = ReEndSpace.s6,
                            vertical = ReEndSpace.s12,
                        ),
                ) {
                    form()
                }
            }
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(fraction)
                        .fillMaxHeight()
                        .background(colors.surface1),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth()
                            .padding(
                                horizontal = ReEndSpace.s6,
                                vertical = ReEndSpace.s12,
                            ),
                    ) {
                        form()
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f - fraction)
                        .fillMaxHeight(),
                ) {
                    art()
                }
            }
        }
    }
}
