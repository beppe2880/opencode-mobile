package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.domain.Form
import io.github.beppe2880.opencodemobile.core.domain.FormAnswer
import io.github.beppe2880.opencodemobile.core.domain.FormField
import io.github.beppe2880.opencodemobile.core.domain.FormOption
import io.github.beppe2880.opencodemobile.core.domain.isComplete
import io.github.beppe2880.opencodemobile.core.domain.isVisible
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcCard
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextField
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_collapse
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_dismiss
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_expand
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_more
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_open_link
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_other
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_submit
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_form_title
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Pinned above the composer while the agent waits for the user to answer a question.
 * [collapsed] folds it into a one-line bar so the transcript stays readable; the answers are
 * kept by the caller and nothing is sent to the server until Send or Dismiss.
 */
@Composable
internal fun FormCard(
    form: Form,
    answers: Map<String, FormAnswer>,
    pendingCount: Int,
    submitting: Boolean,
    collapsed: Boolean,
    onCollapse: (Boolean) -> Unit,
    onAnswer: (String, FormAnswer?) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = OcTheme.colors
    val collapse by rememberUpdatedState(onCollapse)
    // Keeps the fields' own state (a number typed as "3.", scroll) while the card is folded.
    val saved = rememberSaveableStateHolder()
    OcCard(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(OcTheme.motion.sizeSpec)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("form_card"),
        color = if (c.isDark) c.layer01 else c.info.bg,
        borderColor = c.info.border,
        shape = RoundedCornerShape(OcRadius.xl),
    ) {
        if (collapsed) {
            CollapsedForm(form, pendingCount, onExpand = { collapse(false) })
        } else {
            saved.SaveableStateProvider(form.id) {
                ExpandedForm(form, answers, pendingCount, submitting, { collapse(true) }, onAnswer, onSubmit, onDismiss)
            }
        }
    }
}

@Composable
private fun ExpandedForm(
    form: Form,
    answers: Map<String, FormAnswer>,
    pendingCount: Int,
    submitting: Boolean,
    onCollapse: () -> Unit,
    onAnswer: (String, FormAnswer?) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    BoxWithConstraints(
        Modifier.padding(start = OcSpacing.md, end = OcSpacing.md, bottom = OcSpacing.md),
    ) {
        // The title can wrap over many lines, so it always shares the fields'
        // viewport. In a short window, let the collapse header scroll as well.
        val scrollHeader = maxHeight < 220.dp
        val boundedHeight = constraints.hasBoundedHeight
        Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
            if (!scrollHeader) {
                FormHeader(pendingCount, onCollapse)
            }
            Column(
                modifier = Modifier
                    .then(if (boundedHeight) Modifier.weight(1f, fill = false) else Modifier)
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                if (scrollHeader) {
                    FormHeader(pendingCount, onCollapse)
                }
                Text(form.title, style = MaterialTheme.typography.titleSmall, color = OcTheme.colors.textBase)
                Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.md)) {
                    form.fields.filter { it.isVisible(answers) }.forEach { field ->
                        FormFieldInput(field, answers[field.key], onAnswer = { onAnswer(field.key, it) })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm)) {
                OcButton(
                    text = stringResource(Res.string.chat_form_dismiss),
                    onClick = onDismiss,
                    variant = OcButtonVariant.Secondary,
                    enabled = !submitting,
                    compact = true,
                    modifier = Modifier.weight(1f).testTag("form_dismiss_button"),
                )
                OcButton(
                    text = stringResource(Res.string.chat_form_submit),
                    onClick = onSubmit,
                    variant = OcButtonVariant.Inverse,
                    enabled = form.isComplete(answers),
                    loading = submitting,
                    compact = true,
                    modifier = Modifier.weight(1.4f).testTag("form_submit_button"),
                )
            }
        }
    }
}

@Composable
private fun FormHeader(pendingCount: Int, onCollapse: () -> Unit) {
    val c = OcTheme.colors
    PendingCardHeader("form", stringResource(Res.string.chat_form_collapse), onCollapse) {
        Icon(Icons.Outlined.HelpOutline, null, tint = c.info.fg, modifier = Modifier.size(18.dp))
        Text(
            stringResource(Res.string.chat_form_title),
            style = MaterialTheme.typography.labelMedium,
            color = c.textMuted,
            modifier = Modifier.weight(1f),
        )
        if (pendingCount > 1) {
            Text(
                pluralStringResource(Res.plurals.chat_form_more, pendingCount - 1, pendingCount - 1),
                style = MaterialTheme.typography.labelSmall,
                color = c.textFaint,
            )
        }
    }
}

/** The folded card: the question on one line. */
@Composable
private fun CollapsedForm(form: Form, pendingCount: Int, onExpand: () -> Unit) {
    val c = OcTheme.colors
    PendingCardBar(
        tagPrefix = "form",
        icon = Icons.Outlined.HelpOutline,
        iconTint = c.info.fg,
        iconDescription = stringResource(Res.string.chat_form_title),
        expandLabel = stringResource(Res.string.chat_form_expand),
        onExpand = onExpand,
    ) {
        Text(
            form.title,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textBase,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (pendingCount > 1) {
            Text(
                pluralStringResource(Res.plurals.chat_form_more, pendingCount - 1, pendingCount - 1),
                style = MaterialTheme.typography.labelSmall,
                color = c.textFaint,
            )
        }
    }
}

/**
 * [sensitive] masks the value and keeps it out of saved state; [autoCorrect] off suits
 * identifiers such as account IDs and URLs.
 */
@Composable
internal fun FormFieldInput(
    field: FormField,
    answer: FormAnswer?,
    onAnswer: (FormAnswer?) -> Unit,
    sensitive: Boolean = false,
    autoCorrect: Boolean = true,
) {
    val c = OcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs), modifier = Modifier.testTag("form_field_${field.key}")) {
        if (field !is FormField.Toggle) {
            field.title?.let { title ->
                Text(
                    if (field.required) "$title *" else title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textBase,
                )
            }
            field.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted) }
        }
        when (field) {
            is FormField.Text -> TextInput(field, (answer as? FormAnswer.Text)?.value, onAnswer, sensitive, autoCorrect)
            is FormField.Toggle -> OcSwitchRow(
                title = field.title ?: field.key,
                subtitle = field.description,
                checked = (answer as? FormAnswer.Bool)?.value ?: false,
                onCheckedChange = { onAnswer(FormAnswer.Bool(it)) },
                modifier = Modifier.testTag("form_toggle_${field.key}"),
            )
            is FormField.MultiSelect -> MultiSelectInput(field, (answer as? FormAnswer.Choices)?.values.orEmpty(), onAnswer)
            is FormField.Number -> {
                // Local text so partial input like "3." is not reformatted while typing.
                val initial = (answer as? FormAnswer.Number)?.value?.let { if (field.integer) it.toLong().toString() else it.toString() }.orEmpty()
                var text by if (sensitive) remember(field.key) { mutableStateOf(initial) } else rememberSaveable(field.key) { mutableStateOf(initial) }
                OcTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        onAnswer(it.replace(',', '.').toDoubleOrNull()?.let(FormAnswer::Number))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = if (field.integer) KeyboardType.Number else KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("form_number_${field.key}"),
                )
            }
            is FormField.External -> {
                val uriHandler = LocalUriHandler.current
                OcButton(
                    text = stringResource(Res.string.chat_form_open_link),
                    onClick = { runCatching { uriHandler.openUri(field.url) } },
                    variant = OcButtonVariant.Secondary,
                    leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                    compact = true,
                    modifier = Modifier.testTag("form_link_${field.key}"),
                )
            }
        }
    }
}

/** Options as single-choice chips; free text when there are none or [FormField.Text.custom] allows it. */
@Composable
private fun TextInput(field: FormField.Text, value: String?, onAnswer: (FormAnswer?) -> Unit, sensitive: Boolean, autoCorrect: Boolean) {
    val isOption = field.options.any { it.value == value }
    if (field.options.isNotEmpty()) {
        OptionChips(field.key, field.options, selected = { it.value == value }) { option ->
            onAnswer(if (option.value == value) null else FormAnswer.Text(option.value))
        }
    }
    if (field.options.isEmpty() || field.custom) {
        OcTextField(
            value = if (isOption) "" else value.orEmpty(),
            onValueChange = { onAnswer(it.takeIf(String::isNotEmpty)?.let(FormAnswer::Text)) },
            placeholder = field.placeholder ?: if (field.options.isNotEmpty()) stringResource(Res.string.chat_form_other) else null,
            singleLine = false,
            maxLines = 4,
            keyboardOptions = when {
                sensitive -> KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)
                !autoCorrect -> KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)
                else -> KeyboardOptions.Default
            },
            visualTransformation = if (sensitive) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().testTag("form_text_${field.key}"),
        )
    }
}

@Composable
private fun MultiSelectInput(field: FormField.MultiSelect, values: List<String>, onAnswer: (FormAnswer?) -> Unit) {
    val update = { next: List<String> -> onAnswer(next.takeIf { it.isNotEmpty() }?.let(FormAnswer::Choices)) }
    OptionChips(field.key, field.options, selected = { it.value in values }) { option ->
        update(if (option.value in values) values - option.value else values + option.value)
    }
    if (field.custom) {
        val optionValues = field.options.map { it.value }.toSet()
        val custom = values.firstOrNull { it !in optionValues }.orEmpty()
        OcTextField(
            value = custom,
            onValueChange = { text -> update(values.filter { it in optionValues } + listOfNotNull(text.takeIf(String::isNotEmpty))) },
            placeholder = stringResource(Res.string.chat_form_other),
            modifier = Modifier.fillMaxWidth().testTag("form_text_${field.key}"),
        )
    }
}

/** Short options as chips; options with descriptions as full-width selectable rows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionChips(
    key: String,
    options: List<FormOption>,
    selected: (FormOption) -> Boolean,
    onClick: (FormOption) -> Unit,
) {
    if (options.none { it.description != null }) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(OcSpacing.xs),
        ) {
            options.forEach { option ->
                val isSelected = selected(option)
                OcChip(
                    text = option.label,
                    selected = isSelected,
                    leadingIcon = if (isSelected) Icons.Outlined.Check else null,
                    onClick = { onClick(option) },
                    modifier = Modifier.testTag("form_option_${key}_${option.value}"),
                )
            }
        }
        return
    }
    val c = OcTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(OcSpacing.xs)) {
        options.forEach { option ->
            val isSelected = selected(option)
            Surface(
                onClick = { onClick(option) },
                shape = RoundedCornerShape(OcRadius.md),
                color = if (isSelected) c.layer03 else c.bgBase,
                border = BorderStroke(1.dp, if (isSelected) c.borderStrong else c.borderBase),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { this.selected = isSelected }
                    .testTag("form_option_${key}_${option.value}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(option.label, style = MaterialTheme.typography.bodyMedium, color = c.textBase)
                        option.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.textMuted) }
                    }
                    if (isSelected) Icon(Icons.Outlined.Check, null, tint = c.textBase, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
