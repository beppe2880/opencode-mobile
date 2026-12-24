package io.github.beppe2880.opencodemobile.feature.settings

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import io.github.beppe2880.opencodemobile.core.domain.fonts.FontFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

@Composable
internal actual fun rememberFontPicker(onPicked: (name: String, bytes: ByteArray?) -> Unit): () -> Unit {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picked by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val (name, bytes) = withContext(Dispatchers.IO) { resolver.fileName(uri) to resolver.readFont(uri) }
                picked(name, bytes)
            }
        }
    }
    return remember(launcher) {
        {
            try {
                // Any type: many phones do not know the one of fonts and would grey them out.
                launcher.launch(arrayOf("*/*"))
            } catch (_: ActivityNotFoundException) {
                picked("", null)
            }
        }
    }
}

private fun ContentResolver.readFont(uri: Uri): ByteArray? = try {
    openInputStream(uri)?.use { input ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (output.size() <= FontFile.MAX_BYTES) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
        }
        output.toByteArray()
    }
} catch (_: IOException) {
    null
} catch (_: RuntimeException) {
    // Whatever the app that provides the file throws, such as a SecurityException.
    null
}

private fun ContentResolver.fileName(uri: Uri): String = try {
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
} catch (_: RuntimeException) {
    null
} ?: uri.lastPathSegment.orEmpty()
