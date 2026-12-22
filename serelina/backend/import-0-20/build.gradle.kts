// La commande d'import d'un foyer de la 0.20 (B-117, docs/v1/migration-0.20.md). Un programme à part, livré dans
// l'image du backend : l'API ne dépend pas de lui. À supprimer quand toutes les familles ont migré, avec
// ce qui n'existe que pour lui :
//   - `Event.imported` et son test, le paramètre `person`/`adultPerson` de `insertAdultPerson`, `insertMembership` et
//     `createHouseholdForParent`, `ImportedHouseholdTest` (backend/app) ;
//   - ses lignes dans settings.gradle.kts, app/build.gradle.kts, libs.versions.toml (sqlite), ArchitectureTest, le
//     Dockerfile du backend, serelina-ci.yml et README.md ;
//   - deploy/k3s : scripts/{migrate,lib}-020.sh et jobs/import-020.yaml, une fois les archives de bascule effacées avec
//     scripts/archives-020.sh et deploy/backup/archive-020.sh.
plugins {
    id("serelina.kotlin-jvm")
    // Un foyer 0.20 fictif, partagé avec le test de connexion de backend/app.
    `java-test-fixtures`
    application
}

application {
    applicationName = "import-0-20"
    mainClass = "fr.candelaresi.serelina.legacy.MainKt"
    // Pas de bibliothèque de logs : Exposed recopierait les valeurs des lignes en cas d'erreur SQL. La commande
    // n'écrit que son compte rendu. Le premier réglage tait seulement l'avis « pas de logs » de SLF4J.
    applicationDefaultJvmArgs = listOf("-Dslf4j.internal.verbosity=ERROR", "-Dstdout.encoding=UTF-8")
}

dependencies {
    implementation(project(":backend:domain"))
    implementation(project(":backend:persistence"))
    implementation(libs.sqlite.jdbc)

    testFixturesImplementation(libs.sqlite.jdbc)
    testImplementation(testFixtures(project(":backend:persistence")))
}
