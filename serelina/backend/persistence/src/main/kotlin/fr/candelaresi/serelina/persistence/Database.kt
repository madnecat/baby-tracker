package fr.candelaresi.serelina.persistence

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.jetbrains.exposed.v1.jdbc.Database as ExposedDatabase
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.Properties

/**
 * Le pool de connexions de l'app et l'accès Exposed (mode « requêtes », SQL visible : base-de-donnees.md).
 *
 * Les tables et les migrations arrivent avec B-102 (schéma de la base).
 */
class Database(settings: DatabaseSettings) : AutoCloseable {
    private val dataSource = HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = settings.jdbcUrl
            username = settings.user
            password = settings.password
            maximumPoolSize = settings.maxPoolSize
            poolName = "serelina"
            // L'app démarre même si la base n'est pas encore là : /health/ready le dit.
            initializationFailTimeout = -1
            connectionTimeout = 5_000
            dataSourceProperties = Properties().apply {
                // Le pilote ne recopie pas le détail des erreurs, qui contient des valeurs (logs.md).
                setProperty("logServerErrorDetail", "false")
                setProperty("ApplicationName", "serelina-api")
            }
        },
    )

    val exposed: ExposedDatabase = ExposedDatabase.connect(dataSource)

    /** Vrai si la base répond. Utilisé par `/health/ready`. */
    fun isReachable(): Boolean = runCatching {
        transaction(exposed) {
            exec("SELECT 1") { rs -> rs.next() } == true
        }
    }.getOrDefault(false)

    override fun close() {
        dataSource.close()
    }
}
