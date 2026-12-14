package fr.candelaresi.serelina.persistence

import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.sql.Connection
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Les droits des trois comptes PostgreSQL (base-de-donnees.md, « Sécurité du modèle », points 2 et 3 ;
 * docs/v1/tests.md, « Les droits des comptes »).
 */
class RightsTest {
    private fun Connection.run(sql: String) = createStatement().use { it.execute(sql) }

    private fun refused(settings: DatabaseSettings, sql: String) {
        TestPostgres.connect(settings).use { conn ->
            val e = assertFailsWith<SQLException>(sql) { conn.run(sql) }
            assertEquals("42501", e.sqlState, "permission refusée attendue pour : $sql")
        }
    }

    private val someAccount by lazy { TestData().use { it.unCompte() } }

    @Test
    fun `personne d'autre que le proprietaire n'ecrit dans admins`() {
        refused(TestPostgres.appSettings, "INSERT INTO admins (account_id) VALUES ('$someAccount')")
        refused(TestPostgres.appSettings, "DELETE FROM admins")
        refused(TestPostgres.backupSettings, "INSERT INTO admins (account_id) VALUES ('$someAccount')")
        TestPostgres.connect(TestPostgres.ownerSettings).use { conn ->
            conn.run("INSERT INTO admins (account_id) VALUES ('$someAccount')")
            conn.run("DELETE FROM admins WHERE account_id = '$someAccount'")
        }
    }

    @Test
    fun `le compte de sauvegarde lit tout mais n'ecrit que dans backup_runs`() {
        TestData().use { data ->
            val f = data.unFoyer()
            data.uneCouche(f, data.unEnfant(f))
        }
        TestPostgres.connect(TestPostgres.backupSettings).use { conn ->
            // BYPASSRLS : pg_dump lit tous les foyers.
            conn.createStatement().use { st ->
                st.executeQuery("SELECT count(*) FROM events").use { rs -> rs.next(); assertTrue(rs.getLong(1) >= 1) }
            }
            conn.run("INSERT INTO backup_runs (kind, started_at, finished_at, status) VALUES ('nightly', now(), now(), 'ok')")
        }
        refused(TestPostgres.backupSettings, "UPDATE backup_runs SET status = 'failed'")
        refused(TestPostgres.backupSettings, "DELETE FROM events")
        refused(TestPostgres.backupSettings, "INSERT INTO accounts (email, password_hash, display_name) VALUES ('x@example.test', 'x', 'x')")
        refused(TestPostgres.backupSettings, "CREATE TABLE serelina.essai (id int)")
    }

    @Test
    fun `l'app lit l'etat des sauvegardes sans pouvoir l'ecrire`() {
        TestPostgres.connect(TestPostgres.appSettings).use { it.run("SELECT * FROM backup_runs") }
        refused(TestPostgres.appSettings, "INSERT INTO backup_runs (kind, started_at, finished_at, status) VALUES ('nightly', now(), now(), 'ok')")
    }

    @Test
    fun `l'app ajoute au journal de l'administration sans le reecrire`() {
        TestPostgres.connect(TestPostgres.appSettings).use {
            it.run("INSERT INTO admin_actions (action, target_account_id, reason) VALUES ('block', gen_random_uuid(), 'abus')")
        }
        refused(TestPostgres.appSettings, "UPDATE admin_actions SET reason = 'autre'")
        refused(TestPostgres.appSettings, "DELETE FROM admin_actions")
    }

    @Test
    fun `l'app lit l'historique des migrations sans pouvoir le modifier`() {
        TestPostgres.connect(TestPostgres.appSettings).use { it.run("SELECT version FROM flyway_schema_history") }
        refused(TestPostgres.appSettings, "DELETE FROM flyway_schema_history")
        refused(TestPostgres.appSettings, "UPDATE flyway_schema_history SET success = false")
    }

    @Test
    fun `l'app ne peut ni modifier la structure ni desactiver la regle par ligne`() {
        refused(TestPostgres.appSettings, "ALTER TABLE events DISABLE ROW LEVEL SECURITY")
        refused(TestPostgres.appSettings, "DROP POLICY household_isolation ON events")
        refused(TestPostgres.appSettings, "ALTER TABLE accounts ADD COLUMN is_admin boolean")
    }

    @Test
    fun `le proprietaire lui-meme est soumis a la regle par ligne`() {
        TestData().use { data ->
            val f = data.unFoyer()
            data.uneCouche(f, data.unEnfant(f))
        }
        TestPostgres.connect(TestPostgres.ownerSettings).use { conn ->
            conn.createStatement().use { st ->
                st.executeQuery("SELECT count(*) FROM events").use { rs -> rs.next(); assertEquals(0, rs.getLong(1)) }
            }
        }
    }
}
