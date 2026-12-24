package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.AppSettings
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.TextRole
import io.github.beppe2880.opencodemobile.core.domain.textCustomized
import io.github.beppe2880.opencodemobile.core.domain.textScale
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcSliderRow
import io.github.beppe2880.opencodemobile.core.ui.theme.OcChatText
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTextSettings
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.ocMonoTypography
import io.github.beppe2880.opencodemobile.core.ui.theme.ocTerminalTextStyle
import io.github.beppe2880.opencodemobile.core.ui.theme.ocText
import io.github.beppe2880.opencodemobile.core.ui.theme.terminalAnsi
import io.github.beppe2880.opencodemobile.feature.settings.ChoiceRow
import io.github.beppe2880.opencodemobile.feature.settings.SettingsEvent
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_system
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_reset
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_sample
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_sample_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_text_size_value
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The size of one kind of text, with a sample that follows the slider. The size is applied when
 * the slider is released: the interface size moves the slider itself.
 */
@Composable
internal fun TextSizeControl(
    role: TextRole,
    title: String,
    subtitle: String,
    settings: AppSettings,
    onEvent: (SettingsEvent) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val saved = settings.textScale(role)
    var scale by remember(saved) { mutableFloatStateOf(saved) }
    Column(modifier) {
        OcSliderRow(
            title = title,
            subtitle = subtitle,
            value = scale,
            onValueChange = { scale = role.scale(it) },
            onValueChangeFinished = { if (scale != saved) onEvent(SettingsEvent.TextScaleChanged(role, scale)) },
            valueRange = role.range,
            steps = role.choices - 2,
            valueLabel = textSizeValue(scale),
            modifier = Modifier.testTag("${tag}_slider"),
        )
        TextSample(role, settings, scale, Modifier.testTag("${tag}_sample"))
    }
}

@Composable
internal fun textSizeValue(scale: Float): String = stringResource(Res.string.settings_text_size_value, (scale * 100).roundToInt())

/** A line or two of [role] text at [scale], in its font. Screen readers skip it: it says nothing new. */
@Composable
private fun TextSample(role: TextRole, settings: AppSettings, scale: Float, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    Column(
        modifier
            .padding(start = OcSpacing.lg, end = OcSpacing.lg, bottom = OcSpacing.md)
            .fillMaxWidth()
            .background(c.layer01, shape)
            .border(1.dp, c.borderMuted, shape)
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)
            .clearAndSetSemantics {},
    ) {
        when (role) {
            TextRole.Chat -> OcChatText(scale) {
                Text(stringResource(Res.string.settings_text_sample), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
            }
            TextRole.Code -> Text(
                "fun total(items: List<Item>) =\n    items.sumOf { it.price }",
                style = ocMonoTypography(settings.codeFont, scale).codeSmall,
                color = c.textBase,
                softWrap = false,
            )
            TextRole.Terminal -> Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = c.terminalAnsi[2])) { append("shop $ ") }
                    append("npm test\n✓ cart (14 tests)")
                },
                style = ocTerminalTextStyle(settings.ocText().copy(terminalScale = scale)),
                color = c.textBase,
                softWrap = false,
            )
            TextRole.Interface -> OcTheme(darkTheme = c.isDark, openCodeTheme = settings.openCodeTheme, text = OcTextSettings(interfaceScale = scale)) {
                Text(stringResource(Res.string.settings_text_sample), style = MaterialTheme.typography.bodyMedium, color = c.textBase)
                Text(stringResource(Res.string.settings_text_sample_sub), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
        }
    }
}

@Composable
internal fun MonoFontControl(title: String, subtitle: String, selected: MonoFont, onSelect: (MonoFont) -> Unit, tag: String) {
    ChoiceRow(
        title = title,
        subtitle = subtitle,
        choices = MonoFont.entries.map { OcSegment(it, it.label(), "${tag}_${it.name.lowercase()}") },
        selected = selected,
        onSelect = onSelect,
    )
}

/** Short names, to fit three beside each other. */
@Composable
internal fun MonoFont.label(): String = when (this) {
    MonoFont.PlexMono -> "IBM Plex"
    MonoFont.JetBrainsMono -> "JetBrains"
    MonoFont.System -> stringResource(Res.string.settings_font_system)
}

@Composable
internal fun ResetTextControl(title: String, subtitle: String, settings: AppSettings, onEvent: (SettingsEvent) -> Unit, tag: String) {
    OcListRow(
        title = title,
        subtitle = subtitle,
        titleMaxLines = Int.MAX_VALUE,
        subtitleMaxLines = Int.MAX_VALUE,
        trailing = {
            OcButton(
                text = stringResource(Res.string.settings_text_reset),
                onClick = { onEvent(SettingsEvent.ResetText) },
                variant = OcButtonVariant.Secondary,
                compact = true,
                enabled = settings.textCustomized,
                modifier = Modifier.heightIn(min = 48.dp).testTag("${tag}_button"),
            )
        },
    )
}
