package io.github.beppe2880.opencodemobile.runtime

import android.app.Application
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.minutes

/** Owns the process-wide [controller] and engine state; they live as long as the app process. */
class RuntimeApplication : Application() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val libraries by lazy { File(applicationInfo.nativeLibraryDir) }
    private val nativePayload by lazy { PayloadExtractor(File(applicationInfo.sourceDir), filesDir.resolve("runtime")) }
    private val debianScript by lazy {
        PayloadExtractor(File(applicationInfo.sourceDir), filesDir.resolve("runtime-debian"), PayloadExtractor.DEBIAN_PREFIX)
    }

    private val preferences by lazy { getSharedPreferences("runtime", MODE_PRIVATE) }

    /** The service was started and not stopped by the user since, whatever ended it. */
    val wanted: Boolean get() = preferences.getBoolean(KEY_WANTED, false)

    /** The guided setup offered Claude Agent and the user passed. */
    var claudeSkipped: Boolean
        get() = preferences.getBoolean(KEY_CLAUDE_SKIPPED, false)
        set(value) = preferences.edit { putBoolean(KEY_CLAUDE_SKIPPED, value) }

    /** Debian, a full Linux with Git over HTTPS and apt, is recommended as soon as its add-on is there. */
    val engines: EnginePreference by lazy {
        EnginePreference.from(preferences) {
            if (debianBundled && debianAddon.check() is DebianAddon.Available) RuntimeEngine.DEBIAN else RuntimeEngine.NATIVE
        }
    }

    val debianAddon by lazy { InstalledDebianAddon(this, BuildConfig.DEBIAN_PACKAGE, DebianAddon.abiOf(System.getProperty("os.arch"))) }

    /** The Debian engine's private directory; null on a CPU it does not support. */
    val debianFiles: DebianFiles? by lazy { debianAddon.abi?.let { DebianFiles(filesDir.resolve("debian"), it) } }

    val debian by lazy {
        DebianPreparation(
            files = debianFiles,
            addon = debianAddon::check,
            openArchive = debianAddon::openArchive,
            archiveLength = debianAddon::archiveLength,
            freeSpace = { filesDir.usableSpace },
        )
    }

    val nativeBundled: Boolean by lazy { nativePayload.isBundled() && libraries.resolve("libbun.so").isFile }

    /** This build carries the Debian engine; the add-on with the root file system may still be missing. */
    val debianBundled: Boolean by lazy { debianScript.isBundled() && libraries.resolve("libproot.so").isFile }

    /** Optional and proprietary: downloaded from Anthropic only when the user asks. A running Debian picks it up by restarting. */
    val claudeAgent: ClaudeAgent by lazy {
        ClaudeAgent(
            directory = filesDir.resolve("home/.local/share/opencode-runtime/claude-agent"),
            packages = ClaudeAgent.packages(debianAddon.abi),
            scope = scope,
            onChanged = { if (launchedEngine == RuntimeEngine.DEBIAN) controller.restart() },
        )
    }

    /** The engine of the current or last launch. */
    @Volatile
    var launchedEngine: RuntimeEngine? = null
        private set

    /** A Debian launch may be preparing, running or stopping: its files must stay. */
    fun debianInUse(): Boolean {
        val status = controller.status.value
        val active = status == RuntimeStatus.Starting || status is RuntimeStatus.Running || status == RuntimeStatus.Stopping
        return active && (launchedEngine == RuntimeEngine.DEBIAN || engines.engine.value == RuntimeEngine.DEBIAN)
    }

    val controller: RuntimeController by lazy {
        RuntimeController(
            scope = scope,
            isBundled = { nativeBundled || debianBundled },
            prepare = ::prepare,
            onWanted = { wanted -> preferences.edit { putBoolean(KEY_WANTED, wanted) } },
        ).also { controller ->
            scope.launch {
                controller.status.collect { status ->
                    when (status) {
                        is RuntimeStatus.Running -> debian.finish(cleanUp = launchedEngine == RuntimeEngine.DEBIAN)
                        RuntimeStatus.Stopped, RuntimeStatus.Error -> debian.finish(cleanUp = false)
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun prepare(password: String): LaunchSpec {
        engines.refresh()
        val engine = engines.engine.value
        launchedEngine = engine
        debian.clear()
        val home = filesDir.resolve("home")
        val workspace = filesDir.resolve("workspace")
        val temp = cacheDir.resolve("tmp")
        return when (engine) {
            RuntimeEngine.NATIVE -> {
                if (!nativeBundled) throw IOException("The native engine is not bundled")
                val directories = RuntimeDirectories(libraries, nativePayload.extract(), home, workspace, temp, cacheDir.resolve("xdg"))
                directories.create()
                launchSpec(directories, password)
            }
            RuntimeEngine.DEBIAN -> {
                if (!debianBundled) throw IOException("The Debian engine is not bundled")
                val extracting = debian.prepare()
                val files = debianFiles ?: throw IOException("The Debian engine does not support this CPU")
                // Both engines run the same OpenCode version and share home, workspace and data; the
                // cache keeps downloaded packages, whose native parts differ between Bionic and glibc.
                val directories = RuntimeDirectories(
                    libraries = libraries,
                    assets = files.dir,
                    home = home,
                    workspace = workspace,
                    temp = temp,
                    cache = cacheDir.resolve("xdg-debian"),
                    script = debianScript.extract().resolve(START_SCRIPT),
                )
                directories.create()
                launchSpec(directories, password, listenTimeout = if (extracting) DEBIAN_FIRST_START else null)
            }
        }
    }

    private companion object {
        const val KEY_WANTED = "wanted"
        const val KEY_CLAUDE_SKIPPED = "claude_skipped"

        /** start.sh verifies and extracts the root file system before the service listens. */
        val DEBIAN_FIRST_START = 10.minutes
    }
}

val android.content.Context.runtimeApplication: RuntimeApplication get() = applicationContext as RuntimeApplication

val android.content.Context.runtimeController: RuntimeController get() = runtimeApplication.controller
