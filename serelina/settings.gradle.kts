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

/** Un outil publié en archive à télécharger, pas dans un dépôt Maven. */
fun RepositoryHandler.toolArchive(label: String, url: String, pattern: String, group: String, module: String) {
    ivy(url) {
        name = label
        patternLayout { artifact(pattern) }
        metadataSources { artifact() }
        content { includeModule(group, module) }
    }
}

dependencyResolutionManagement {
    // Seuls les dépôts écrits ici servent. PREFER et pas FAIL : pour le web, le plugin Kotlin ajoute lui-même les
    // adresses de ses outils aux modules ; elles sont ignorées, au profit de celles déclarées plus bas.
    repositoriesMode = RepositoriesMode.PREFER_SETTINGS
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
        // Les outils du build web (Wasm), chacun depuis son site officiel, et rien d'autre.
        toolArchive("Node.js", "https://nodejs.org/dist", "v[revision]/[artifact](-v[revision]-[classifier]).[ext]", "org.nodejs", "node")
        toolArchive("Yarn", "https://github.com/yarnpkg/yarn/releases/download", "v[revision]/[artifact](-v[revision]).[ext]", "com.yarnpkg", "yarn")
        toolArchive("Binaryen", "https://github.com/WebAssembly/binaryen/releases/download", "version_[revision]/[module]-version_[revision]-[classifier].[ext]", "com.github.webassembly", "binaryen")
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
