package io.github.beppe2880.opencodemobile.feature.files.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import io.github.beppe2880.opencodemobile.feature.files.LocalFile

@Composable
internal actual fun DocumentPreview(file: LocalFile, onFailed: () -> Unit, modifier: Modifier) {
    LaunchedEffect(file) { onFailed() }
}
