/*
 * Ashutool - root toolkit for custom ROMs
 * Copyright (C) 2026 Ashutosh Nishad
 * Telegram: @ashutosh_07x (https://t.me/ashutosh_07x)
 *
 * Free software under the GNU GPL v3.0 or later, with the attribution terms in NOTICE.
 * Keep this header and the author credit in every copy and modified version.
 */

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes from the environment, so no key is ever stored in the repository.
// Without a key the release build is signed with the debug key, so it installs but is only a community build.
val keystorePath: String? = System.getenv("KEYSTORE_PATH")

android {
    namespace = "com.ashu.ashutool"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ashu.ashutool"
        minSdk = 26
        targetSdk = 34
        versionCode = 16
        versionName = "4.5.0"
        // SHA-256 of the author's signing certificate. Set it when building the official release, see README.
        // Left empty, the app reports itself as a community build.
        buildConfigField("String", "CERT_SHA256", "\"${System.getenv("CERT_SHA256") ?: ""}\"")
    }
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            // Shrinks and renames the code, which also makes the app harder to take apart and repackage
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (keystorePath != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    lint {
        checkReleaseBuilds = false
    }
    // Smaller APK: only English strings from the libraries, no dependency info blob, no metadata files nobody reads
    androidResources {
        localeFilters += listOf("en")
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "/META-INF/*.kotlin_module.bak",
                "/kotlin/**", "DebugProbesKt.bin", "kotlin-tooling-metadata.json"
            )
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // The Dynamic Island keeps the touch area of its window as small as the island, through a hidden Android call
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")

    implementation(platform("androidx.compose:compose-bom:2026.02.01"))
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.github.topjohnwu.libsu:core:6.0.0")
}
