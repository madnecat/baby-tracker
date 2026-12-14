// Base PostgreSQL : connexions, comptes, puis migrations et dépôts (B-102).
plugins {
    id("serelina.kotlin-jvm")
    // Outils de test partagés avec backend/app : PostgreSQL de test, puis les builders (B-102).
    `java-test-fixtures`
}

dependencies {
    api(project(":backend:domain"))
    implementation(libs.postgresql)
    implementation(libs.hikari)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)

    testFixturesApi(libs.testcontainers.postgresql)
    testFixturesImplementation(libs.postgresql)
    testRuntimeOnly(libs.logback.classic)
}
