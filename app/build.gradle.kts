plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.presionlab.arenacorp"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "com.presionlab.arenacorp"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "0.2.8"
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes { release { signingConfig = signingConfigs.getByName("debug") } }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.0")
}
