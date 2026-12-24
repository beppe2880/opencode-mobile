package io.github.beppe2880.opencodemobile.core.ui.platform

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
actual fun rememberMediaFiles(onSaved: () -> Unit, onFailed: () -> Unit): (MediaFile, MediaFileAction) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = rememberUpdatedState(onSaved)
    val failed = rememberUpdatedState(onFailed)
    // Only the path of the file waiting for its place enters saved state.
    val pending = rememberSaveable { mutableStateOf<String?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val target = result.data?.data.takeIf { result.resultCode == Activity.RESULT_OK }
        val path = pending.value
        pending.value = null
        if (path != null && target != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        File(path).inputStream().use { input ->
                            checkNotNull(context.contentResolver.openOutputStream(target)).use { input.copyTo(it) }
                        }
                    }
                    saved.value()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed.value()
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) { File(path).parentFile?.deleteRecursively() }
                }
            }
        }
    }
    return { file, action ->
        scope.launch {
            try {
                val local = withContext(Dispatchers.IO) { exportCopy(context, file) }
                when (action) {
                    MediaFileAction.Save -> {
                        pending.value = local.absolutePath
                        save.launch(
                            Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = file.mime.ifBlank { "application/octet-stream" }
                                putExtra(Intent.EXTRA_TITLE, local.name)
                            },
                        )
                    }
                    MediaFileAction.Share, MediaFileAction.Open -> {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.oc-exports", local)
                        val type = file.mime.ifBlank { "application/octet-stream" }
                        val intent = if (action == MediaFileAction.Open) {
                            Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
                        } else {
                            Intent(Intent.ACTION_SEND).apply {
                                this.type = type
                                putExtra(Intent.EXTRA_STREAM, uri)
                            }
                        }
                        intent.clipData = ClipData.newRawUri(local.name, uri)
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        // The system asks which app when there are several, and fails when there is none; a chooser would open empty.
                        val start = if (action == MediaFileAction.Open) intent else Intent.createChooser(intent, null)
                        if (context !is Activity) start.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(start)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed.value()
            }
        }
    }
}

/** A copy of [file] named for other apps, in a folder of its own that is cleared after a day. */
private fun exportCopy(context: Context, file: MediaFile): File {
    val root = File(context.cacheDir, EXPORT_CACHE)
    val cutoff = System.currentTimeMillis() - EXPORT_LIFETIME_MS
    root.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
    val folder = File(root, UUID.randomUUID().toString())
    check(folder.mkdirs())
    val target = File(folder, mediaFileName(file.name, file.mime))
    val cached = cachedMediaPath(file.uri)
    if (cached != null) File(cached).copyTo(target) else target.writeBytes(inlineMediaBytes(file.uri))
    return target
}
