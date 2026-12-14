// Contrat d'API partagé avec les clients : formats, codes d'erreur, chemins.
// Aucune règle, aucun calcul (vérifié par architecture-tests).
plugins {
    id("serelina.kotlin-multiplatform")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
        }
    }
}
