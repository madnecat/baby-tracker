// Ktor : routes, configuration, logs, santé, erreurs ; point d'entrée du backend.
plugins {
    id("serelina.kotlin-jvm")
    alias(libs.plugins.kotlin.serialization)
    application
}

application {
    mainClass = "fr.candelaresi.serelina.app.MainKt"
}

dependencies {
    implementation(project(":shared:api-contract"))
    implementation(project(":backend:domain"))
    implementation(project(":backend:persistence"))

    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.call.id)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.body.limit)
    implementation(libs.ktor.server.cors)
    implementation(libs.ktor.server.routing.openapi)
    implementation(libs.ktor.server.swagger)
    implementation(libs.ktor.server.websockets)
    implementation(libs.kotlinx.coroutines.slf4j)
    implementation(libs.logback.classic)
    implementation(libs.logstash.logback.encoder)
    implementation(libs.angus.mail)
    implementation(libs.bouncycastle)

    testImplementation(testFixtures(project(":backend:persistence")))
    // Seulement pour vérifier que l'API sert bien un foyer importé de la 0.20 (B-117) : l'app ne dépend pas de l'import.
    testImplementation(project(":backend:import-0-20"))
    testImplementation(testFixtures(project(":backend:import-0-20")))
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.content.negotiation)
    testImplementation(libs.greenmail) {
        // GreenMail tire JUnit 4 pour ses propres règles de test : on n'en a pas besoin.
        exclude(group = "junit", module = "junit")
        // …et Jakarta Mail en un seul paquet, qui doublonnerait angus-mail : les tests gardent les classes de la prod.
        exclude(group = "org.eclipse.angus", module = "jakarta.mail")
    }
}

// La version de l'app, lue au démarrage (GET /v1/version, champ « version » des logs).
val writeVersion by tasks.registering(WriteProperties::class) {
    destinationFile = layout.buildDirectory.file("generated/version/serelina-version.properties")
    property("version", project.version.toString())
}
sourceSets.main {
    resources.srcDir(writeVersion.map { it.destinationFile.get().asFile.parentFile })
}
