package io.github.beppe2880.opencodemobile.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The checksum lookup of [AndroidUpdateInstaller]: what a SHA256SUMS file lists for an asset. */
class AndroidUpdateInstallerTest {

    private val apk = "a".repeat(64)
    private val mapping = "B".repeat(64)
    private val sums = """
        $apk  OpenCode-Mobile-v0.23.0.apk
        $mapping *mapping-v0.23.0.txt
    """.trimIndent()

    @Test
    fun `an asset listed with two spaces`() {
        assertEquals(apk, checksumOf(sums, "OpenCode-Mobile-v0.23.0.apk"))
    }

    @Test
    fun `an asset listed with a star, in any letter case`() {
        assertEquals(mapping, checksumOf(sums, "mapping-v0.23.0.txt"))
    }

    @Test
    fun `an asset that is not listed has no checksum`() {
        assertNull(checksumOf(sums, "Other.apk"))
        assertNull(checksumOf("", "OpenCode-Mobile-v0.23.0.apk"))
        assertNull(checksumOf("not a sums file", "OpenCode-Mobile-v0.23.0.apk"))
    }

    @Test
    fun `the kept APK is named after its version and back`() {
        assertEquals("update-0.23.0.apk", updateApkName("0.23.0"))
        assertEquals("0.23.0", versionOfUpdateApk("update-0.23.0.apk"))
        assertEquals("1.0.0-kmp", versionOfUpdateApk(updateApkName("1.0.0-kmp")))
    }

    @Test
    fun `other files in the update directory are not the kept APK`() {
        // The partial file of a download in progress, and the name the asset itself has.
        assertNull(versionOfUpdateApk("update-0.23.0.apk.part"))
        assertNull(versionOfUpdateApk("OpenCode-Mobile-v0.23.0.apk"))
        assertNull(versionOfUpdateApk("update-.apk"))
        assertNull(versionOfUpdateApk("SHA256SUMS"))
    }
}
