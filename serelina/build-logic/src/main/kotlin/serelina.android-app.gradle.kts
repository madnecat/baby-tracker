// L'app Android (clients/android). Kotlin est fourni par le plugin d'Android lui-même (AGP 9).
import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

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
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}
