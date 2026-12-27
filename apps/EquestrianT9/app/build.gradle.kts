// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 PonyDroidOS
plugins { id("com.android.application") }

android {
    namespace = "org.ponydroidos.equestrian"
    compileSdk = 36
    defaultConfig {
        applicationId = "org.ponydroidos.equestrian"
        minSdk = 30
        targetSdk = 30
        // Also the version of the word database: it has to stay above Traditional T9 v65.0's 1671.
        versionCode = 1703
        versionName = "1.0"
    }
    buildFeatures { buildConfig = true }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    // the look our own apps share (Kisekae themes)
    sourceSets.getByName("main") {
        java.srcDir("../../../device/PonyLook/core")
        res.srcDir("../../../device/PonyLook/res")
    }
    androidResources { noCompress += listOf("zip", "dict") }
    lint { checkReleaseBuilds = false }
}
dependencies { compileOnly("androidx.annotation:annotation-jvm:1.9.1") { isTransitive = false } }
tasks.withType<JavaCompile>().configureEach { options.compilerArgs.addAll(listOf("-Xmaxerrs", "400")) }
