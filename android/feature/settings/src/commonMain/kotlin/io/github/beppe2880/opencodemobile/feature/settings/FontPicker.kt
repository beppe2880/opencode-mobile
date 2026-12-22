package io.github.beppe2880.opencodemobile.feature.settings

import androidx.compose.runtime.Composable

/**
 * Opens the system's file picker for a font. [onPicked] gets the name of the file and what it
 * holds, null when it cannot be read; nothing when no file is picked. A file over the size limit
 * of fonts is read only a little past it, enough to tell.
 */
@Composable
internal expect fun rememberFontPicker(onPicked: (name: String, bytes: ByteArray?) -> Unit): () -> Unit
