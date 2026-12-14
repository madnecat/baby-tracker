// Module partagé avec les clients. Seule la cible JVM pour l'instant : Android, iOS et le web
// (Wasm) s'ajoutent avec C-201 (projet Kotlin Multiplatform).
import org.gradle.accessors.dm.LibrariesForLibs

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlinx.kover")
}

val libs = the<LibrariesForLibs>()

kotlin {
    jvmToolchain(libs.versions.jdk.get().toInt())
    jvm()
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
