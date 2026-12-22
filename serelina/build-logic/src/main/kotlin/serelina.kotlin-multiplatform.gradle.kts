// Module partagé entre le backend et les apps (`shared/api-contract`) : JVM, iOS et web (Wasm).
// Android n'a pas de cible à lui : il lit la version JVM, ce qui évite le SDK Android au backend.
import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlinx.kover")
}

val libs = the<LibrariesForLibs>()

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
    jvm {
        // Java 17, pas 25 : les outils d'Android ne lisent pas encore les classes de Java 25.
        compilerOptions { jvmTarget = JvmTarget.JVM_17 }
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
