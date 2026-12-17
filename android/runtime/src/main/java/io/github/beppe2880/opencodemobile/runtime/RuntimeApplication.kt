package io.github.beppe2880.opencodemobile.runtime

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** Owns the process-wide [controller]; it lives as long as the app process. */
class RuntimeApplication : Application() {

    val controller: RuntimeController by lazy {
        val extractor = PayloadExtractor(File(applicationInfo.sourceDir), filesDir.resolve("runtime"))
        val libraries = File(applicationInfo.nativeLibraryDir)
        RuntimeController(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
            isBundled = { extractor.isBundled() && libraries.listFiles { file -> file.name.endsWith(".so") }.orEmpty().isNotEmpty() },
            prepare = { password ->
                val directories = RuntimeDirectories(
                    libraries = libraries,
                    assets = extractor.extract(),
                    home = filesDir.resolve("home"),
                    workspace = filesDir.resolve("workspace"),
                    temp = cacheDir.resolve("tmp"),
                    cache = cacheDir.resolve("xdg"),
                )
                directories.create()
                launchSpec(directories, password)
            },
        )
    }
}

val android.content.Context.runtimeController: RuntimeController get() = (applicationContext as RuntimeApplication).controller
