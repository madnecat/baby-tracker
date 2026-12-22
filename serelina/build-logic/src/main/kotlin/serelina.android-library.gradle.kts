// La cible Android d'un module Kotlin Multiplatform (clients/ui).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
}

kotlin {
    android {
        compileSdk { version = release(ANDROID_COMPILE_SDK) { minorApiLevel = ANDROID_COMPILE_SDK_MINOR } }
        minSdk = ANDROID_MIN_SDK
        compilerOptions { jvmTarget = ANDROID_JVM_TARGET }
    }
}

serelinaTestDefaults()
