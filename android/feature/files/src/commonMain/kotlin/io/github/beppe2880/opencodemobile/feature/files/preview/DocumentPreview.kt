package io.github.beppe2880.opencodemobile.feature.files.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.feature.files.LocalFile

/**
 * The document in the system's viewer, only where
 * [io.github.beppe2880.opencodemobile.core.domain.systemShowsDocuments]. [onFailed] when it cannot show the file.
 */
@Composable
internal expect fun DocumentPreview(file: LocalFile, onFailed: () -> Unit, modifier: Modifier = Modifier)
