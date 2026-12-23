// Base PostgreSQL : connexions, comptes, migrations (Flyway), foyer déclaré par transaction.
plugins {
    id("serelina.kotlin-jvm")
    // Outils de test partagés avec backend/app : PostgreSQL de test, builders de données fictives.
    `java-test-fixtures`
}

dependencies {
    api(project(":backend:domain"))
    implementation(libs.postgresql)
    implementation(libs.hikari)
    // `api` : les transactions de Database (`central`, `inHousehold`…) passent une JdbcTransaction à l'app.
    api(libs.exposed.core)
    api(libs.exposed.jdbc)
    api(libs.exposed.java.time)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.postgresql)

    testFixturesApi(libs.testcontainers.postgresql)
    testFixturesImplementation(libs.postgresql)
    testRuntimeOnly(libs.logback.classic)
}

// Le foyer de démo, dans la base de docker compose (serelina/README.md) :
//   docker compose up -d   puis   ./gradlew :backend:persistence:loadDemoHousehold
// Données fictives, construites avec les mêmes builders que les tests (docs/v1/tests.md).
tasks.register<JavaExec>("loadDemoHousehold") {
    group = "serelina"
    description = "Charge un foyer de démo fictif dans la base locale de docker compose."
    classpath = sourceSets["testFixtures"].runtimeClasspath
    mainClass = "fr.candelaresi.serelina.persistence.testing.DemoHouseholdKt"
    // Sans logs de bibliothèques ; accents lisibles dans tous les terminaux.
    jvmArgs("-Dslf4j.internal.verbosity=ERROR", "-Dstdout.encoding=UTF-8")
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(libs.versions.jdk.get().toInt()) }
}

// Une saisie de démo, notée par l'autre parent à travers l'API locale (C-218) : pour voir une saisie arriver en direct.
//   ./gradlew :backend:persistence:saisieDemo   (l'API de docker compose doit tourner)
tasks.register<JavaExec>("saisieDemo") {
    group = "serelina"
    description = "Note une couche pipi pour Ilona, au nom de Dany, via l'API locale (localhost seulement)."
    classpath = sourceSets["testFixtures"].runtimeClasspath
    mainClass = "fr.candelaresi.serelina.persistence.testing.DemoSaisieKt"
    jvmArgs("-Dslf4j.internal.verbosity=ERROR", "-Dstdout.encoding=UTF-8")
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(libs.versions.jdk.get().toInt()) }
}
