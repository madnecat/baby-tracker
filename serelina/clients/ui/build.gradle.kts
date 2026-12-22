// Le code commun des trois apps : écrans (Compose Multiplatform) et appels à l'API.
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("serelina.compose-multiplatform")
    id("serelina.android-library")
}

kotlin {
    android {
        namespace = "fr.candelaresi.serelina.ui"
        androidResources { enable = true }
        // Joue les tests de commonTest sur la JVM de la machine, sans émulateur.
        withHostTest {}
    }

    // Le framework qu'embarque le projet Xcode (clients/ios). Le simulateur d'un Mac Intel n'est pas pris en charge.
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "SerelinaUi"
            isStatic = true
        }
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared.apiContract)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
    }
}

compose.resources {
    packageOfResClass = "fr.candelaresi.serelina.ui.resources"
}
