// PonyDroidOS: modified (package, SDK 36, no flavours, no Compose)
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    id("kotlin-parcelize")
}

android {
    namespace = "com.dimowner.audiorecorder"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.ponydroidos.recorder"
        minSdk = 26
        targetSdk = 36
        versionCode = 954
        versionName = "2.6.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        getByName("debug") {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // PonyDroidOS: the look our own apps share (Kisekae themes, key bar)
    sourceSets.getByName("main") {
        java.srcDir("../../../device/PonyLook/core")
        res.srcDir("../../../device/PonyLook/res")
    }
    buildFeatures {
        buildConfig = true
    }
    packaging {
        resources.excludes.addAll(
            listOf(
                "META-INF/LICENSE.md",
                "META-INF/LICENSE-notice.md",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST",
            )
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// junit:junit:4.12 leaks into the main runtime classpath as a transitive dependency
// (e.g. via exoplayer-core). AGP's consistent-resolution then enforces {strictly 4.12}
// on the androidTest classpath, conflicting with the 4.13.2 required by assertThrows.
// Forcing 4.13.2 everywhere aligns both classpaths and removes the conflict.
configurations.all {
    resolutionStrategy {
        force("junit:junit:4.13.2")
        force("org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0")
    }
}

dependencies {
    ksp(libs.androidx.room.compiler)
    ksp(libs.hilt.android.compiler)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.timber)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.hilt.android)
    implementation(libs.jaudiotagger)
    implementation(libs.mp4parser.muxer)
    implementation(libs.androidx.media)
    // PonyDroidOS: Compose, media3, gson, viewpager2, splashscreen and the test libraries removed.
}
