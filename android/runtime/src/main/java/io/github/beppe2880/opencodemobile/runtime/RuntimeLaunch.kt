package io.github.beppe2880.opencodemobile.runtime

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URI
import java.security.SecureRandom
import java.util.Base64
import kotlin.time.Duration

/**
 * What starts the service: `sh start.sh` with a fixed environment, in the private workspace.
 * [listenTimeout] replaces the controller's default, for a start that first extracts files.
 */
class LaunchSpec(
    val command: List<String>,
    val environment: Map<String, String>,
    val workingDirectory: File,
    val listenTimeout: Duration? = null,
)

/** The app-private directories the service sees. */
class RuntimeDirectories(
    /** nativeLibraryDir: the bundled executables and libraries (lib*.so), read-only. */
    val libraries: File,
    /** `RUNTIME_ASSETS`: the extracted `assets/runtime/` with `start.sh`, or the Debian engine's directory. */
    val assets: File,
    val home: File,
    val workspace: File,
    val temp: File,
    val cache: File,
    /** The engine's start.sh; the Debian engine keeps it apart from its writable [assets]. */
    val script: File = assets.resolve(START_SCRIPT),
) {
    fun create() = listOf(home, workspace, temp, cache).forEach { it.mkdirs() }
}

/** `/system/bin/sh <engine>/start.sh` without arguments: start.sh runs `serve --stdio --hostname 127.0.0.1 --port 0`. */
fun launchSpec(
    directories: RuntimeDirectories,
    password: String,
    shell: String = "/system/bin/sh",
    listenTimeout: Duration? = null,
): LaunchSpec {
    val home = directories.home.absolutePath
    val environment = mapOf(
        "RUNTIME_LIB_DIR" to directories.libraries.absolutePath,
        "RUNTIME_ASSETS" to directories.assets.absolutePath,
        "HOME" to home,
        "TMPDIR" to directories.temp.absolutePath,
        "XDG_CONFIG_HOME" to "$home/.config",
        "XDG_DATA_HOME" to "$home/.local/share",
        "XDG_STATE_HOME" to "$home/.local/state",
        "XDG_CACHE_HOME" to directories.cache.absolutePath,
        "SHELL" to shell,
        "PATH" to listOf(directories.assets.resolve("bin").absolutePath, directories.libraries.absolutePath, "/system/bin").joinToString(":"),
        "OPENCODE_PASSWORD" to password,
    )
    return LaunchSpec(listOf(shell, directories.script.absolutePath), environment, directories.workspace, listenTimeout)
}

const val START_SCRIPT = "start.sh"

/** A fresh secret for each launch; it lives only in memory and in the service's environment. */
fun newRuntimePassword(random: SecureRandom = SecureRandom()): String {
    val bytes = ByteArray(32).also(random::nextBytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

/**
 * The port from the line the service prints when listening, `{"url":"http://127.0.0.1:<port>"}`
 * (other fields are ignored). Anything else, including a non-loopback address, gives null.
 */
fun parseListeningPort(line: String): Int? {
    val json = runCatching { Json.parseToJsonElement(line.trim()) }.getOrNull() as? JsonObject ?: return null
    val url = (json["url"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    if (uri.scheme != "http" || uri.host !in LOOPBACK_HOSTS) return null
    return uri.port.takeIf { it in 1..65535 }
}

/**
 * Reads [stream] up to the listening line and returns its port, or null when the output ends or
 * [maxLines] lines pass without one. Lines longer than [maxLineBytes] are skipped unparsed.
 */
fun readListeningPort(stream: InputStream, maxLineBytes: Int = 64 * 1024, maxLines: Int = 1_000): Int? {
    val line = ByteArrayOutputStream()
    var overflow = false
    repeat(maxLines) {
        while (true) {
            val byte = stream.read()
            if (byte < 0) return if (overflow) null else parseListeningPort(line.toString(Charsets.UTF_8.name()))
            if (byte == '\n'.code) break
            if (line.size() < maxLineBytes) line.write(byte) else overflow = true
        }
        if (!overflow) parseListeningPort(line.toString(Charsets.UTF_8.name()))?.let { return it }
        line.reset()
        overflow = false
    }
    return null
}

private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost")
