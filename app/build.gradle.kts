plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.group12.vela"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.group12.vela"
        // 26 = Android 8.0. Raise this only if the SonoStar SDK asks for a higher minimum.
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    // ---------------------------------------------------------------------------------------
    // SonoStar / Sonoptek ultrasound SDK.
    // Copy every .aar and .jar from the vendor demo's  app/libs  folder into this project's
    // app/libs  folder and press "Sync Now". Nothing else needs to change: the app looks the
    // SDK up at run time and falls back to the built-in simulated probe when it is not there.
    // ---------------------------------------------------------------------------------------
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar", "*.jar"))))

    // Libraries the SDK's own screen is built on. A local .aar cannot bring its own
    // dependencies, so if the vendor demo's app/build.gradle lists an "implementation" line
    // that is missing here, copy that line in below.
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.android.material:material:1.12.0")

    // Vela's own screens (Jetpack Compose). The BOM line picks matching versions of the
    // Compose libraries listed under it.
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Unit tests for the pure-Kotlin logic (frame analysis, guidance, IMU maths, sizing).
    testImplementation("junit:junit:4.13.2")
}
