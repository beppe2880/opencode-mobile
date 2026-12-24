package io.github.beppe2880.opencodemobile.runtime

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.EOFException
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.GZIPInputStream

/** One npm package: [sha512] is the integrity the registry publishes, [files] what is kept of `package/`. */
class ClaudePackage(val url: String, val sha512: String, val files: Set<String>)

sealed interface ClaudeAgentState {
    data object Missing : ClaudeAgentState

    /** Bytes of the large package; [total] is 0 while connecting. */
    data class Downloading(val received: Long = 0, val total: Long = 0) : ClaudeAgentState

    /** Everything is downloaded and checked: putting it in place. */
    data object Installing : ClaudeAgentState
    data object Installed : ClaudeAgentState
    data object Failed : ClaudeAgentState
    data object NoSpace : ClaudeAgentState
}

/**
 * Claude Agent for the Debian engine: Anthropic's SDK and Claude Code, which are proprietary, so this
 * app does not carry them. When the user asks, they are downloaded from Anthropic's packages on the
 * npm registry into [directory], at the versions this OpenCode was built for, and kept only when
 * they match [packages]' checksums. start.sh points OpenCode to them on the next start.
 */
class ClaudeAgent(
    private val directory: File,
    private val packages: List<ClaudePackage>,
    private val scope: CoroutineScope,
    private val open: (String) -> Download = ::download,
    private val freeSpace: () -> Long = { directory.parentFile?.usableSpace ?: 0 },
    private val onChanged: () -> Unit = {},
) {
    class Download(val length: Long, val stream: InputStream)

    private val staging = File(directory.path + ".new")
    private val _state = MutableStateFlow(if (installed()) ClaudeAgentState.Installed else ClaudeAgentState.Missing)
    val state: StateFlow<ClaudeAgentState> = _state.asStateFlow()
    private var job: Job? = null
    private val busy: Boolean get() = _state.value.let { it is ClaudeAgentState.Downloading || it == ClaudeAgentState.Installing }

    @Synchronized
    fun install() {
        if (packages.isEmpty() || busy || _state.value == ClaudeAgentState.Installed) return
        _state.value = ClaudeAgentState.Downloading()
        job = scope.launch {
            try {
                // The free space of a missing directory reads as zero.
                directory.parentFile?.mkdirs()
                if (freeSpace() < REQUIRED_SPACE) {
                    _state.value = ClaudeAgentState.NoSpace
                    return@launch
                }
                staging.deleteRecursively()
                staging.mkdirs()
                packages.forEachIndexed { index, item ->
                    var shown = 0L
                    fetch(item) { received, total ->
                        ensureActive()
                        // The last package holds nearly all the bytes.
                        if (index == packages.lastIndex && total > 0 && (received - shown >= PROGRESS_STEP || received == total)) {
                            shown = received
                            _state.value = ClaudeAgentState.Downloading(received, total)
                        }
                    }
                }
                _state.value = ClaudeAgentState.Installing
                directory.deleteRecursively()
                if (!staging.renameTo(directory) || !installed()) throw IOException("Cannot install Claude Agent")
                _state.value = ClaudeAgentState.Installed
                onChanged()
            } catch (e: CancellationException) {
                staging.deleteRecursively()
                _state.value = ClaudeAgentState.Missing
                throw e
            } catch (_: IOException) {
                staging.deleteRecursively()
                _state.value = ClaudeAgentState.Failed
            }
        }
    }

    /** Stops a download, or deletes what was installed; the sign-in, kept by Claude Code in the home, stays. */
    @Synchronized
    fun remove() {
        if (busy) {
            job?.cancel()
            return
        }
        val existed = installed()
        directory.deleteRecursively()
        _state.value = ClaudeAgentState.Missing
        if (existed) onChanged()
    }

    private fun installed() = directory.resolve(BINARY).isFile && directory.resolve(SDK).isFile

    private fun fetch(item: ClaudePackage, progress: (received: Long, total: Long) -> Unit) {
        val download = open(item.url)
        download.stream.use { raw ->
            val digest = MessageDigest.getInstance("SHA-512")
            val counted = object : FilterInputStream(raw) {
                private var count = 0L
                private val single = ByteArray(1)
                override fun read(): Int = if (read(single, 0, 1) < 0) -1 else single[0].toInt() and 0xff
                override fun read(buffer: ByteArray, offset: Int, length: Int): Int = super.read(buffer, offset, length).also { read ->
                    if (read <= 0) return@also
                    digest.update(buffer, offset, read)
                    count += read
                    progress(count, download.length)
                }
            }
            val found = extractPackage(GZIPInputStream(counted, BLOCK), item.files, staging)
            // Whatever follows the archive's end counts for the checksum too.
            val rest = ByteArray(BLOCK)
            while (counted.read(rest, 0, rest.size) >= 0) continue
            if (Base64.getEncoder().encodeToString(digest.digest()) != item.sha512) throw IOException("Checksum mismatch")
            if (found != item.files) throw IOException("Incomplete package")
        }
    }

    companion object {
        const val BINARY = "claude"
        const val SDK = "sdk.mjs"
        const val TERMS_URL = "https://code.claude.com/docs/en/legal-and-compliance"
        private const val BLOCK = 64 * 1024
        private const val PROGRESS_STEP = 512L * 1024

        /** Both packages unpacked, about 270 MB, with some room left. */
        private const val REQUIRED_SPACE = 400L * 1024 * 1024
        private const val VERSION = "0.3.301"
        private const val REGISTRY = "https://registry.npmjs.org/@anthropic-ai"

        /** The version `tools/runtime-bionic` builds OpenCode against; empty on a CPU without Claude Code. */
        fun packages(abi: String?): List<ClaudePackage> {
            val (name, sha512) = when (abi) {
                "arm64-v8a" ->
                    "claude-agent-sdk-linux-arm64" to "Uqjy+YD6ImvelrFs7WHRMboT3BqknGLrDSdiejDqzFk62TZZOqIH9OFHyiyvHexoO31CpDEcn+d7LB+SgpNurA=="
                "x86_64" ->
                    "claude-agent-sdk-linux-x64" to "V0zrxg59pBSp6PXPD70m/nRwUApKM/q5SJdeHq2ZAn7mcAr/GIBRoBEAIrA2kOAK9EkIyjKNKkrwuOVeyId/lA=="
                else -> return emptyList()
            }
            return listOf(
                ClaudePackage(
                    "$REGISTRY/claude-agent-sdk/-/claude-agent-sdk-$VERSION.tgz",
                    "mAe4zIFRL9BejcFHQVc+D0gxrMR/7mDt5GgdekfWB2DNWZebHoeGhgP2R3rZ/BcEZnW10nSGV2IwWyywwZw83Q==",
                    setOf(SDK, "LICENSE.md"),
                ),
                ClaudePackage("$REGISTRY/$name/-/$name-$VERSION.tgz", sha512, setOf(BINARY)),
            )
        }

        private fun download(url: String): Download {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                connection.disconnect()
                throw IOException("HTTP ${connection.responseCode}")
            }
            return Download(connection.contentLengthLong, connection.inputStream)
        }
    }
}

/**
 * Copies the regular files `package/<name>` with a name in [names] from the npm tarball [tar] to
 * [target] and returns the names found. Nothing else is written, so no entry can leave [target].
 */
internal fun extractPackage(tar: InputStream, names: Set<String>, target: File): Set<String> {
    val found = mutableSetOf<String>()
    val header = ByteArray(512)
    val buffer = ByteArray(64 * 1024)
    while (true) {
        if (!readBlock(tar, header) || header.all { it == 0.toByte() }) return found
        val path = text(header, 0, 100)
        val size = text(header, 124, 12).trim().toLongOrNull(8) ?: throw IOException("Unsupported archive entry")
        val regular = header[156] == '0'.code.toByte() || header[156] == 0.toByte()
        val name = path.removePrefix("package/").takeIf { regular && path.startsWith("package/") && it in names }
        val output = name?.let { target.resolve(it).outputStream() }
        try {
            var left = size
            while (left > 0) {
                val read = tar.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (read < 0) throw EOFException()
                output?.write(buffer, 0, read)
                left -= read
            }
        } finally {
            output?.close()
        }
        if (name != null) {
            if (name == ClaudeAgent.BINARY) target.resolve(name).setExecutable(true, true)
            found += name
        }
        val padding = ((512 - size % 512) % 512).toInt()
        if (padding > 0 && !readBlock(tar, ByteArray(padding))) throw EOFException()
    }
}

/** Fills [block]; false at the end of the stream before its first byte. */
private fun readBlock(input: InputStream, block: ByteArray): Boolean {
    var filled = 0
    while (filled < block.size) {
        val read = input.read(block, filled, block.size - filled)
        if (read < 0) if (filled == 0) return false else throw EOFException()
        filled += read
    }
    return true
}

private fun text(block: ByteArray, offset: Int, length: Int): String {
    val end = (offset until offset + length).firstOrNull { block[it] == 0.toByte() } ?: (offset + length)
    return String(block, offset, end - offset, Charsets.UTF_8)
}
