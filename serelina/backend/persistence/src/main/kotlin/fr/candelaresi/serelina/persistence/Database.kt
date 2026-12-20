package fr.candelaresi.serelina.persistence

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.jdbc.Database as ExposedDatabase
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.sql.Connection
import java.sql.DriverManager
import java.util.Properties

/**
 * Le pool de connexions de l'app et l'accès Exposed (mode « requêtes », le DSL : base-de-donnees.md).
 *
 * Toute lecture ou écriture des données d'un foyer passe par [inHousehold] : la transaction déclare
 * son foyer, et la base (règle par ligne, migration V003) ne lui montre que ce foyer.
 */
class Database(private val settings: DatabaseSettings) : AutoCloseable {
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

    private val schema = SchemaVersion(dataSource)

    /** Vrai si la base répond. */
    fun isReachable(): Boolean = runCatching {
        transaction(exposed) {
            exec("SELECT 1") { rs -> rs.next() } == true
        }
    }.getOrDefault(false)

    /**
     * Vrai si la base répond et a joué toutes les migrations que cette version de l'app connaît.
     * Utilisé par `/health/ready` : un pod plus récent que la base ne reçoit pas de trafic
     * (base-de-donnees.md, « Migrations », règle 4).
     */
    fun isReady(): Boolean = isReachable() && schema.isCurrent()

    /**
     * Une transaction qui ne voit que le foyer [householdId] (base-de-donnees.md, « Sécurité du modèle », point 1).
     *
     * Le foyer est déclaré pour cette transaction seulement (`SET LOCAL`), jamais pour la connexion :
     * une connexion rendue au pool ne garde pas le foyer d'un autre parent.
     * [householdId] vient toujours de la session et de `memberships`, jamais du client seul. Son type
     * ([HouseholdId], pas un `UUID`) empêche d'y passer par erreur l'identifiant d'un compte.
     */
    fun <T> inHousehold(householdId: HouseholdId, block: JdbcTransaction.() -> T): T = transaction(exposed) {
        declare(HOUSEHOLD_SETTING, householdId.value.toString())
        block()
    }

    /**
     * Une transaction qui voit l'adhésion du compte [accountId], pour trouver son foyer
     * (à la connexion, avant que le foyer soit connu). Rien d'autre d'un foyer n'y est visible.
     */
    fun <T> asAccount(accountId: AccountId, block: JdbcTransaction.() -> T): T = transaction(exposed) {
        declare(ACCOUNT_SETTING, accountId.value.toString())
        block()
    }

    /** Une transaction sans foyer : seulement les tables du niveau central (comptes, sessions…). */
    fun <T> central(block: JdbcTransaction.() -> T): T = transaction(exposed) { block() }

    /**
     * Une connexion à part, hors du pool, pour écouter les avis du temps réel (`LISTEN`, [fr.candelaresi.serelina.persistence.live.LiveListener]) :
     * elle reste ouverte tant que le pod tourne, et ne prend pas la place d'une requête dans le pool.
     */
    internal fun openDedicatedConnection(applicationName: String): Connection =
        DriverManager.getConnection(
            settings.jdbcUrl,
            Properties().apply {
                setProperty("user", settings.user)
                setProperty("password", settings.password)
                setProperty("logServerErrorDetail", "false")
                setProperty("ApplicationName", applicationName)
                setProperty("tcpKeepAlive", "true")
                setProperty("connectTimeout", "5")
                // Une base partie sans couper la connexion : la sonde échoue vite au lieu d'attendre TCP.
                setProperty("socketTimeout", "15")
            },
        )

    override fun close() {
        dataSource.close()
    }

    companion object {
        const val HOUSEHOLD_SETTING = "serelina.household_id"
        const val ACCOUNT_SETTING = "serelina.account_id"
        const val INVITATION_TOKEN_SETTING = "serelina.invitation_token_hash"

        /** `set_config(…, true)` : l'équivalent de `SET LOCAL`, avec une valeur passée en paramètre. */
        fun JdbcTransaction.declare(setting: String, value: String) {
            exec("SELECT set_config(?, ?, true)", listOf(TextColumnType() to setting, TextColumnType() to value)) { it.next() }
        }
    }
}
