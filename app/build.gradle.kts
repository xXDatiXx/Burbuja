import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
// La clave de firma vive fuera del repositorio. Sin ella se usa la de pruebas y también compila.
val signingFile = File(System.getProperty("user.home"), ".config/burbuja/firma.properties")
val ownKey = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use(::load) }

android {
    namespace = "app.burbuja"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "app.burbuja"
        minSdk = 33
        targetSdk = 36
        versionCode = 15
        versionName = "1.2"
    }
    signingConfigs {
        if (ownKey.isNotEmpty()) create("burbuja") {
            storeFile = file(ownKey.getProperty("archivo"))
            storePassword = ownKey.getProperty("clave")
            keyAlias = ownKey.getProperty("alias")
            keyPassword = ownKey.getProperty("clave")
        }
    }
    // La licencia de la tipografía viaja dentro de la app.
    sourceSets["main"].assets.directories.add("../licenses")
    buildTypes {
        val key = signingConfigs.findByName("burbuja") ?: signingConfigs.getByName("debug")
        // Misma firma en ambas, para pasar de una a otra sin perder permisos.
        debug { signingConfig = key }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = key
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.activity:activity-compose:1.13.1")
    testImplementation("junit:junit:4.13.2")
}
