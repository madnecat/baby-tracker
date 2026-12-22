package fr.candelaresi.serelina.persistence.admin

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.admin.HouseholdCounts
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.sql.ResultSet
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID

// Les chiffres de l'administration (B-114). SQL écrit en texte : le DSL ne sait pas appeler une fonction
// de PostgreSQL qui rend une table, ni `pg_database_size`. Aucun paramètre.

/**
 * Une ligne par foyer, l'activité la plus récente d'abord. Passe par la fonction `admin_household_counts` (V008),
 * seule à compter au-delà de la règle par ligne, et qui ne rend que des nombres et des dates.
 */
fun JdbcTransaction.listHouseholdCounts(): List<HouseholdCounts> = exec(
    """SELECT household_id, created_at, members, caregivers, children, entries, last_activity_at
         FROM admin_household_counts() ORDER BY last_activity_at DESC, household_id""",
) { rs ->
    buildList {
        while (rs.next()) {
            add(
                HouseholdCounts(
                    id = HouseholdId(rs.getObject("household_id", UUID::class.java)),
                    createdAt = rs.instant("created_at"),
                    members = rs.getInt("members"),
                    caregivers = rs.getInt("caregivers"),
                    children = rs.getInt("children"),
                    entries = rs.getLong("entries"),
                    lastActivityAt = rs.instant("last_activity_at"),
                ),
            )
        }
    }
}.orEmpty()

/** La taille de la base sur le disque, en octets. */
fun JdbcTransaction.databaseSizeBytes(): Long =
    checkNotNull(exec("SELECT pg_database_size(current_database())") { rs -> rs.next(); rs.getLong(1) })

private fun ResultSet.instant(column: String): Instant = getObject(column, OffsetDateTime::class.java).toInstant()
