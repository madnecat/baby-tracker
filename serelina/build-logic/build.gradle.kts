plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.serialization.plugin)
    implementation(libs.kover.gradle.plugin)
    // Rend le catalogue « libs » lisible depuis les plugins de build-logic.
    implementation(files(libs.javaClass.superclass.protectionDomain.codeSource.location))
}
