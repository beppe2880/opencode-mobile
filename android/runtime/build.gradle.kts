import java.util.Properties
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

/**
 * Experimental companion that runs the OpenCode service on the phone under its own UID, away
 * from the client's saved server credentials. The service binaries are not in the repository:
 * `-PruntimePayload=<dir>` bundles `<dir>/jniLibs/<abi>/lib*.so` and `<dir>/assets/runtime/`
 * (with `start.sh`). Without a payload the APK builds and reports the runtime as unavailable.
 */
val runtimePayload: File? = (project.findProperty("runtimePayload") as String?)?.takeIf { it.isNotBlank() }?.let { path ->
    file(path).also { dir ->
        require(dir.resolve("assets/runtime/start.sh").isFile) { "runtimePayload $dir has no assets/runtime/start.sh" }
        require(dir.resolve("jniLibs").isDirectory) { "runtimePayload $dir has no jniLibs/<abi>/ directory" }
    }
}

/**
 * `-PdebianPayload=<dir>` (a `tools/runtime-proot` payload) adds the second engine: its PRoot
 * libraries go to jniLibs, where they can run under W^X, its `start.sh`, manifest and licenses to
 * `assets/runtime-debian/`, and its root file system to `assets/debian-rootfs/`.
 */
val debianPayload: File? = (project.findProperty("debianPayload") as String?)?.takeIf { it.isNotBlank() }?.let { path ->
    file(path).also { dir ->
        require(dir.resolve("assets/runtime/start.sh").isFile) { "debianPayload $dir has no assets/runtime/start.sh" }
        require(dir.resolve("jniLibs").isDirectory) { "debianPayload $dir has no jniLibs/<abi>/ directory" }
    }
}

/**
 * `-PruntimeAbi=<abi>` keeps only that ABI's files from both payloads, for one APK per ABI as
 * release CI builds them. Without it the APK carries every ABI the payloads hold.
 */
val runtimeAbi: String? = (project.findProperty("runtimeAbi") as String?)?.takeIf { it.isNotBlank() }?.also { abi ->
    require(abi in listOf("arm64-v8a", "x86_64")) { "runtimeAbi must be arm64-v8a or x86_64, not $abi" }
}

val appVersionName = (project.findProperty("versionName") as String?)
    ?: rootProject.file("../version.txt").takeIf { it.exists() }?.readText()?.trim()
    ?: "dev"

val appVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
    ?: appVersionName.split(".").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }
        ?.let { (major, minor, patch) -> major * 1_000_000 + minor * 1_000 + patch }
        ?.coerceAtLeast(1)
    ?: 1

// The control permission is signature-protected: the companion must be signed with the client's
// key, so it reads the same release signing as `:app` (environment or keystore.properties). Debug
// builds use the shared debug key like `:app`'s.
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
    namespace = "io.github.beppe2880.opencodemobile.runtime"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.beppe2880.opencodemobile.runtime"
        minSdk = 29
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        runtimeAbi?.let { abi -> ndk { abiFilters += abi } }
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
            buildConfigField("String", "CLIENT_PACKAGE", "\"io.github.beppe2880.opencodemobile.debug\"")
            manifestPlaceholders["clientPackage"] = "io.github.beppe2880.opencodemobile.debug"
            resValue("string", "app_name", "OpenCode Runtime Dev")
        }
        release {
            // Never the public debug key: without release signing the APK stays unsigned.
            signingConfig = if (releaseSigning != null) signingConfigs.getByName("release") else null
            // Keeps only what the screen uses of Compose and the icons.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            buildConfigField("String", "CLIENT_PACKAGE", "\"io.github.beppe2880.opencodemobile\"")
            manifestPlaceholders["clientPackage"] = "io.github.beppe2880.opencodemobile"
            resValue("string", "app_name", "OpenCode Runtime")
        }
    }

    sourceSets.getByName("main") {
        runtimePayload?.let { payload ->
            jniLibs.directories.add(payload.resolve("jniLibs").path)
            assets.directories.add(payload.resolve("assets").path)
        }
        debianPayload?.let { payload -> jniLibs.directories.add(payload.resolve("jniLibs").path) }
    }

    // The default pattern drops dotfiles and `_*` directories, which service payloads contain.
    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:!CVS:!thumbs.db:!picasa.ini:!*~"
        // The Debian archive is already gzip: stored as is, it streams without inflating.
        noCompress += "bin"
    }

    packaging {
        jniLibs {
            // Executables ship as lib*.so and run from nativeLibraryDir: keep them extracted and unstripped.
            useLegacyPackaging = true
            keepDebugSymbols += "**/*.so"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        resValues = true
    }
}

/** Copies the Debian engine's start script, manifest and licenses to `runtime-debian/`, its archives to `debian-rootfs/`. */
abstract class StageDebianEngine @Inject constructor(private val files: FileSystemOperations) : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val rootfs: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun stage() {
        files.sync {
            from(sources) { into("runtime-debian") }
            // Apart from the script, which is copied out of the APK as a whole.
            from(rootfs) { into("debian-rootfs") }
            into(outputDir)
        }
    }
}

debianPayload?.let { payload ->
    val stage = tasks.register<StageDebianEngine>("stageDebianEngine") {
        sources.from(fileTree(payload.resolve("assets/runtime")) { include("start.sh", "manifest.json", "licenses/**") })
        val abi = runtimeAbi ?: "*"
        rootfs.from(fileTree(payload.resolve("assets/runtime")) { include("rootfs-$abi.bin", "rootfs-$abi.sha256", "packages-$abi.txt") })
        outputDir.set(layout.buildDirectory.dir("generated/debianEngine"))
    }
    androidComponents.onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(stage, StageDebianEngine::outputDir)
    }
}

dependencies {
    // The client's design system: the companion looks like the app it belongs to.
    implementation(project(":core:ui"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
