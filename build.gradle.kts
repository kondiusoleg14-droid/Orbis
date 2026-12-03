plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "app.orbis"
    compileSdk = 34
    // Один ключ подписи для всех сборок — чтобы обновления ставились поверх.
    signingConfigs {
        create("orbis") {
            storeFile = file("orbis.jks")
            storePassword = "orbis123"
            keyAlias = "orbis"
            keyPassword = "orbis123"
        }
    }
    defaultConfig {
        applicationId = "app.orbis"
        minSdk = 26
        targetSdk = 34
        versionCode = System.getenv("BUILD_NUM")?.toIntOrNull() ?: 1
        versionName = System.getenv("BUILD_ID") ?: "0.1"
    }
    buildTypes {
        debug {
            isDebuggable = false
            signingConfig = signingConfigs.getByName("orbis")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
}
