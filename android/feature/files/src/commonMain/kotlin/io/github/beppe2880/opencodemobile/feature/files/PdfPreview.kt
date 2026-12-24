package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcEmptyState
import io.github.beppe2880.opencodemobile.core.ui.platform.cachedMediaPath
import io.github.beppe2880.opencodemobile.core.ui.theme.OcRadius
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.files.resources.Res
import io.github.beppe2880.opencodemobile.feature.files.resources.pdf_damaged_message
import io.github.beppe2880.opencodemobile.feature.files.resources.pdf_damaged_title
import io.github.beppe2880.opencodemobile.feature.files.resources.pdf_page
import io.github.beppe2880.opencodemobile.feature.files.resources.pdf_protected_message
import io.github.beppe2880.opencodemobile.feature.files.resources.pdf_protected_title
import org.jetbrains.compose.resources.stringResource

/** Why a PDF has no pages to show. */
internal enum class PdfProblem { Damaged, Protected }

/** The page in the middle of the screen, from 1, out of [count]. */
internal data class PdfPosition(val page: Int, val count: Int)

/**
 * The pages of the PDF at [path] in one vertical list, drawn by the system's own renderer as they come
 * into view: pinch or double-tap zooms, dragging scrolls.
 */
@Composable
internal expect fun PdfPages(
    path: String,
    bottomPadding: Dp,
    onPosition: (PdfPosition) -> Unit,
    onProblem: (PdfProblem) -> Unit,
    modifier: Modifier = Modifier,
)

@Composable
internal fun PdfPreview(file: LocalFile, bottomPadding: Dp) = key(file.uri) {
    val path = cachedMediaPath(file.uri)
    var problem by remember { mutableStateOf(if (path == null) PdfProblem.Damaged else null) }
    var position by remember { mutableStateOf<PdfPosition?>(null) }
    Box(Modifier.fillMaxSize().background(OcTheme.colors.bgDeep)) {
        when (problem) {
            PdfProblem.Damaged -> OcEmptyState(
                icon = Icons.Outlined.PictureAsPdf,
                title = stringResource(Res.string.pdf_damaged_title),
                message = stringResource(Res.string.pdf_damaged_message),
                modifier = Modifier.align(Alignment.Center).testTag("pdf_damaged"),
            )
            PdfProblem.Protected -> OcEmptyState(
                icon = Icons.Outlined.Lock,
                title = stringResource(Res.string.pdf_protected_title),
                message = stringResource(Res.string.pdf_protected_message),
                modifier = Modifier.align(Alignment.Center).testTag("pdf_protected"),
            )
            null -> {
                if (path != null) PdfPages(path, bottomPadding, { position = it }, { problem = it }, Modifier.fillMaxSize().testTag("pdf_pages"))
                position?.takeIf { it.count > 1 }?.let { PageLabel(it, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPadding + OcSpacing.md)) }
            }
        }
    }
}

@Composable
private fun PageLabel(position: PdfPosition, modifier: Modifier) {
    // Dark in every theme, as pages are white in every theme.
    val c = OcTheme.colors
    Text(
        text = stringResource(Res.string.pdf_page, position.page, position.count),
        style = MaterialTheme.typography.labelMedium,
        color = if (c.isDark) c.textBase else c.textInverse,
        modifier = modifier
            .clip(RoundedCornerShape(OcRadius.lg))
            .background((if (c.isDark) c.bgBase else c.bgInverse).copy(alpha = 0.85f))
            .padding(horizontal = OcSpacing.md, vertical = OcSpacing.xs)
            .testTag("pdf_position"),
    )
}
