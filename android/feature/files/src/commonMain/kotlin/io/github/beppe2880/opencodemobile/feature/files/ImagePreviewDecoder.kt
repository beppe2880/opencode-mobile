package io.github.beppe2880.opencodemobile.feature.files

import androidx.compose.ui.graphics.ImageBitmap

/** Cap the decoded preview independently of the size of the encoded file. */
internal const val MAX_PREVIEW_SIDE = 2048

internal expect fun decodeImagePreview(bytes: ByteArray): ImageBitmap?
