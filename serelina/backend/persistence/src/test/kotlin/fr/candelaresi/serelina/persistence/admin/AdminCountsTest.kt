package fr.candelaresi.serelina.persistence.admin

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.DatabaseSettings
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** La fonction `admin_household_counts` (V008) compte tous les foyers sans ouvrir la règle par ligne. */
class AdminCountsTest {
    private val db = Database(TestPostgres.appSettings.copy(maxPoolSize = 1))

    private fun counts(household: HouseholdId) = db.central { listHouseholdCounts() }.single { it.id == household }

    @Test
    fun `chaque foyer a ses chiffres, meme quand un autre foyer est declare`() {
        TestData().use { data ->
            val full = data.unFoyer()
            data.unMembre(full, role = "caregiver")
            val child = data.unEnfant(full)
            data.unEnfant(full, naissance = null)
            repeat(3) { data.uneCouche(full, child) }
            val empty = data.unFoyer()

            for (seen in listOf(counts(full.id), db.inHousehold(empty.id) { listHouseholdCounts() }.single { it.id == full.id })) {
                assertEquals(listOf(2, 1, 2, 3), listOf(seen.members, seen.caregivers, seen.children, seen.entries.toInt()))
            }
            assertEquals(listOf(1, 0, 0, 0), counts(empty.id).let { listOf(it.members, it.caregivers, it.children, it.entries.toInt()) })
        }
    }

    @Test
    fun `apres la fonction, ni l'app ni le proprietaire ne voient de foyer`() {
        TestData().use { data -> data.unFoyer().let { data.uneCouche(it, data.unEnfant(it)) } }
        db.central {
            listHouseholdCounts()
            for (table in listOf("households", "memberships", "persons", "events")) {
                assertEquals(0L, exec("SELECT count(*) FROM $table") { rs -> rs.next(); rs.getLong(1) }, table)
            }
        }
        // Connecté lui-même, le propriétaire est soumis à la règle par ligne, y compris à travers la fonction.
        TestPostgres.connect(TestPostgres.ownerSettings).use { conn ->
            conn.createStatement().use { st ->
                for (from in listOf("households", "memberships", "persons", "events", "admin_household_counts()")) {
                    st.executeQuery("SELECT count(*) FROM $from").use { rs -> rs.next(); assertEquals(0, rs.getLong(1), from) }
                }
            }
        }
    }

    @Test
    fun `seule l'app peut appeler la fonction`() {
        val backup: DatabaseSettings = TestPostgres.backupSettings
        TestPostgres.connect(backup).use { conn ->
            val e = assertFailsWith<SQLException> { conn.createStatement().use { it.executeQuery("SELECT * FROM admin_household_counts()") } }
            assertEquals("42501", e.sqlState)
        }
    }
}
