// L'app Android (clients/android). Kotlin est fourni par le plugin d'Android lui-même (AGP 9).
import org.gradle.accessors.dm.LibrariesForLibs

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val libs = the<LibrariesForLibs>()

android {
    compileSdk { version = release(ANDROID_COMPILE_SDK) { minorApiLevel = ANDROID_COMPILE_SDK_MINOR } }
    defaultConfig {
        minSdk = ANDROID_MIN_SDK
        targetSdk = ANDROID_COMPILE_SDK
    }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(ANDROID_JVM_TARGET.target)
        targetCompatibility = JavaVersion.toVersion(ANDROID_JVM_TARGET.target)
    }
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
    compilerOptions {
        jvmTarget = ANDROID_JVM_TARGET
        allWarningsAsErrors = true
    }
}
