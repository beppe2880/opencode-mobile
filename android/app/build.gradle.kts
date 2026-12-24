import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/** `version.txt` at the repository root is bumped by release-please; `-PversionName` overrides it. */
val appVersionName = (project.findProperty("versionName") as String?)
    ?: rootProject.file("../version.txt").takeIf { it.exists() }?.readText()?.trim()
    ?: "dev"

/** 1.2.3 -> 1002003 (up to 999 minor and patch versions), always higher than the release before. */
val appVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
    ?: appVersionName.split(".").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 3 }
        ?.let { (major, minor, patch) -> major * 1_000_000 + minor * 1_000 + patch }
        ?.coerceAtLeast(1)
    ?: 1

/**
 * Release signing from `OCM_KEYSTORE_*` environment variables (CI) or a gitignored
 * `android/keystore.properties` (storeFile, storePassword, keyAlias, keyPassword).
 * Without either, release builds fall back to the debug key and are only for local testing.
 */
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

// In CI a release or nightly build must never fall back to the public debug key: users could not
// update from such an APK to properly signed ones.
if (System.getenv("CI") != null && releaseSigning == null &&
    gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) || it.contains("Nightly", ignoreCase = true) }
) {
    error("Release signing is incomplete: set all OCM_KEYSTORE_* / OCM_KEY_* variables.")
}

/**
 * The companion app that runs an OpenCode server on the phone, controlled by the `github` build
 * (src/github). Its debug build pairs with this app's debug build, like the application ids.
 */
val runtimeApplicationId = "io.github.beppe2880.opencodemobile.runtime"

fun com.android.build.api.dsl.ApplicationBuildType.runtimeCompanion(applicationId: String, available: Boolean = true) {
    manifestPlaceholders["runtimeApplicationId"] = applicationId
    buildConfigField("String", "RUNTIME_APPLICATION_ID", "\"$applicationId\"")
    buildConfigField("boolean", "HAS_THIS_DEVICE", available.toString())
}

/**
 * Nightly builds (`githubNightly`, nightly.yml) are named `<version.txt>-nightly.<build>+<commit>`,
 * where the build is the number of commits on `main`: it only grows, so it is also the version
 * code of the nightly app. CI passes `-PnightlyBuild` and `-PnightlyCommit`; local builds ask git.
 */
val nightlyBuild: Provider<String> = providers.gradleProperty("nightlyBuild")
    .orElse(providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }.standardOutput.asText.map { it.trim() })
val nightlyCommit: Provider<String> = providers.gradleProperty("nightlyCommit")
    .orElse(providers.exec { commandLine("git", "rev-parse", "--short=7", "HEAD") }.standardOutput.asText.map { it.trim() })

android {
    namespace = "io.github.beppe2880.opencodemobile"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.beppe2880.opencodemobile"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "ASSISTANT_URL", "\"\"")
        // Offers the features in beta, off until turned on in Settings; `-PbetaFeatures=false` hides their switch too.
        buildConfigField("boolean", "BETA_FEATURES", (project.findProperty("betaFeatures") != "false").toString())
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
            runtimeCompanion("$runtimeApplicationId.debug")
            // `-PfakeData=true` starts directly in the offline demo.
            buildConfigField("boolean", "USE_FAKE_DATA", (project.findProperty("fakeData") == "true").toString())
            // `-PassistantUrl=http://10.0.2.2:4358` sends "Ask AI" to tools/fake-ai-providers instead of the real ones.
            buildConfigField("String", "ASSISTANT_URL", "\"${project.findProperty("assistantUrl") ?: ""}\"")
            resValue("string", "app_name", "OpenCode Mobile Dev")
        }
        release {
            signingConfig = signingConfigs.getByName(if (releaseSigning != null) "release" else "debug")
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("boolean", "USE_FAKE_DATA", "false")
            runtimeCompanion(runtimeApplicationId)
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            resValue("string", "app_name", "OpenCode Mobile")
        }
        // What `:benchmark` measures: the release code and R8, signed with the debug key,
        // installed beside the real app and started in the offline demo so runs need no server.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            applicationIdSuffix = ".benchmark"
            buildConfigField("boolean", "USE_FAKE_DATA", "true")
        }
        // The nightly build of `main`: release code and signing, installed beside the stable app
        // with its own name and icon, and updated from the rolling `nightly` pre-release. The
        // runtime companion accepts only the stable app, so This device is left out.
        create("nightly") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            applicationIdSuffix = ".nightly"
            runtimeCompanion(runtimeApplicationId, available = false)
            resValue("string", "app_name", "OpenCode Mobile Nightly")
        }
    }
    // Where the app is published. `github`, the APK attached to GitHub releases, downloads and
    // installs its own updates. `play`, the App Bundle for Google Play, has none of that code nor
    // the install permission: Play allows updates only through Play. Their sources are in
    // src/github and src/play; the same signing key lets users switch between the two.
    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            isDefault = true
        }
        create("play") {
            dimension = "distribution"
        }
    }
    // The benchmark and nightly build types have no sources of their own: they compile the release ones.
    sourceSets.getByName("benchmark").kotlin.directories.add("src/release/java")
    sourceSets.getByName("nightly").kotlin.directories.add("src/release/java")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
}

androidComponents {
    // Nightly builds are only published as GitHub APKs, which update themselves.
    beforeVariants(selector().withBuildType("nightly").withFlavor("distribution" to "play")) { it.enable = false }
    onVariants(selector().withBuildType("nightly")) { variant ->
        // A local copy: the configuration cache cannot keep references to the script.
        val base = appVersionName
        variant.outputs.forEach { output ->
            output.versionName.set(nightlyBuild.zip(nightlyCommit) { build, commit -> "$base-nightly.$build+$commit" })
            output.versionCode.set(nightlyBuild.map { it.toInt() })
        }
    }
}

dependencies {
    implementation(project(":core:ui"))
    implementation(project(":core:mvi"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:api"))
    implementation(project(":feature:connect"))
    implementation(project(":feature:sessions"))
    implementation(project(":feature:chat"))
    implementation(project(":feature:settings"))
    implementation(project(":shared"))
    // Link parsing for the in-memory fake data module.
    implementation(project(":core:network"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.compose.components.resources)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// With flavors the variant tasks are `lintGithubDebug`, `testPlayDebugUnitTest`, ...: the usual
// entry points (CI, AGENTS.md) check both builds, so neither is skipped unnoticed.
tasks.register("testDebugUnitTest") { dependsOn("testGithubDebugUnitTest", "testPlayDebugUnitTest") }
tasks.register("lintDebug") { dependsOn("lintGithubDebug", "lintPlayDebug") }
tasks.register("lintRelease") { dependsOn("lintGithubRelease", "lintPlayRelease") }

// Both builds share the debug application id; the GitHub one is what contributors install.
tasks.register("installDebug") { dependsOn("installGithubDebug") }
