package fr.candelaresi.serelina.persistence.testing

import fr.candelaresi.serelina.persistence.DatabaseSettings
import fr.candelaresi.serelina.persistence.Migrations
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName
import java.sql.Connection
import java.sql.DriverManager

/**
 * Un vrai PostgreSQL pour les tests, lancé une fois par JVM de test (docs/v1/tests.md).
 *
 * Le conteneur joue le script des comptes de la prod, puis Flyway joue toutes les migrations avec
 * le compte propriétaire : c'est la seule façon de créer les tables, en test comme en prod.
 * Les tests parlent ensuite à la base avec le compte applicatif. Le superutilisateur du conteneur
 * ne sert qu'aux relectures de contrôle. Mots de passe fictifs, propres aux tests.
 */
object TestPostgres {
    private const val OWNER_PASSWORD = "owner-password-de-test"
    private const val APP_PASSWORD = "app-password-de-test"
    private const val BACKUP_PASSWORD = "backup-password-de-test"

    private val container: PostgreSQLContainer by lazy {
        val image = System.getProperty("serelina.postgresImage") ?: error("serelina.postgresImage manquant (build-logic)")
        PostgreSQLContainer(DockerImageName.parse(image).asCompatibleSubstituteFor("postgres"))
            .withDatabaseName("serelina")
            .withInitScript("db/bootstrap/01-roles.sql")
            .also { it.start() }
            .also { c ->
                DriverManager.getConnection(c.jdbcUrl, c.username, c.password).use { conn ->
                    conn.createStatement().use {
                        it.execute("ALTER ROLE serelina_owner PASSWORD '$OWNER_PASSWORD'")
                        it.execute("ALTER ROLE serelina_app PASSWORD '$APP_PASSWORD'")
                        it.execute("ALTER ROLE serelina_backup PASSWORD '$BACKUP_PASSWORD'")
                    }
                }
            }
            .also { c -> Migrations.migrate(DatabaseSettings(c.jdbcUrl, "serelina_owner", OWNER_PASSWORD)) }
    }

    /** Connexion de l'app : le compte applicatif, comme en prod. */
    val appSettings: DatabaseSettings
        get() = DatabaseSettings(jdbcUrl = container.jdbcUrl, user = "serelina_app", password = APP_PASSWORD, maxPoolSize = 2)

    /** Le compte propriétaire, celui des migrations. Lui aussi est soumis aux règles par ligne. */
    val ownerSettings: DatabaseSettings
        get() = DatabaseSettings(jdbcUrl = container.jdbcUrl, user = "serelina_owner", password = OWNER_PASSWORD, maxPoolSize = 1)

    /** Le compte de la sauvegarde : lit tout, n'écrit que dans backup_runs. */
    val backupSettings: DatabaseSettings
        get() = DatabaseSettings(jdbcUrl = container.jdbcUrl, user = "serelina_backup", password = BACKUP_PASSWORD, maxPoolSize = 1)

    fun connect(settings: DatabaseSettings): Connection = DriverManager.getConnection(settings.jdbcUrl, settings.user, settings.password)

    /**
     * Superutilisateur du conteneur : seulement pour les relectures de contrôle des tests.
     * [database] : une autre base du conteneur (créée par [freshDatabase]) ; par défaut, la base des tests.
     */
    fun superuserConnection(database: DatabaseSettings? = null): Connection =
        DriverManager.getConnection(database?.jdbcUrl ?: container.jdbcUrl, container.username, container.password)

    /**
     * Une base vide de plus, dans le même conteneur, avec les comptes mais sans aucune migration :
     * pour le test d'upgrade et pour essayer `/health/ready` sur un schéma en retard.
     */
    fun freshDatabase(name: String): DatabaseSettings {
        require(name.matches(Regex("[a-z_]+"))) { "nom de base de test" }
        superuserConnection().use { conn ->
            conn.createStatement().use { it.execute("CREATE DATABASE $name") }
        }
        val url = container.jdbcUrl.replace("/serelina", "/$name")
        DriverManager.getConnection(url, container.username, container.password).use { conn ->
            // Le script des comptes, sans les comptes eux-mêmes (ils existent déjà dans le conteneur) :
            // le schéma et les droits par défaut, qui sont propres à chaque base.
            val bootstrap = checkNotNull(javaClass.getResource("/db/bootstrap/01-roles.sql")).readText()
                .lineSequence()
                .filterNot { it.startsWith("CREATE ROLE") || it.startsWith("ALTER ROLE") || it.startsWith("--") }
                .joinToString("\n")
            conn.createStatement().use { it.execute(bootstrap) }
        }
        return DatabaseSettings(jdbcUrl = url, user = "serelina_owner", password = OWNER_PASSWORD, maxPoolSize = 1)
    }

    /** Les réglages de [settings], avec le compte applicatif. */
    fun asApp(settings: DatabaseSettings) = settings.copy(user = "serelina_app", password = APP_PASSWORD)
}
