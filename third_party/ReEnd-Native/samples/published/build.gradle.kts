plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.selios.reend.samples.published"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.selios.reend.samples.published"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    buildTypes { release { isMinifyEnabled = false } }
}

dependencies {
    // Consumidor externo real: resuelve los AAR publicados en Maven Local.
    implementation(platform("com.selios.reend:reend-bom:0.1.0"))
    implementation("com.selios.reend:reend-components")
    implementation("com.selios.reend:reend-patterns")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
