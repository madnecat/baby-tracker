package fr.candelaresi.serelina.persistence

import org.flywaydb.core.Flyway
import org.flywaydb.core.api.configuration.FluentConfiguration
import javax.sql.DataSource

/**
 * Les migrations du schéma, avec Flyway (base-de-donnees.md, « Migrations »).
 *
 * Les fichiers sont dans `src/main/resources/db/migration` : `V001__….sql`, `V002__….sql`…
 * Chacun est joué une seule fois, dans une transaction, et n'est jamais modifié après le merge.
 * [migrate] est lancé par `app migrate` (le Job de migration de k3s, ou docker compose en local),
 * avec le compte propriétaire `serelina_owner`, jamais par les pods de l'API.
 */
object Migrations {
    const val SCHEMA = "serelina"

    /** Ce que la migration a fait, pour le log `db.migration.succeeded`. */
    data class Result(val fromVersion: String?, val toVersion: String?, val applied: Int)

    /** Joue les migrations qui manquent. Lance une exception si l'une échoue (rien n'est alors gardé d'elle). */
    fun migrate(settings: DatabaseSettings): Result {
        val result = configure(settings).load().migrate()
        return Result(
            fromVersion = result.initialSchemaVersion,
            toVersion = result.targetSchemaVersion ?: result.initialSchemaVersion,
            applied = result.migrationsExecuted,
        )
    }

    internal fun configure(settings: DatabaseSettings): FluentConfiguration =
        common(Flyway.configure().dataSource(settings.jdbcUrl, settings.user, settings.password))

    internal fun configure(dataSource: DataSource): FluentConfiguration = common(Flyway.configure().dataSource(dataSource))

    private fun common(config: FluentConfiguration): FluentConfiguration = config
        .locations("classpath:db/migration")
        // Le schéma est créé par le script des comptes (db/bootstrap/01-roles.sql), pas par Flyway.
        .schemas(SCHEMA)
        .defaultSchema(SCHEMA)
        .createSchemas(false)
        // `clean` efface toute la base : interdit, même par erreur.
        .cleanDisabled(true)
        // Une migration ne se joue que dans l'ordre : pas de « trou » rattrapé plus tard.
        .outOfOrder(false)
        .validateMigrationNaming(true)
        .failOnMissingLocations(true)
}
