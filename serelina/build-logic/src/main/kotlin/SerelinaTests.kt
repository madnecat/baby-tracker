import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType

/**
 * Réglages communs des tests (docs/v1/tests.md).
 *
 * Le fuseau de la JVM des tests n'est jamais celui d'un foyer : avec Asia/Kolkata, un oubli du
 * fuseau du foyer donne une heure fausse de 4 h 30 à 5 h 30, et le test échoue.
 */
fun Project.serelinaTests() {
    val postgresImage = extensions.getByType(org.gradle.api.artifacts.VersionCatalogsExtension::class.java)
        .named("libs").findVersion("postgres-image").get().requiredVersion
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
        jvmArgs("-Duser.timezone=Asia/Kolkata", "--enable-native-access=ALL-UNNAMED")
        // Même image PostgreSQL que docker compose et la prod (gradle/libs.versions.toml).
        systemProperty("serelina.postgresImage", postgresImage)
        testLogging {
            events("failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}
