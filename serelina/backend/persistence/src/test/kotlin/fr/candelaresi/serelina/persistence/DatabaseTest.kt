package fr.candelaresi.serelina.persistence

import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatabaseTest {
    @Test
    fun `la connexion des tests n'est ni superutilisateur ni BYPASSRLS`() {
        // Sinon les règles par ligne seraient ignorées et les tests d'isolation ne prouveraient rien.
        val s = TestPostgres.appSettings
        DriverManager.getConnection(s.jdbcUrl, s.user, s.password).use { conn ->
            conn.createStatement().use { st ->
                st.executeQuery("SELECT rolsuper, rolbypassrls FROM pg_roles WHERE rolname = current_user").use { rs ->
                    assertTrue(rs.next())
                    assertFalse(rs.getBoolean("rolsuper"), "superutilisateur")
                    assertFalse(rs.getBoolean("rolbypassrls"), "BYPASSRLS")
                }
            }
        }
    }

    @Test
    fun `le compte applicatif ne peut pas modifier la structure`() {
        val s = TestPostgres.appSettings
        DriverManager.getConnection(s.jdbcUrl, s.user, s.password).use { conn ->
            for (sql in listOf("CREATE TABLE serelina.essai (id int)", "CREATE TABLE public.essai (id int)")) {
                assertFailsWith<SQLException>(sql) { conn.createStatement().use { it.execute(sql) } }
            }
        }
    }

    @Test
    fun `la base repond avec le compte applicatif`() {
        Database(TestPostgres.appSettings).use { assertTrue(it.isReachable()) }
    }

    @Test
    fun `une base injoignable est signalee, sans exception`() {
        val settings = TestPostgres.appSettings.copy(jdbcUrl = "jdbc:postgresql://127.0.0.1:1/serelina")
        Database(settings).use { assertFalse(it.isReachable()) }
    }

    @Test
    fun `le mot de passe n'apparait pas dans les reglages affiches`() {
        assertFalse(TestPostgres.appSettings.toString().contains("app-password-de-test"))
    }
}
