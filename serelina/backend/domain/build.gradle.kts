// Règles métier, en Kotlin pur : sans base, sans HTTP, sans Ktor (architecture-tests le vérifie).
plugins {
    id("serelina.kotlin-jvm")
}

dependencies {
    api(project(":shared:api-contract"))
}
