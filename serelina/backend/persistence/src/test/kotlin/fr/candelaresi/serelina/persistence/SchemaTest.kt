package fr.candelaresi.serelina.persistence

import fr.candelaresi.serelina.persistence.testing.TestPostgres
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Le schéma créé par les migrations (docs/v1/tests.md, niveau 3, et « Toutes les tables d'un foyer sont protégées »). */
class SchemaTest {
    private val expectedTables = setOf(
        "accounts", "sessions", "email_tokens", "login_attempts", "admins", "announcements", "admin_actions", "backup_runs",
        "households", "persons", "memberships", "invitations", "person_features", "medications", "events",
        "growth_measurements", "freezer_bags", "display_preferences",
    )

    @Test
    fun `toutes les tables de base-de-donnees md existent apres les migrations`() {
        val tables = TestPostgres.superuserConnection().use { conn ->
            conn.createStatement().use { st ->
                st.executeQuery("SELECT tablename FROM pg_tables WHERE schemaname = 'serelina' AND tablename <> 'flyway_schema_history'").use { rs ->
                    buildSet { while (rs.next()) add(rs.getString(1)) }
                }
            }
        }
        assertEquals(expectedTables, tables)
    }

    @Test
    fun `toute table qui a une colonne household_id a la regle par ligne activee et forcee`() {
        // Une table ajoutée plus tard sans protection fait échouer ce test, donc la CI.
        val rows = TestPostgres.superuserConnection().use { conn ->
            conn.createStatement().use { st ->
                st.executeQuery(
                    """SELECT c.relname, c.relrowsecurity, c.relforcerowsecurity,
                              (SELECT count(*) FROM pg_policy p WHERE p.polrelid = c.oid) AS policies
                       FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
                       WHERE n.nspname = 'serelina' AND c.relkind = 'r'
                         AND (c.relname = 'households' OR EXISTS (
                              SELECT 1 FROM pg_attribute a WHERE a.attrelid = c.oid AND a.attname = 'household_id' AND NOT a.attisdropped))""",
                ).use { rs ->
                    buildList { while (rs.next()) add(Protection(rs.getString(1), rs.getBoolean(2), rs.getBoolean(3), rs.getInt(4))) }
                }
            }
        }
        // Témoin : la requête trouve bien les tables d'un foyer (sinon le test ne prouverait rien).
        assertEquals(10, rows.size, "tables d'un foyer trouvées : $rows")
        for (t in rows) {
            assertTrue(t.enabled, "${t.table} : ROW LEVEL SECURITY")
            assertTrue(t.forced, "${t.table} : FORCE ROW LEVEL SECURITY")
            assertTrue(t.policies > 0, "${t.table} : au moins une règle")
        }
    }

    @Test
    fun `les fonctions a la carte ne contiennent plus le congelateur, qui est au foyer`() {
        TestPostgres.superuserConnection().use { conn ->
            conn.createStatement().use { st ->
                st.executeQuery(
                    "SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conrelid = 'serelina.person_features'::regclass AND contype = 'c'",
                ).use { rs ->
                    assertTrue(rs.next())
                    assertFalse(rs.getString(1).contains("freezer"))
                }
                st.executeQuery(
                    "SELECT 1 FROM information_schema.columns WHERE table_schema = 'serelina' AND table_name = 'households' AND column_name = 'freezer_enabled'",
                ).use { assertTrue(it.next()) }
            }
        }
    }

    @Test
    fun `la base des tests est a jour, et le compte applicatif sait le lire`() {
        Database(TestPostgres.appSettings).use { assertTrue(it.isReady()) }
    }

    @Test
    fun `une base sans migrations n'est pas prete, meme si elle repond`() {
        val empty = TestPostgres.freshDatabase("sans_migrations")
        Database(TestPostgres.asApp(empty)).use { db ->
            assertTrue(db.isReachable())
            assertFalse(db.isReady())
        }
    }

    @Test
    fun `migrer une base deja a jour ne fait rien`() {
        val result = Migrations.migrate(TestPostgres.ownerSettings)
        assertEquals(0, result.applied)
    }

    private data class Protection(val table: String, val enabled: Boolean, val forced: Boolean, val policies: Int)
}
