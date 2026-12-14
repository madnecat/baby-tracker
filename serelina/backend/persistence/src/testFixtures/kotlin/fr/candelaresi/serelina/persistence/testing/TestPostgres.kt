package fr.candelaresi.serelina.persistence.testing

import fr.candelaresi.serelina.persistence.DatabaseSettings
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.sql.Connection
import java.sql.DriverManager

/**
 * Un vrai PostgreSQL pour les tests, lancé une fois par JVM de test (docs/v1/tests.md).
 *
 * Le conteneur joue le script des comptes de la prod ; les tests parlent à la base avec le compte
 * applicatif. Le superutilisateur du conteneur ne sert qu'aux relectures de contrôle.
 * Mots de passe fictifs, propres aux tests.
 */
object TestPostgres {
    private const val APP_PASSWORD = "app-password-de-test"

    private val container: PostgreSQLContainer by lazy {
        val image = System.getProperty("serelina.postgresImage") ?: error("serelina.postgresImage manquant (build-logic)")
        PostgreSQLContainer(DockerImageName.parse(image).asCompatibleSubstituteFor("postgres"))
            .withDatabaseName("serelina")
            .withInitScript("db/bootstrap/01-roles.sql")
            .also { it.start() }
            .also { c ->
                DriverManager.getConnection(c.jdbcUrl, c.username, c.password).use { conn ->
                    conn.createStatement().use { it.execute("ALTER ROLE serelina_app PASSWORD '$APP_PASSWORD'") }
                }
            }
    }

    /** Connexion de l'app : le compte applicatif, comme en prod. */
    val appSettings: DatabaseSettings
        get() = DatabaseSettings(jdbcUrl = container.jdbcUrl, user = "serelina_app", password = APP_PASSWORD, maxPoolSize = 2)

    /** Superutilisateur du conteneur : seulement pour les relectures de contrôle des tests. */
    fun superuserConnection(): Connection = DriverManager.getConnection(container.jdbcUrl, container.username, container.password)
}
