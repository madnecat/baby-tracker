// Le code commun des trois apps : écrans (Compose Multiplatform) et appels à l'API.
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    id("serelina.compose-multiplatform")
    id("serelina.android-library")
    alias(libs.plugins.kotlin.serialization)
}

// La version de l'app, pour « À propos » et les e-mails à l'équipe : celle de gradle.properties, sans la recopier.
val writeVersion by tasks.registering {
    val version = project.version.toString()
    val folder = layout.buildDirectory.dir("generated/version")
    inputs.property("version", version)
    outputs.dir(folder)
    doLast {
        folder.get().file("AppVersion.kt").asFile.writeText(
            "package fr.candelaresi.serelina.ui.platform\n\ninternal const val APP_VERSION = \"$version\"\n",
        )
    }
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

    // Pas une app : la JVM de la machine affiche et touche les composants dans les tests (jvmTest), sans téléphone ni
    // émulateur, avec le même moteur de dessin que l'iPhone (Skia).
    jvm()

    sourceSets {
        commonMain { kotlin.srcDir(writeVersion) }
        commonMain.dependencies {
            implementation(projects.shared.apiContract)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.navigation3.ui)
            implementation(libs.navigationevent.compose)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.lifecycle.viewmodel.navigation3)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.client.websockets)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.kotlinx.datetime)
            implementation(libs.qrose)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.android.code.scanner)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        wasmJsMain.dependencies {
            // Le navigateur ne donne pas les règles des fuseaux à Kotlin.
            implementation(libs.kotlinx.datetime.zoneinfo)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
        }
    }
}

// Les images des stores (docs/v1/stores.md) : dessinées à la demande, jamais avec les tests.
val storeImages = "**/ui/stores/**"
tasks.named<Test>("jvmTest") { exclude(storeImages) }
tasks.register<Test>("storeImages") {
    description = "Dessine les images de l'App Store et de Google Play dans build/stores."
    val tests = tasks.named<Test>("jvmTest").get()
    testClassesDirs = tests.testClassesDirs
    classpath = tests.classpath
    include(storeImages)
    // Une langue par processus.
    maxParallelForks = 2
    val folder = layout.buildDirectory.dir("stores")
    val svg = rootProject.layout.projectDirectory.dir("../design/assets/svg")
    inputs.dir(svg)
    outputs.dir(folder)
    // Ses chemins sont ceux de cette machine.
    outputs.cacheIf { false }
    doFirst { folder.get().asFile.deleteRecursively() }
    systemProperty("serelina.stores.folder", folder.get().asFile.path)
    systemProperty("serelina.stores.svg", svg.asFile.path)
}

compose.resources {
    packageOfResClass = "fr.candelaresi.serelina.ui.resources"
}
