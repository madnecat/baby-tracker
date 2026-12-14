package fr.candelaresi.serelina.persistence

import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Les fichiers de migration et le test d'upgrade (docs/v1/tests.md, « 3 · Migrations et upgrade du schéma »).
 *
 * Le test d'upgrade part de chaque schéma figé dans `src/test/resources/db/frozen/` : la structure
 * d'une version publiée (`pg_dump --schema-only`, aucune donnée) et un script de données fictives.
 * Le premier schéma figé sera celui de la v1.0 à sa sortie : d'ici là, la liste est vide.
 */
class MigrationFilesTest {
    private val migrationDir = File("src/main/resources/db/migration")
    private val frozenDir = File("src/test/resources/db/frozen")

    @Test
    fun `les migrations sont numerotees sur trois chiffres, sans trou ni doublon`() {
        val names = migrationDir.listFiles().orEmpty().map { it.name }.sorted()
        assertTrue(names.isNotEmpty())
        names.forEach { assertTrue(it.matches(Regex("V\\d{3}__[a-z0-9_]+\\.sql")), "nom de migration : $it") }
        val numbers = names.map { it.substring(1, 4).toInt() }
        assertEquals((1..numbers.size).toList(), numbers)
    }

    @Test
    fun `chaque schema fige se met a jour avec les migrations suivantes, sans rien perdre`() {
        val frozen = frozenDir.listFiles { f -> f.name.matches(Regex("v[0-9_]+\\.schema\\.sql")) }.orEmpty().sortedBy { it.name }
        frozen.forEachIndexed { i, schema ->
            val dataScript = File(frozenDir, schema.name.replace(".schema.sql", ".data.sql"))
            val db = TestPostgres.freshDatabase("upgrade_$i")
            TestPostgres.connect(db).use { conn ->
                conn.createStatement().use { it.execute(schema.readText()) }
                conn.createStatement().use { it.execute(dataScript.readText()) }
            }
            val before = rowCounts(db)
            Migrations.migrate(db)
            assertEquals(before, rowCounts(db).filterKeys { it in before }, "lignes après l'upgrade depuis ${schema.name}")
        }
    }

    /** Le nombre de lignes de chaque table, lu par le superutilisateur (sans règle par ligne). */
    private fun rowCounts(db: DatabaseSettings): Map<String, Long> =
        TestPostgres.superuserConnection(db).use { conn ->
            val tables = conn.createStatement().use { st ->
                st.executeQuery("SELECT tablename FROM pg_tables WHERE schemaname = 'serelina'").use { rs ->
                    buildList { while (rs.next()) add(rs.getString(1)) }
                }
            }
            tables.associateWith { t ->
                conn.createStatement().use { st -> st.executeQuery("SELECT count(*) FROM serelina.\"$t\"").use { rs -> rs.next(); rs.getLong(1) } }
            }
        }
}
