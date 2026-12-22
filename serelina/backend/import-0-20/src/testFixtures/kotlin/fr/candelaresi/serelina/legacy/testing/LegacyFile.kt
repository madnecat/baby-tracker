package fr.candelaresi.serelina.legacy.testing

import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

/**
 * Un fichier SQLite de la 0.20, créé pendant le test à partir du schéma figé (`legacy/schema-v8.sql`, jamais modifié)
 * et rempli de lignes fictives. Aucun fichier de base n'est dans le dépôt (docs/v1/tests.md).
 */
class LegacyFile private constructor(val path: Path) {
    /** Écrit dans le fichier, en SQL de la 0.20. Rend l'identifiant de la dernière ligne ajoutée. */
    fun exec(sql: String, vararg args: Any?): Long = connect(path).use { conn ->
        conn.prepareStatement(sql).use { statement ->
            args.forEachIndexed { i, arg -> statement.setObject(i + 1, arg) }
            statement.executeUpdate()
        }
        conn.createStatement().use { it.executeQuery("SELECT last_insert_rowid()").use { rs -> rs.next(); rs.getLong(1) } }
    }

    fun user(username: String, displayName: String, hash: String = FAKE_BCRYPT, language: String? = null, theme: String? = null): Long =
        exec(
            "INSERT INTO users (username, display_name, password_hash, language, theme, created_at) VALUES (?, ?, ?, ?, ?, '2026-08-01 09:00:00')",
            username, displayName, hash, language, theme,
        )

    fun child(name: String = "Zoé", birth: String = "2026-08-02", sex: String = "female"): Long =
        exec("INSERT INTO child (id, name, date_of_birth, sex) VALUES (1, ?, ?, ?)", name, birth, sex)

    fun settings(momUserId: Long?, hideContractions: Boolean = false): Long =
        exec("INSERT INTO settings (id, mom_user_id, hide_contractions) VALUES (1, ?, ?)", momUserId, if (hideContractions) 1 else 0)

    /** Une saisie ; sans [end], elle finit à son début, comme l'app l'écrit. */
    fun event(type: String, start: String, end: String? = start, details: String = "{}", by: Long = 1): Long =
        exec(
            "INSERT INTO events (type, started_at, ended_at, details, created_by, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
            type, start, end, details, by, CREATED, UPDATED,
        )

    fun growth(measuredAt: String, kg: Double? = null, cm: Double? = null, headCm: Double? = null, notes: String? = null, by: Long = 1): Long =
        exec(
            "INSERT INTO growth_measurements (measured_at, weight_kg, height_cm, head_circumference_cm, notes, created_by, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
            measuredAt, kg, cm, headCm, notes, by, CREATED,
        )

    fun bag(reference: Int, status: String = "frozen", usedAt: String? = null, notes: String? = null, by: Long? = 1, expires: String = "2027-03-01"): Long =
        exec(
            "INSERT INTO freezer_bags (reference, quantity_ml, frozen_on, expires_on, status, used_at, notes, created_by, created_at) " +
                "VALUES (?, 120, '2026-09-01', ?, ?, ?, ?, ?, ?)",
            reference, expires, status, usedAt, notes, by, CREATED,
        )

    companion object {
        /** La forme d'un hachage bcrypt, qui n'ouvre rien. */
        const val FAKE_BCRYPT = "\$2a\$10\$FictifFictifFictifFictifFictifFictifFictifFictifFicti"
        const val CREATED = "2026-09-20 00:00:00"
        const val UPDATED = "2026-09-21 00:00:00"

        fun create(folder: Path, version: Int = 8): LegacyFile {
            val file = Files.createTempFile(folder, "foyer", ".test")
            val schema = checkNotNull(LegacyFile::class.java.getResource("/legacy/schema-v8.sql")).readText()
            connect(file).use { conn ->
                conn.createStatement().use { statement ->
                    // Comme en prod : le fichier garde la marque « WAL ».
                    statement.execute("PRAGMA journal_mode = WAL")
                    schema.lines().filterNot { it.trim().startsWith("--") }.joinToString("\n").split(";").filter { it.isNotBlank() }.forEach(statement::execute)
                    statement.execute("PRAGMA user_version = $version")
                }
            }
            return LegacyFile(file)
        }

        // Sans les contraintes CHECK : un test peut écrire une ligne que la 0.20 aurait refusée.
        private fun connect(file: Path): Connection = DriverManager.getConnection("jdbc:sqlite:${file.toAbsolutePath()}").also { conn ->
            conn.createStatement().use { it.execute("PRAGMA ignore_check_constraints = ON") }
        }
    }
}
