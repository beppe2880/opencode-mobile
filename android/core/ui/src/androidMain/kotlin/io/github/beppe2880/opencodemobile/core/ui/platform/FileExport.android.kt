package io.github.beppe2880.opencodemobile.core.ui.platform

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Serves the files of [FileExport] and [rememberMediaFiles] to the apps they are handed to. */
internal class OcExportFileProvider : FileProvider()

internal const val EXPORT_CACHE = "oc-exports"
internal const val EXPORT_LIFETIME_MS = 24 * 60 * 60 * 1000L

/** The gallery folder of saved images, under Pictures. */
private const val GALLERY_FOLDER = "OpenCode"

@Composable
actual fun rememberFileExport(): FileExport {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Only the path of the file waiting for its place enters saved state.
    val pending = rememberSaveable { mutableStateOf<String?>(null) }
    val waiting = remember { arrayOfNulls<CompletableDeferred<Boolean>>(1) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val target = result.data?.data.takeIf { result.resultCode == Activity.RESULT_OK }
        val path = pending.value
        pending.value = null
        val done = waiting[0]
        waiting[0] = null
        if (path == null) {
            done?.complete(false)
            return@rememberLauncherForActivityResult
        }
        // Copied here, not by the waiting call: after a recreation nobody waits but the file is still saved.
        scope.launch {
            try {
                if (target != null) {
                    withContext(Dispatchers.IO) {
                        File(path).inputStream().use { input ->
                            checkNotNull(context.contentResolver.openOutputStream(target)).use { input.copyTo(it) }
                        }
                    }
                }
                done?.complete(target != null)
            } catch (e: Exception) {
                done?.completeExceptionally(e)
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { File(path).parentFile?.deleteRecursively() }
            }
        }
    }
    return remember(context, save) {
        object : FileExport {
            override val canSave = true

            override suspend fun share(files: List<ExportFile>) {
                require(files.isNotEmpty())
                handOff(context, files) { uris ->
                    val clip = clipOf(context, uris)
                    val target = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
                        type = files.map { it.mime }.distinct().singleOrNull() ?: "*/*"
                        clipData = clip
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris.single()) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                    }
                    context.startActivity(Intent.createChooser(target, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }

            override suspend fun copyImage(file: ExportFile) {
                handOff(context, listOf(file)) { uris ->
                    checkNotNull(context.getSystemService(ClipboardManager::class.java)).setPrimaryClip(clipOf(context, uris))
                }
            }

            override suspend fun saveToGallery(file: ExportFile): Boolean {
                // Before Android 10 the gallery needs a storage permission: the user picks a place instead.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return saveFile(file)
                withContext(Dispatchers.IO) { insertImage(context, file) }
                return true
            }

            override suspend fun saveFile(file: ExportFile): Boolean {
                val local = withContext(Dispatchers.IO) { writeExport(context, listOf(file)).single() }
                val done = CompletableDeferred<Boolean>()
                waiting[0]?.complete(false)
                waiting[0] = done
                pending.value = local.absolutePath
                try {
                    save.launch(
                        Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = file.mime
                            putExtra(Intent.EXTRA_TITLE, file.name)
                        },
                    )
                } catch (e: Exception) {
                    pending.value = null
                    waiting[0] = null
                    withContext(NonCancellable + Dispatchers.IO) { local.parentFile?.deleteRecursively() }
                    throw e
                }
                return done.await()
            }
        }
    }
}

/** Writes [files] to a folder of their own, cleared after a day, and hands their URIs to [use]. */
private suspend fun handOff(context: Context, files: List<ExportFile>, use: (List<Uri>) -> Unit) {
    val written = withContext(Dispatchers.IO) { writeExport(context, files) }
    var handedOff = false
    try {
        use(written.map { FileProvider.getUriForFile(context, "${context.packageName}.oc-exports", it) })
        handedOff = true
    } finally {
        // Recipients may still be reading after the sheet closes, or paste after the app exits.
        if (!handedOff) withContext(Dispatchers.IO + NonCancellable) { written.first().parentFile?.deleteRecursively() }
    }
}

private fun writeExport(context: Context, files: List<ExportFile>): List<File> {
    val root = File(context.cacheDir, EXPORT_CACHE)
    val cutoff = System.currentTimeMillis() - EXPORT_LIFETIME_MS
    root.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
    val folder = File(root, UUID.randomUUID().toString())
    check(folder.mkdirs())
    return files.map { File(folder, it.name).apply { writeBytes(it.bytes) } }
}

private fun clipOf(context: Context, uris: List<Uri>): ClipData = ClipData.newUri(context.contentResolver, "", uris.first()).apply {
    uris.drop(1).forEach { addItem(ClipData.Item(it)) }
}

@androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
private fun insertImage(context: Context, file: ExportFile) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
        put(MediaStore.Images.Media.MIME_TYPE, file.mime)
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + GALLERY_FOLDER)
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = checkNotNull(resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values))
    try {
        checkNotNull(resolver.openOutputStream(uri)).use { it.write(file.bytes) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } catch (e: Exception) {
        resolver.delete(uri, null, null)
        throw e
    }
}
