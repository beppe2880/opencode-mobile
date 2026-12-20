package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcButtonVariant
import io.github.beppe2880.opencodemobile.core.ui.components.OcChip
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.components.OcSwitchRow
import io.github.beppe2880.opencodemobile.core.ui.platform.ExportFile
import io.github.beppe2880.opencodemobile.core.ui.platform.FileExport
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberFileExport
import io.github.beppe2880.opencodemobile.core.ui.platform.rememberTextClipboard
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_appearance
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_code
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_code_copied
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_copy_code
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_copy_image
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_dark
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_failed
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_image_copied
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_light
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_png
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_preparing
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_save_file
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_save_gallery
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_saved
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_saved_gallery
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_share
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_svg
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_mermaid_export_transparent
import io.github.beppe2880.opencodemobile.core.ui.theme.OcColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcDarkColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcLightColors
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What the export sheet of a diagram can do. */
internal enum class MermaidExportAction(val format: MermaidExportFormat?) {
    SharePng(MermaidExportFormat.Png),
    SavePng(MermaidExportFormat.Png),
    CopyPng(MermaidExportFormat.Png),
    ShareSvg(MermaidExportFormat.Svg),
    SaveSvg(MermaidExportFormat.Svg),
    CopyCode(null),
}

/** How an export ended; the share sheet needs no message. */
internal enum class MermaidExportOutcome { Shared, ImageCopied, CodeCopied, SavedToGallery, Saved, Cancelled, Failed }

/**
 * The colors of an exported diagram: the app's theme when it is already [dark] or light as asked,
 * otherwise the app's own palette of the other mode.
 */
internal fun mermaidExportColors(theme: OcColors, dark: Boolean): OcColors = when {
    theme.isDark == dark -> theme
    dark -> OcDarkColors
    else -> OcLightColors
}

/** The request of [action]'s file: the diagram in [colors], on their background unless [transparent]. */
internal fun mermaidExportRequest(source: String, format: MermaidExportFormat, colors: OcColors, transparent: Boolean) = MermaidExportRequest(
    source = source,
    theme = mermaidConfig(colors),
    format = format,
    background = if (transparent) null else cssColor(mermaidBackground(colors)),
)

/**
 * Runs [action] for the diagram [source] of [type]: draws its file with [draw] and hands it to
 * [files], or copies the code with [copyText]. A file that cannot be drawn is [MermaidExportOutcome.Failed];
 * errors of the platform are thrown.
 */
internal suspend fun runMermaidExport(
    action: MermaidExportAction,
    source: String,
    type: String,
    colors: OcColors,
    transparent: Boolean,
    draw: suspend (MermaidExportRequest) -> ByteArray?,
    files: FileExport,
    copyText: suspend (String) -> Unit,
): MermaidExportOutcome {
    val format = action.format
    if (format == null) {
        copyText(source)
        return MermaidExportOutcome.CodeCopied
    }
    val bytes = draw(mermaidExportRequest(source, format, colors, transparent)) ?: return MermaidExportOutcome.Failed
    val file = ExportFile(mermaidExportName(type, format), format.mime, format.uniformType, bytes)
    return when (action) {
        MermaidExportAction.SharePng, MermaidExportAction.ShareSvg -> {
            files.share(listOf(file))
            MermaidExportOutcome.Shared
        }
        MermaidExportAction.CopyPng -> {
            files.copyImage(file)
            MermaidExportOutcome.ImageCopied
        }
        MermaidExportAction.SavePng -> if (files.saveToGallery(file)) MermaidExportOutcome.SavedToGallery else MermaidExportOutcome.Cancelled
        MermaidExportAction.SaveSvg -> if (files.saveFile(file)) MermaidExportOutcome.Saved else MermaidExportOutcome.Cancelled
        MermaidExportAction.CopyCode -> error("Handled above")
    }
}

private fun MermaidExportOutcome.message(): StringResource? = when (this) {
    MermaidExportOutcome.ImageCopied -> Res.string.oc_mermaid_export_image_copied
    MermaidExportOutcome.CodeCopied -> Res.string.oc_mermaid_export_code_copied
    MermaidExportOutcome.SavedToGallery -> Res.string.oc_mermaid_export_saved_gallery
    MermaidExportOutcome.Saved -> Res.string.oc_mermaid_export_saved
    MermaidExportOutcome.Failed -> Res.string.oc_mermaid_export_failed
    MermaidExportOutcome.Shared, MermaidExportOutcome.Cancelled -> null
}

/**
 * The export sheet of a diagram: light or dark colors (the app's mode first) on their background
 * or a transparent one, then PNG, SVG and the Mermaid code. The share sheet closes it; copies and
 * saves say so in it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MermaidExportSheet(source: String, type: String, onDismiss: () -> Unit) {
    val renderer = rememberMermaidRenderer()
    val files = rememberFileExport()
    val clipboard = rememberTextClipboard()
    val theme = OcTheme.colors
    var dark by rememberSaveable { mutableStateOf(theme.isDark) }
    var transparent by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<StringResource?>(null) }
    val scope = rememberCoroutineScope()

    fun run(action: MermaidExportAction) {
        if (busy) return
        busy = true
        status = if (action.format != null) Res.string.oc_mermaid_export_preparing else null
        scope.launch {
            val outcome = try {
                runMermaidExport(action, source, type, mermaidExportColors(theme, dark), transparent, renderer::export, files, clipboard::setText)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                MermaidExportOutcome.Failed
            } finally {
                busy = false
            }
            status = outcome.message()
            if (outcome == MermaidExportOutcome.Shared) onDismiss()
        }
    }

    OcBottomSheet(onDismiss = onDismiss, testTag = "markdown_mermaid_export_sheet") {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = OcSpacing.lg)) {
            Text(
                stringResource(Res.string.oc_mermaid_export),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = OcSpacing.gutter),
            )
            OcSectionHeader(stringResource(Res.string.oc_mermaid_export_appearance), Modifier.padding(top = OcSpacing.sm))
            Row(
                Modifier.padding(horizontal = OcSpacing.gutter).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
            ) {
                ExportLook(Res.string.oc_mermaid_export_light, Icons.Outlined.LightMode, !dark, "markdown_mermaid_export_light") { dark = false }
                ExportLook(Res.string.oc_mermaid_export_dark, Icons.Outlined.DarkMode, dark, "markdown_mermaid_export_dark") { dark = true }
            }
            OcSwitchRow(
                title = stringResource(Res.string.oc_mermaid_export_transparent),
                checked = transparent,
                onCheckedChange = { transparent = it },
                modifier = Modifier.testTag("markdown_mermaid_export_transparent"),
            )
            ExportSection(Res.string.oc_mermaid_export_png) {
                ExportButton(Res.string.oc_mermaid_export_share, Icons.Outlined.Share, !busy, "markdown_mermaid_export_png_share") {
                    run(MermaidExportAction.SharePng)
                }
                if (files.canSave) {
                    ExportButton(Res.string.oc_mermaid_export_save_gallery, Icons.Outlined.SaveAlt, !busy, "markdown_mermaid_export_png_save") {
                        run(MermaidExportAction.SavePng)
                    }
                }
                ExportButton(Res.string.oc_mermaid_export_copy_image, Icons.Outlined.ContentCopy, !busy, "markdown_mermaid_export_png_copy") {
                    run(MermaidExportAction.CopyPng)
                }
            }
            ExportSection(Res.string.oc_mermaid_export_svg) {
                ExportButton(Res.string.oc_mermaid_export_share, Icons.Outlined.Share, !busy, "markdown_mermaid_export_svg_share") {
                    run(MermaidExportAction.ShareSvg)
                }
                if (files.canSave) {
                    ExportButton(Res.string.oc_mermaid_export_save_file, Icons.Outlined.SaveAlt, !busy, "markdown_mermaid_export_svg_save") {
                        run(MermaidExportAction.SaveSvg)
                    }
                }
            }
            ExportSection(Res.string.oc_mermaid_export_code) {
                ExportButton(Res.string.oc_mermaid_export_copy_code, Icons.Outlined.ContentCopy, !busy, "markdown_mermaid_export_copy_code") {
                    run(MermaidExportAction.CopyCode)
                }
            }
            Text(
                status?.let { stringResource(it) }.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = OcTheme.colors.textMuted,
                modifier = Modifier
                    .padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("markdown_mermaid_export_status"),
            )
        }
    }
}

@Composable
private fun ExportLook(label: StringResource, icon: ImageVector, selected: Boolean, tag: String, onClick: () -> Unit) {
    OcChip(
        text = stringResource(label),
        onClick = onClick,
        selected = selected,
        leadingIcon = icon,
        modifier = Modifier
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            }
            .testTag(tag),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportSection(title: StringResource, buttons: @Composable () -> Unit) {
    OcSectionHeader(stringResource(title), Modifier.padding(top = OcSpacing.xs))
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter),
        horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(OcSpacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { buttons() }
}

@Composable
private fun ExportButton(text: StringResource, icon: ImageVector, enabled: Boolean, tag: String, onClick: () -> Unit) {
    OcButton(
        text = stringResource(text),
        onClick = onClick,
        variant = OcButtonVariant.Secondary,
        enabled = enabled,
        leadingIcon = icon,
        compact = true,
        modifier = Modifier.testTag(tag),
    )
}
