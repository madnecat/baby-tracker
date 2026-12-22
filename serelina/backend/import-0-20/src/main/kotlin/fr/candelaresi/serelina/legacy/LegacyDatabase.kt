package fr.candelaresi.serelina.legacy

import java.nio.file.Path
import java.sql.DriverManager
import java.sql.ResultSet

/** Le fichier n'est pas une base de la 0.20 à jour ([found] : sa version, `null` si illisible). */
class UnsupportedLegacyFile(val found: Int?) : Exception()

/**
 * Lit la copie d'un fichier SQLite de la 0.20 (`households/<foyer>/data.db`), en lecture seule. La copie vient de la
 * commande `.backup` de SQLite (scripts/migrate-020.sh), jamais du fichier que la 0.20 utilise.
 */
object LegacyDatabase {
    /** La dernière version du schéma de la 0.20 (`server/src/migrations.js`). */
    const val SCHEMA_VERSION = 8

    fun read(file: Path): LegacyHousehold =
        // `immutable` : la copie garde la marque « WAL » du fichier d'origine ; sans lui, SQLite voudrait écrire à côté.
        DriverManager.getConnection("jdbc:sqlite:file:${file.toAbsolutePath()}?immutable=1&mode=ro").use { conn ->
            fun <T> rows(sql: String, read: ResultSet.() -> T): List<T> = conn.createStatement().use { statement ->
                statement.executeQuery(sql).use { rs -> buildList { while (rs.next()) add(rs.read()) } }
            }

            val version = runCatching { rows("PRAGMA user_version") { getInt(1) }.single() }.getOrNull()
            if (version != SCHEMA_VERSION) throw UnsupportedLegacyFile(version)

            val settings = rows("SELECT mom_user_id, hide_contractions FROM settings") { longOrNull(1) to (getInt(2) == 1) }.singleOrNull()
            LegacyHousehold(
                users = rows("SELECT id, username, display_name, password_hash, language, theme, created_at FROM users ORDER BY id") {
                    LegacyUser(getLong(1), getString(2), getString(3), getString(4), getString(5), getString(6), getString(7))
                },
                child = rows("SELECT name, date_of_birth, sex FROM child") { LegacyChild(getString(1), getString(2), getString(3)) }.singleOrNull(),
                momUserId = settings?.first,
                hideContractions = settings?.second ?: false,
                events = rows("SELECT id, type, started_at, ended_at, details, created_by, created_at, updated_at FROM events ORDER BY id") {
                    LegacyEvent(getLong(1), getString(2), getString(3), getString(4), getString(5), getLong(6), getString(7), getString(8))
                },
                growth = rows(
                    "SELECT id, measured_at, weight_kg, height_cm, head_circumference_cm, notes, created_by, created_at FROM growth_measurements ORDER BY id",
                ) {
                    LegacyGrowth(getLong(1), getString(2), doubleOrNull(3), doubleOrNull(4), doubleOrNull(5), getString(6), getLong(7), getString(8))
                },
                bags = rows(
                    "SELECT id, reference, quantity_ml, frozen_on, expires_on, status, used_at, notes, created_by, created_at FROM freezer_bags ORDER BY id",
                ) {
                    LegacyBag(
                        getLong(1), getInt(2), getInt(3), getString(4), getString(5), getString(6), getString(7), getString(8), longOrNull(9), getString(10),
                    )
                },
                milestones = rows("SELECT count(*) FROM milestone_completions") { getInt(1) }.single(),
            )
        }

    private fun ResultSet.longOrNull(column: Int): Long? = getLong(column).takeUnless { wasNull() }

    private fun ResultSet.doubleOrNull(column: Int): Double? = getDouble(column).takeUnless { wasNull() }
}
