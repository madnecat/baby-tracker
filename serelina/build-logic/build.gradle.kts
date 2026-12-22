plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.serialization.plugin)
    implementation(libs.kover.gradle.plugin)
    // Les apps (C-201). Ici et pas dans les modules : ces plugins doivent être chargés avec celui de Kotlin.
    implementation(libs.android.gradle.plugin)
    implementation(libs.compose.gradle.plugin)
    implementation(libs.compose.compiler.gradle.plugin)
    // Rend le catalogue « libs » lisible depuis les plugins de build-logic.
    implementation(files(libs.javaClass.superclass.protectionDomain.codeSource.location))
}
