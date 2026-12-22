// Build Gradle unique de la v1.0 (docs/v1/architecture.md). La 0.20 (server/, web/) n'en fait pas partie.
rootProject.name = "serelina"

// Écrire `projects.clients.ui` au lieu de `project(":clients:ui")` : une faute de frappe ne compile pas.
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

plugins {
    // Télécharge le JDK demandé (toolchain) s'il n'est pas installé sur la machine.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        mavenCentral()
        // Les bibliothèques d'Android (AndroidX), et rien d'autre.
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
    }
}

include(
    ":shared:api-contract",
    ":backend:domain",
    ":backend:persistence",
    ":backend:app",
    ":backend:import-0-20",
    ":architecture-tests",
)

// Les apps (C-201). Laissées de côté par la CI du backend et son Dockerfile (gradle.properties).
// L'app iOS n'est pas un module Gradle : c'est un projet Xcode, clients/ios.
if (providers.gradleProperty("serelina.clients").get().toBoolean()) {
    include(
        ":clients:ui",
        ":clients:android",
        ":clients:web",
    )
}
