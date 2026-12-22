// Module partagé entre le backend et les apps (`shared/api-contract`) : JVM, iOS et web (Wasm).
// Android n'a pas de cible à lui : il lit la version JVM, ce qui évite le SDK Android au backend.
import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlinx.kover")
}

val libs = the<LibrariesForLibs>()

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
    jvm {
        // Lu aussi par Android. `-Xjdk-release` refuse en plus les classes du JDK apparues après cette version.
        compilerOptions {
            jvmTarget = ANDROID_JVM_TARGET
            freeCompilerArgs.add("-Xjdk-release=${ANDROID_JVM_TARGET.target}")
        }
    }
    if (clientsEnabled()) {
        iosArm64()
        iosSimulatorArm64()
        @OptIn(ExperimentalWasmDsl::class)
        wasmJs { browser() }
    }
    compilerOptions {
        allWarningsAsErrors = true
    }
    sourceSets {
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation(project.dependencies.platform(libs.junit.bom))
            implementation(libs.junit.jupiter)
            runtimeOnly(libs.junit.platform.launcher)
        }
    }
}

serelinaTests()
