import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
val releaseProps = Properties().apply {
    val f = rootProject.file("release.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val appVersionCode = releaseProps.getProperty("APP_VERSION_CODE")?.toIntOrNull() ?: 22
val appVersionName = System.getenv("RELEASE_VERSION_NAME")?.takeIf { it.isNotBlank() }
    ?: releaseProps.getProperty("APP_VERSION_NAME")?.takeIf { it.isNotBlank() }
    ?: "1.2"
val appCodename = System.getenv("RELEASE_CODENAME")?.takeIf { it.isNotBlank() }
    ?: releaseProps.getProperty("APP_CODENAME")?.takeIf { it.isNotBlank() }
    ?: "Clean Frame"
val appCodenameEsc = appCodename.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.aifu.animewidget"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.aifu.animewidget"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "APP_CODENAME", "\"$appCodenameEsc\"")
    }
    signingConfigs {
        create("release") {
            val ksPath = System.getenv("KEYSTORE_PATH") ?: "release.jks"
            storeFile = file(ksPath)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
