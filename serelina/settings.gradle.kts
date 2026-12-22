// Build Gradle unique de la v1.0 (docs/v1/architecture.md). La 0.20 (server/, web/) n'en fait pas partie.
rootProject.name = "serelina"

pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        mavenCentral()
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
