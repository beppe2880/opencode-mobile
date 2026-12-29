package io.github.beppe2880.opencodemobile.feature.settings.customize

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.beppe2880.opencodemobile.core.domain.ImportedFont
import io.github.beppe2880.opencodemobile.core.domain.MonoFont
import io.github.beppe2880.opencodemobile.core.domain.NerdFontsStatus
import io.github.beppe2880.opencodemobile.core.domain.TerminalFont
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontProblem
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcConfirmDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcInfoDialog
import io.github.beppe2880.opencodemobile.core.ui.components.OcListRow
import io.github.beppe2880.opencodemobile.core.ui.components.OcSegment
import io.github.beppe2880.opencodemobile.core.ui.components.OcTextInputDialog
import io.github.beppe2880.opencodemobile.core.ui.theme.LocalTerminalFont
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.core.ui.theme.bytes
import io.github.beppe2880.opencodemobile.core.ui.theme.loadFontFamily
import io.github.beppe2880.opencodemobile.core.ui.theme.monoFamily
import io.github.beppe2880.opencodemobile.core.ui.theme.terminalAnsi
import io.github.beppe2880.opencodemobile.core.ui.theme.terminalSymbols
import io.github.beppe2880.opencodemobile.feature.settings.ChoiceRow
import io.github.beppe2880.opencodemobile.feature.settings.SettingInfo
import io.github.beppe2880.opencodemobile.feature.settings.SettingsEvent
import io.github.beppe2880.opencodemobile.feature.settings.SettingsState
import io.github.beppe2880.opencodemobile.feature.settings.resources.Res
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_import
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_import_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_missing
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_not_mono
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_not_mono_warning
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_problem_letters
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_problem_ok
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_problem_size
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_problem_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_problem_unreadable
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_problem_unsupported
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_remove
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_remove_message
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_remove_named
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_remove_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_rename_named
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_rename_title
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_font_use
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_fonts
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_fonts_download
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_fonts_failed
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_fonts_ready
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_nerd_fonts_sub
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_rename_label
import io.github.beppe2880.opencodemobile.feature.settings.resources.settings_save
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** The app's fonts, the imported ones and the button to add another, with a sample of the one in use. */
@Composable
internal fun TerminalFontControl(title: String, state: SettingsState, onEvent: (SettingsEvent) -> Unit, tag: String) {
    val c = OcTheme.colors
    val chosen = state.settings.terminalFontFile
    Column(Modifier.padding(bottom = OcSpacing.md)) {
        ChoiceRow(
            title = title,
            subtitle = null,
            choices = MonoFont.entries.map { OcSegment<MonoFont?>(it, it.label(), "${tag}_${it.name.lowercase()}") },
            selected = state.settings.terminalFont.takeIf { chosen == null },
            onSelect = { font -> font?.let { onEvent(SettingsEvent.TerminalFontChanged(it)) } },
        )
        state.importedFonts.forEach { font ->
            ImportedFontRow(font, selected = font.id == chosen, manageable = state.managesFonts, onEvent = onEvent, tag = tag)
        }
        if (chosen != null && state.terminalFont is TerminalFont.Bundled) {
            Text(
                stringResource(Res.string.settings_font_missing),
                style = MaterialTheme.typography.bodySmall,
                color = c.warning.fg,
                modifier = Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs).testTag("${tag}_missing"),
            )
        }
        state.terminalFont?.let { font ->
            val family = LocalTerminalFont.current ?: monoFamily(state.settings.terminalFont)
            val symbols = rememberSymbols(font, state.nerdFontsFile)
            TerminalFontSample(family, symbols, Modifier.padding(horizontal = OcSpacing.lg, vertical = OcSpacing.xs).testTag("${tag}_sample"))
        }
        if (state.managesFonts) {
            NerdFontsRow(state.nerdFonts, onEvent, tag)
            val label = stringResource(Res.string.settings_font_import)
            SettingInfo(label, stringResource(Res.string.settings_font_import_sub), "${tag}_import") { info ->
                Row(Modifier.padding(horizontal = OcSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
                    OcButton(
                        text = label,
                        onClick = { onEvent(SettingsEvent.PickFont) },
                        variant = OcButtonVariant.Secondary,
                        leadingIcon = Icons.Outlined.Add,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("${tag}_import"),
                    )
                    info?.invoke()
                }
            }
        }
    }
}

/** The icons for the characters fonts do not have: to download, or to remove. */
@Composable
private fun NerdFontsRow(status: NerdFontsStatus, onEvent: (SettingsEvent) -> Unit, tag: String) {
    val ready = status == NerdFontsStatus.Ready
    val title = stringResource(Res.string.settings_nerd_fonts)
    SettingInfo(title, stringResource(Res.string.settings_nerd_fonts_sub), "${tag}_nerd_fonts") { info ->
        OcListRow(
            title = title,
            subtitle = when (status) {
                NerdFontsStatus.Ready -> stringResource(Res.string.settings_nerd_fonts_ready)
                NerdFontsStatus.Failed -> stringResource(Res.string.settings_nerd_fonts_failed)
                NerdFontsStatus.Missing, NerdFontsStatus.Downloading -> null
            },
            titleMaxLines = Int.MAX_VALUE,
            subtitleMaxLines = Int.MAX_VALUE,
            trailing = {
                info?.invoke()
                OcButton(
                    text = stringResource(if (ready) Res.string.settings_font_remove else Res.string.settings_nerd_fonts_download),
                    onClick = { onEvent(if (ready) SettingsEvent.RemoveNerdFonts else SettingsEvent.DownloadNerdFonts) },
                    variant = OcButtonVariant.Secondary,
                    loading = status == NerdFontsStatus.Downloading,
                    compact = true,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("${tag}_nerd_fonts"),
                )
            },
        )
    }
}

@Composable
private fun ImportedFontRow(font: ImportedFont, selected: Boolean, manageable: Boolean, onEvent: (SettingsEvent) -> Unit, tag: String) {
    val c = OcTheme.colors
    Row(Modifier.fillMaxWidth().padding(start = OcSpacing.lg, end = OcSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .selectable(selected, role = Role.RadioButton) { onEvent(SettingsEvent.ImportedFontSelected(font.id)) }
                .testTag("${tag}_imported"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcSpacing.md),
        ) {
            RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = c.bgAccent, unselectedColor = c.iconMuted))
            Column {
                Text(font.name, style = MaterialTheme.typography.bodyMedium, color = c.textBase)
                if (!font.monospaced) {
                    Text(stringResource(Res.string.settings_font_not_mono), style = MaterialTheme.typography.bodySmall, color = c.warning.fg)
                }
            }
        }
        if (manageable) {
            OcIconButton(
                icon = Icons.Outlined.Edit,
                contentDescription = stringResource(Res.string.settings_font_rename_named, font.name),
                onClick = { onEvent(SettingsEvent.RequestRenameFont(font)) },
                tint = c.iconMuted,
                modifier = Modifier.testTag("${tag}_rename"),
            )
            OcIconButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(Res.string.settings_font_remove_named, font.name),
                onClick = { onEvent(SettingsEvent.RequestRemoveFont(font)) },
                tint = c.iconMuted,
                modifier = Modifier.testTag("${tag}_remove"),
            )
        }
    }
}

/** The preview of a picked font, what went wrong with a file, and renaming or removing a font. */
@Composable
internal fun TerminalFontDialogs(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    val dismiss = { onEvent(SettingsEvent.DismissDialog) }
    state.fontPreview?.let { preview ->
        val c = OcTheme.colors
        OcBottomSheet(onDismiss = dismiss, testTag = "settings_font_preview", dismissEnabled = !state.fontImporting) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OcSpacing.lg).padding(bottom = OcSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(OcSpacing.md),
            ) {
                Text(preview.name, style = MaterialTheme.typography.titleMedium, color = c.textBase, modifier = Modifier.semantics { heading() })
                preview.family?.let { TerminalFontSample(it, rememberSymbols(TerminalFont.Imported("", preview.bytes), state.nerdFontsFile, key = preview)) }
                if (!preview.monospaced) {
                    Text(
                        stringResource(Res.string.settings_font_not_mono_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.warning.fg,
                        modifier = Modifier.testTag("settings_font_preview_warning"),
                    )
                }
                OcButton(
                    text = stringResource(Res.string.settings_font_use),
                    onClick = { onEvent(SettingsEvent.ConfirmFont) },
                    loading = state.fontImporting,
                    modifier = Modifier.fillMaxWidth().testTag("settings_font_preview_use"),
                )
            }
        }
    }
    state.fontProblem?.let { problem ->
        OcInfoDialog(
            title = stringResource(Res.string.settings_font_problem_title),
            text = when (problem) {
                FontProblem.TooLarge -> stringResource(Res.string.settings_font_problem_size, FontFile.MAX_BYTES / (1024 * 1024))
                FontProblem.Unsupported -> stringResource(Res.string.settings_font_problem_unsupported)
                FontProblem.NoLetters -> stringResource(Res.string.settings_font_problem_letters)
                FontProblem.Unreadable -> stringResource(Res.string.settings_font_problem_unreadable)
            },
            confirmLabel = stringResource(Res.string.settings_font_problem_ok),
            onDismiss = dismiss,
            testTagPrefix = "settings_font_problem",
        )
    }
    state.renamingFont?.let { font ->
        OcTextInputDialog(
            title = stringResource(Res.string.settings_font_rename_title),
            initialValue = font.name,
            confirmLabel = stringResource(Res.string.settings_save),
            label = stringResource(Res.string.settings_rename_label),
            onConfirm = { onEvent(SettingsEvent.ConfirmRenameFont(it)) },
            onDismiss = dismiss,
            testTagPrefix = "settings_font_rename",
        )
    }
    state.removingFont?.let { font ->
        OcConfirmDialog(
            title = stringResource(Res.string.settings_font_remove_title),
            text = stringResource(Res.string.settings_font_remove_message, font.name),
            confirmLabel = stringResource(Res.string.settings_font_remove),
            destructive = true,
            onConfirm = { onEvent(SettingsEvent.ConfirmRemoveFont) },
            onDismiss = dismiss,
            testTagPrefix = "settings_font_remove",
        )
    }
}

/** Draws terminal text in [content] with [font] when it is an imported one. */
@Composable
internal fun ProvideTerminalFont(font: TerminalFont?, content: @Composable () -> Unit) {
    val family by produceState<FontFamily?>(null, font) {
        value = (font as? TerminalFont.Imported)?.let { withContext(Dispatchers.Default) { loadFontFamily(it.bytes) } }
    }
    CompositionLocalProvider(LocalTerminalFont provides family, content = content)
}

/** The Nerd Fonts of [file] as the terminal adds them to [font]; null without them. */
@Composable
private fun rememberSymbols(font: TerminalFont, file: ByteArray?, key: Any = font): FontFamily? {
    val symbols by produceState<FontFamily?>(null, key, file) {
        value = try {
            withContext(Dispatchers.Default) { file?.let { loadFontFamily(terminalSymbols(it, font.bytes())) } }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    return symbols
}

/** Letters, box drawing, a powerline bar and file icons, as the terminal shows them. Screen readers skip it. */
@Composable
internal fun TerminalFontSample(family: FontFamily, symbols: FontFamily?, modifier: Modifier = Modifier) {
    val c = OcTheme.colors
    val shape = RoundedCornerShape(OcRadius.md)
    val ansi = c.terminalAnsi
    val icon = SpanStyle(fontFamily = symbols)

    // Without the icons the terminal shows boxes; here a character every font has keeps the columns straight.
    fun glyph(symbol: String) = if (symbols != null) symbol else "?"
    Column(
        modifier
            .fillMaxWidth()
            .background(c.layer01, shape)
            .border(1.dp, c.borderMuted, shape)
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.sm)
            .clearAndSetSemantics {},
    ) {
        Text(
            buildAnnotatedString {
                append("ABC abc 0O 1lI {}[] => !=\n")
                append("┌───────────┬───────┐\n")
                fun file(symbol: String, color: Int, name: String, size: String) {
                    append("│ ")
                    withStyle(icon.copy(color = ansi[color])) { append(glyph(symbol)) }
                    append(" $name │ $size │\n")
                }
                file("\uF07B", 4, "src    ", "  4 K")
                file("\uE718", 2, "app.js ", " 12 K")
                append("└───────────┴───────┘\n")
                withStyle(SpanStyle(background = ansi[4], color = c.bgBase)) { append(" NORMAL ") }
                withStyle(icon.copy(background = c.layer03, color = ansi[4])) { append(glyph("\uE0B0")) }
                withStyle(SpanStyle(background = c.layer03)) { append(" ") }
                withStyle(icon.copy(background = c.layer03)) { append(glyph("\uE0A0")) }
                withStyle(SpanStyle(background = c.layer03)) { append(" main ") }
                withStyle(icon.copy(color = c.layer03)) { append(glyph("\uE0B0")) }
            },
            style = TextStyle(fontFamily = family, fontSize = 13.sp),
            color = c.textBase,
            softWrap = false,
        )
    }
}
