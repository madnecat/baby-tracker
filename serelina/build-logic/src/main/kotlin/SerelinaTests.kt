import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType

/**
 * Réglages communs à tous les tests, backend et apps (docs/v1/tests.md).
 *
 * Le fuseau de la JVM des tests n'est jamais celui d'un foyer : avec Asia/Kolkata, un oubli du
 * fuseau du foyer donne une heure fausse de 4 h 30 à 5 h 30, et le test échoue.
 */
fun Project.serelinaTestDefaults() {
    tasks.withType<Test>().configureEach {
        jvmArgs("-Duser.timezone=Asia/Kolkata")
        testLogging {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}

/** Les tests des modules JVM : JUnit 5, et l'image PostgreSQL de Testcontainers. */
fun Project.serelinaTests() {
    serelinaTestDefaults()
    val postgresImage = extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension::class.java)
        .named("libs").findVersion("postgres-image").get().requiredVersion
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        jvmArgs("--enable-native-access=ALL-UNNAMED")
        // Même image PostgreSQL que docker compose et la prod (gradle/libs.versions.toml).
        systemProperty("serelina.postgresImage", postgresImage)
    }
}
