// Tests qui imposent les règles de dépendance de docs/v1/architecture.md (Konsist lit les sources).
plugins {
    id("serelina.kotlin-jvm")
}

dependencies {
    testImplementation(libs.konsist)
}

tasks.test {
    // Konsist lit les fichiers sources : le test se relance quand ils changent.
    inputs.files(fileTree(rootDir) {
        include("**/src/**/*.kt")
        exclude("**/build/**", "build-logic/**")
    })
}
