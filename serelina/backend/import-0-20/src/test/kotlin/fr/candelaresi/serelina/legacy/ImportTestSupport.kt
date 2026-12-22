package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.legacy.testing.AliceAndBob
import fr.candelaresi.serelina.legacy.testing.LegacyFile
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.sql.ResultSet
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID

// Outils des tests de l'import (B-117). La relecture se fait avec le superutilisateur du conteneur, hors règle par ligne.

internal val DATABASE: Database by lazy { Database(TestPostgres.appSettings) }
internal val IMPORT = LegacyImport(DATABASE, Clock.fixed(AliceAndBob.NOW, ZoneOffset.UTC))

/** Ce que la commande a affiché, et son code de sortie. */
internal class CommandRun(val code: Int, val output: String)

internal fun runImport(mode: ImportMode, file: LegacyFile, mapping: String = ""): CommandRun {
    val lines = mutableListOf<String>()
    val code = ImportCommand(DATABASE, IMPORT, lines::add).run(mode, file.path) { mapping }
    return CommandRun(code, lines.joinToString("\n"))
}

internal fun <T> query(sql: String, vararg args: Any?, read: ResultSet.() -> T): List<T> = TestPostgres.superuserConnection().use { conn ->
    conn.createStatement().use { it.execute("SET search_path TO serelina") }
    conn.prepareStatement(sql).use { statement ->
        args.forEachIndexed { i, arg -> statement.setObject(i + 1, arg) }
        statement.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.read()) } }
    }
}

private val TABLES = listOf(
    "accounts", "households", "memberships", "persons", "person_features", "medications", "events", "growth_measurements", "freezer_bags",
)

/** Le nombre de lignes de toutes les tables où l'import écrit. */
internal fun rowCounts(): Map<String, Long> = TABLES.associateWith { table -> query("SELECT count(*) FROM $table") { getLong(1) }.single() }

internal fun ResultSet.uuid(column: Int): UUID? = getObject(column, UUID::class.java)

/** Le foyer du compte de cette adresse. */
internal fun householdOf(email: String): UUID =
    query("SELECT m.household_id FROM memberships m JOIN accounts a ON a.id = m.account_id WHERE a.email = ?", email) { checkNotNull(uuid(1)) }.single()
