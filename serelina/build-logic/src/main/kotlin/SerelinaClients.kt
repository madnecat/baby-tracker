import org.gradle.api.Project

/** Vrai si le build contient les apps (`serelina.clients` dans gradle.properties, C-201). */
fun Project.clientsEnabled(): Boolean =
    providers.gradleProperty("serelina.clients").get().toBoolean()
