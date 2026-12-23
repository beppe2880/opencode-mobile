package io.github.beppe2880.opencodemobile.runtime

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.GZIPOutputStream
import kotlin.time.Duration.Companion.seconds

class ClaudeAgentTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val directory by lazy { temp.root.resolve("claude-agent") }
    private val sdk = tarball("package/README.md" to "read me", "package/sdk.mjs" to "export {}", "package/LICENSE.md" to "terms")
    private val binary = tarball("package/claude" to "x".repeat(200_000))
    private var changes = 0

    @After
    fun tearDown() = scope.cancel()

    private fun agent(sdkBytes: ByteArray = sdk, freeSpace: Long = Long.MAX_VALUE): ClaudeAgent {
        val packages = listOf(
            ClaudePackage("sdk", sha512(sdk), setOf("sdk.mjs", "LICENSE.md")),
            ClaudePackage("binary", sha512(binary), setOf("claude")),
        )
        val served = mapOf("sdk" to sdkBytes, "binary" to binary)
        return ClaudeAgent(
            directory,
            packages,
            scope,
            open = { url -> served.getValue(url).let { ClaudeAgent.Download(it.size.toLong(), it.inputStream()) } },
            freeSpace = { freeSpace },
            onChanged = { changes++ },
        )
    }

    private fun ClaudeAgent.finish(): ClaudeAgentState = runBlocking {
        install()
        withTimeout(10.seconds) { state.first { it !is ClaudeAgentState.Downloading && it != ClaudeAgentState.Installing } }
    }

    @Test
    fun `installs only the wanted files and is still there after a restart`() {
        assertEquals(ClaudeAgentState.Installed, agent().finish())

        assertEquals(setOf("claude", "sdk.mjs", "LICENSE.md"), directory.list()!!.toSet())
        assertTrue(directory.resolve("claude").canExecute())
        assertEquals(200_000, directory.resolve("claude").length())
        assertEquals(ClaudeAgentState.Installed, agent().state.value)
    }

    @Test
    fun `a package that does not match its checksum installs nothing`() {
        val changed = tarball("package/sdk.mjs" to "export { evil }", "package/LICENSE.md" to "terms")

        assertEquals(ClaudeAgentState.Failed, agent(sdkBytes = changed).finish())

        assertFalse(directory.exists())
        assertFalse(temp.root.resolve("claude-agent.new").exists())
        assertEquals(0, changes)
    }

    @Test
    fun `without enough space nothing is downloaded`() {
        assertEquals(ClaudeAgentState.NoSpace, agent(freeSpace = 1_000).finish())
        assertFalse(directory.exists())
    }

    @Test
    fun `free space is read even before the directories exist`() {
        val nested = temp.root.resolve("home/not/yet/claude-agent")
        val agent = ClaudeAgent(nested, listOf(ClaudePackage("sdk", "", setOf("sdk.mjs"))), scope, open = { throw IOException("offline") })

        assertEquals(ClaudeAgentState.Failed, agent.finish())
    }

    @Test
    fun `removing deletes the files`() {
        val agent = agent()
        agent.finish()

        agent.remove()

        assertEquals(ClaudeAgentState.Missing, agent.state.value)
        assertFalse(directory.exists())
    }

    @Test
    fun `entries outside the package are ignored and a cut archive fails`() {
        val target = temp.newFolder("target")
        val tar = tar("../sdk.mjs" to "bad", "package/../sdk.mjs" to "bad", "package/sdk.mjs" to "good")

        assertEquals(setOf("sdk.mjs"), extractPackage(tar.inputStream(), setOf("sdk.mjs"), target))
        assertEquals("good", target.resolve("sdk.mjs").readText())
        assertTrue(runCatching { extractPackage(tar.copyOf(700).inputStream(), setOf("sdk.mjs"), target) }.exceptionOrNull() is IOException)
    }

    @Test
    fun `packages exist only for the cpus claude code supports`() {
        assertEquals(2, ClaudeAgent.packages("arm64-v8a").size)
        assertEquals(2, ClaudeAgent.packages("x86_64").size)
        assertTrue(ClaudeAgent.packages(null).isEmpty())
        assertTrue(ClaudeAgent.packages("arm64-v8a").all { it.url.startsWith("https://registry.npmjs.org/@anthropic-ai/") })
    }

    private fun sha512(bytes: ByteArray) = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-512").digest(bytes))

    private fun tarball(vararg files: Pair<String, String>) =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(tar(*files)) } }.toByteArray()

    private fun tar(vararg files: Pair<String, String>) = ByteArrayOutputStream().also { out ->
        for ((name, content) in files) {
            val header = ByteArray(512)
            name.toByteArray().copyInto(header)
            "%011o".format(content.length).toByteArray().copyInto(header, 124)
            header[156] = '0'.code.toByte()
            out.write(header)
            out.write(content.toByteArray())
            out.write(ByteArray((512 - content.length % 512) % 512))
        }
        out.write(ByteArray(1024))
    }.toByteArray()
}
