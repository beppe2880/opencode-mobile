import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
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
            buildConfigField("String", "CLIENT_PACKAGE", "\"io.github.beppe2880.opencodemobile.debug\"")
            manifestPlaceholders["clientPackage"] = "io.github.beppe2880.opencodemobile.debug"
            resValue("string", "app_name", "OpenCode Runtime Dev")
        }
        release {
            // Never the public debug key: without release signing the APK stays unsigned.
            signingConfig = if (releaseSigning != null) signingConfigs.getByName("release") else null
            isMinifyEnabled = false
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
    }

    // The default pattern drops dotfiles and `_*` directories, which service payloads contain.
    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:!CVS:!thumbs.db:!picasa.ini:!*~"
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

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
