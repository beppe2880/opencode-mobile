// Code shared by the Android app and the iOS app: root navigation, the app shell and the
// ViewModel bindings. On iOS it is linked as the `Shared` framework used by iosApp.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "io.github.beppe2880.opencodemobile.shared"
        compileSdk = 37
        minSdk = 26
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
        androidResources { enable = true }
        withHostTest {}
        withDeviceTest { instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core:ui"))
            api(project(":core:mvi"))
            api(project(":core:domain"))
            implementation(project(":core:api"))
            // The offline demo's in-memory data layer reuses a few data and network helpers.
            implementation(project(":core:data"))
            implementation(project(":core:network"))
            implementation(project(":feature:connect"))
            implementation(project(":feature:sessions"))
            implementation(project(":feature:chat"))
            implementation(project(":feature:settings"))
            implementation(project(":feature:terminal"))
            implementation(project(":feature:files"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.material3)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.compose.components.resources)
            implementation(libs.jb.navigation.compose)
            implementation(libs.jb.lifecycle.runtime.compose)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            // Keeps the AndroidX patch releases newer than the one JetBrains' navigation maps to.
            implementation(libs.androidx.navigation.compose)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.junit)
            implementation(libs.androidx.test.runner)
            implementation(libs.androidx.activity.compose)
            implementation(libs.koin.android)
            implementation(libs.okhttp.mockwebserver)
        }
    }
}

compose.resources {
    packageOfResClass = "io.github.beppe2880.opencodemobile.shared.resources"
    generateResClass = always
}
