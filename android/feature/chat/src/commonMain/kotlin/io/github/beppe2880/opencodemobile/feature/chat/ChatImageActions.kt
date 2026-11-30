package io.github.beppe2880.opencodemobile.feature.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.beppe2880.opencodemobile.core.ui.components.OcBottomSheet
import io.github.beppe2880.opencodemobile.core.ui.resources.oc_copied
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.chat.resources.Res
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_actions
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_copy
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_export_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_failed
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_image_loading
import io.github.beppe2880.opencodemobile.feature.chat.resources.chat_running_share
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import io.github.beppe2880.opencodemobile.core.ui.resources.Res as UiRes

/**
 * The full-screen viewer of the chat: its ⋮ button opens Copy and Share for the image on screen
 * (images of the transcript only). Selecting several images happens in the transcript.
 */
@Composable
internal fun ChatImagePreview(
    preview: ImagePreview,
    onEvent: (ChatEvent) -> Unit,
    onExportImages: suspend (List<PreviewImage>, ImageExportMode) -> Unit,
) {
    var menuIndex by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var exportFailed by remember { mutableStateOf(false) }
    val viewerSnackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copied = stringResource(UiRes.string.oc_copied)

    fun dismissMenu() {
        menuIndex = null
        exportFailed = false
    }

    fun runExport(index: Int, mode: ImageExportMode) {
        val image = preview.images.getOrNull(index) ?: return
        if (busy || image.dataUri == null || image.failed) return
        busy = true
        exportFailed = false
        scope.launch {
            try {
                onExportImages(listOf(image), mode)
                dismissMenu()
                if (mode == ImageExportMode.Copy) launch { viewerSnackbar.showSnackbar(copied) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                exportFailed = true
            } finally {
                busy = false
            }
        }
    }

    ImagePreviewDialog(
        preview = preview,
        onPage = { onEvent(ChatEvent.PreviewPage(it)) },
        onDismiss = { if (!busy) onEvent(ChatEvent.ClosePreview) },
        onActions = { page ->
            exportFailed = false
            menuIndex = page
        },
    ) {
        SnackbarHost(viewerSnackbar, Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing))
    }
    val menuPage = menuIndex
    if (menuPage != null) {
        val image = preview.images[menuPage]
        val ready = !busy && !image.failed && image.dataUri != null
        OcBottomSheet(onDismiss = { if (!busy) dismissMenu() }, testTag = "chat_image_actions_sheet") {
            Column(Modifier.fillMaxWidth().padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.md)) {
                Text(stringResource(Res.string.chat_image_actions), style = MaterialTheme.typography.titleMedium)
                val status = when {
                    exportFailed -> stringResource(Res.string.chat_image_export_failed)
                    image.failed -> stringResource(Res.string.chat_image_failed)
                    image.dataUri == null -> stringResource(Res.string.chat_image_loading)
                    else -> null
                }
                if (status != null) Text(status, style = MaterialTheme.typography.bodySmall, color = OcTheme.colors.textMuted)
                ImageActionButton(Res.string.chat_image_copy, "chat_image_copy", ready) { runExport(menuPage, ImageExportMode.Copy) }
                ImageActionButton(Res.string.chat_running_share, "chat_image_share", ready) { runExport(menuPage, ImageExportMode.Share) }
            }
        }
    }
}

@Composable
private fun ImageActionButton(text: StringResource, tag: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick, Modifier.fillMaxWidth().testTag(tag), enabled = enabled) {
        Text(stringResource(text), modifier = Modifier.fillMaxWidth())
    }
}
