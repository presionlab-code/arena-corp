import java.util.Properties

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
        versionCode = 12
        versionName = "0.3.0"
    }
    buildFeatures { compose = true; buildConfig = true }
    // La llave de PresionLAB vive solo en esta computadora (~/Llaves), nunca en el repositorio.
    val llave = file(System.getProperty("user.home") + "/Llaves/presionlab-apps.properties")
    if (llave.exists()) {
        val k = Properties().apply { llave.inputStream().use { load(it) } }
        signingConfigs.create("presionlab") {
            storeFile = llave.resolveSibling(k.getProperty("archivo")); storePassword = k.getProperty("clave")
            keyAlias = k.getProperty("alias"); keyPassword = k.getProperty("clave")
        }
    }
    // Sin la llave el APK sale sin firmar, y publicar.sh no lo deja pasar.
    buildTypes { release { signingConfig = signingConfigs.findByName("presionlab") } }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.13.0")
}
