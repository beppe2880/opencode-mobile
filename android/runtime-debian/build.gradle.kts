import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

/**
 * Code-less add-on carrying the Debian root file system of the runtime companion's Debian engine.
 * The companion reads its assets after checking that both are signed with the same key, so this
 * APK has no components and no permissions. `-PdebianPayload=<dir>` (a `tools/runtime-proot`
 * payload) bundles `assets/runtime/` for one ABI: `-PdebianAbi=<abi>` picks it when the payload
 * holds several. Without a payload the APK builds empty and the companion reports Debian as
 * unavailable.
 */
val debianAbis = listOf("arm64-v8a", "x86_64")

val debianPayload: File? = (project.findProperty("debianPayload") as String?)?.takeIf { it.isNotBlank() }?.let { path ->
    file(path).also { dir ->
        require(dir.resolve("assets/runtime").isDirectory) { "debianPayload $dir has no assets/runtime/ directory" }
    }
}

val bundledAbis: List<String> = debianPayload?.let { payload -> debianAbis.filter { payload.resolve("assets/runtime/rootfs-$it.bin").isFile } }.orEmpty()
val requestedAbi: String? = (project.findProperty("debianAbi") as String?)?.takeIf { it.isNotBlank() }
val debianAbi: String? = requestedAbi?.takeIf { it in bundledAbis } ?: bundledAbis.singleOrNull()?.takeIf { requestedAbi == null }

// Checked when the add-on builds, not while configuring: a build of `:runtime` alone may pass a
// payload with several ABIs.
val debianAbiProblem: String? = when {
    debianPayload == null || debianAbi != null -> null
    requestedAbi != null -> "debianPayload $debianPayload has no rootfs-$requestedAbi.bin"
    else -> "debianPayload $debianPayload holds ${bundledAbis.ifEmpty { listOf("no") }.joinToString()} root file systems: set -PdebianAbi"
}

val appVersionName = (project.findProperty("versionName") as String?)
    ?: rootProject.file("../version.txt").takeIf { it.exists() }?.readText()?.trim()
    ?: "dev"

val appVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
    ?: appVersionName.split(".").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }
        ?.let { (major, minor, patch) -> major * 1_000_000 + minor * 1_000 + patch }
        ?.coerceAtLeast(1)
    ?: 1

// The companion only reads an add-on signed with its own key: same release signing as `:runtime`.
val releaseSigning: Map<String, String>? = run {
    val file = rootProject.file("keystore.properties")
    val props = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
    val values = mapOf(
        "storeFile" to (System.getenv("OCM_KEYSTORE_FILE") ?: props.getProperty("storeFile")),
        "storePassword" to (System.getenv("OCM_KEYSTORE_PASSWORD") ?: props.getProperty("storePassword")),
        "keyAlias" to (System.getenv("OCM_KEY_ALIAS") ?: props.getProperty("keyAlias")),
        "keyPassword" to (System.getenv("OCM_KEY_PASSWORD") ?: props.getProperty("keyPassword")),
    )
    if (values.values.all { !it.isNullOrBlank() }) values.mapValues { it.value!! } else null
}

android {
    namespace = "io.github.beppe2880.opencodemobile.runtime.debian"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.beppe2880.opencodemobile.runtime.debian"
        minSdk = 28
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (releaseSigning != null) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getValue("storeFile"))
                storePassword = releaseSigning.getValue("storePassword")
                keyAlias = releaseSigning.getValue("keyAlias")
                keyPassword = releaseSigning.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            resValue("string", "app_name", "OpenCode Runtime Debian Dev")
        }
        release {
            // Never the public debug key: without release signing the APK stays unsigned.
            signingConfig = if (releaseSigning != null) signingConfigs.getByName("release") else null
            isMinifyEnabled = false
            resValue("string", "app_name", "OpenCode Runtime Debian")
        }
    }

    sourceSets.getByName("main") {
        if (debianAbi != null) debianPayload?.let { payload -> assets.directories.add(payload.resolve("assets").path) }
    }

    androidResources {
        // The companion's start.sh drives the PRoot binaries it ships; other ABIs' files stay out.
        val excluded = listOf("start.sh") + debianAbis.filter { it != debianAbi }
            .flatMap { listOf("rootfs-$it.bin", "rootfs-$it.sha256", "packages-$it.txt") }
        ignoreAssetsPattern = (listOf("!.svn", "!.git", "!.ds_store", "!*.scc", "!CVS", "!thumbs.db", "!picasa.ini", "!*~") + excluded.map { "!$it" })
            .joinToString(":")
        // The archive is already gzip: stored as is, it streams without inflating.
        noCompress += "bin"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        resValues = true
    }
}

debianAbiProblem?.let { problem -> tasks.named("preBuild") { doFirst { throw GradleException(problem) } } }

// No code: keep the Kotlin standard library the plugin adds out of the APK.
configurations.matching { it.name.endsWith("RuntimeClasspath") && !it.name.contains("lint", ignoreCase = true) }
    .configureEach { exclude(group = "org.jetbrains.kotlin") }
