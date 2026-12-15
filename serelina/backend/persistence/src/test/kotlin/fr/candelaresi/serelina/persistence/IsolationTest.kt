package fr.candelaresi.serelina.persistence

import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * L'isolation des foyers par la base (docs/v1/tests.md, « 2 · Intégration : la base » ;
 * base-de-donnees.md, « Sécurité du modèle », point 1).
 *
 * Le pool n'a qu'une connexion : les transactions successives passent toutes par la même,
 * comme deux requêtes de deux parents servies l'une après l'autre.
 */
class IsolationTest {
    private val db = Database(TestPostgres.appSettings.copy(maxPoolSize = 1))

    private fun Database.countEvents(household: HouseholdId?): Long {
        val count: org.jetbrains.exposed.v1.jdbc.JdbcTransaction.() -> Long = {
            // Une requête « oubliée » : aucun filtre sur le foyer.
            exec("SELECT count(*) FROM events") { rs -> rs.next(); rs.getLong(1) }!!
        }
        return if (household == null) central(count) else inHousehold(household, count)
    }

    @Test
    fun `deux foyers sur la meme connexion, le second ne voit rien du premier`() {
        TestData().use { data ->
            val f1 = data.unFoyer()
            val f2 = data.unFoyer()
            val e1 = data.unEnfant(f1)
            val e2 = data.unEnfant(f2)
            data.uneTetee(f1, e1)
            data.uneCouche(f1, e1)
            data.uneCouche(f2, e2)

            assertEquals(2, db.countEvents(f1.id))
            assertEquals(1, db.countEvents(f2.id))
            assertEquals(2, db.countEvents(f1.id))
        }
    }

    @Test
    fun `apres une transaction annulee, le foyer declare ne reste pas sur la connexion`() {
        TestData().use { data ->
            val f1 = data.unFoyer()
            data.uneCouche(f1, data.unEnfant(f1))
            assertFailsWith<IllegalStateException> {
                db.inHousehold(f1.id) {
                    assertEquals(1, exec("SELECT count(*) FROM events") { rs -> rs.next(); rs.getLong(1) })
                    error("annulée exprès")
                }
            }
            assertEquals(0, db.countEvents(null))
        }
    }

    @Test
    fun `sans foyer declare, les tables d'un foyer paraissent vides`() {
        TestData().use { data ->
            val f = data.unFoyer(congelateur = true)
            val enfant = data.unEnfant(f)
            data.uneCouche(f, enfant)
            data.unePoche(f, numero = 1)
            data.uneMesure(f, enfant)
            data.unMedicament(f, enfant)
            for (table in listOf("households", "persons", "person_features", "memberships", "events", "freezer_bags", "growth_measurements", "medications")) {
                assertEquals(0L, db.central { exec("SELECT count(*) FROM $table") { rs -> rs.next(); rs.getLong(1) } }, table)
            }
        }
    }

    @Test
    fun `on ne peut pas ecrire dans un autre foyer que celui declare`() {
        TestData().use { data ->
            val f1 = data.unFoyer()
            val f2 = data.unFoyer()
            val enfant2 = data.unEnfant(f2)
            val e = assertFailsWith<Exception> {
                db.inHousehold(f1.id) {
                    exec(
                        "INSERT INTO events (household_id, id, person_id, type, started_at) " +
                            "VALUES ('${f2.id}', '${UUID.randomUUID()}', '$enfant2', 'diaper', now())",
                    )
                }
            }
            assertTrue(e.message.orEmpty().contains("row-level security"), e.message)
        }
    }

    @Test
    fun `un compte voit sa propre adhesion, et seulement elle, avant de connaitre son foyer`() {
        TestData().use { data ->
            val f1 = data.unFoyer()
            data.unMembre(f1, role = "caregiver")
            val f2 = data.unFoyer()
            val seen = db.asAccount(f1.parent) {
                exec("SELECT household_id FROM memberships") { rs -> buildList { while (rs.next()) add(HouseholdId(rs.getObject(1) as UUID)) } }!!
            }
            assertEquals(listOf(f1.id), seen)
            // Rien d'autre du foyer n'est visible tant que le foyer n'est pas déclaré.
            assertEquals(0L, db.asAccount(f1.parent) { exec("SELECT count(*) FROM persons") { rs -> rs.next(); rs.getLong(1) } })
            assertEquals(1L, db.inHousehold(f2.id) { exec("SELECT count(*) FROM memberships") { rs -> rs.next(); rs.getLong(1) } })
        }
    }

    @Test
    fun `qui tient le lien d'une invitation voit cette invitation, et pas les autres`() {
        TestData().use { data ->
            val f = data.unFoyer()
            db.inHousehold(f.id) {
                for (hash in listOf("hachage-a", "hachage-b")) {
                    exec(
                        "INSERT INTO invitations (household_id, token_hash, role, entered_by, expires_at) " +
                            "VALUES ('${f.id}', '$hash', 'caregiver', '${f.parent}', now() + interval '7 days')",
                    )
                }
            }
            val seen = db.central {
                declare(Database.INVITATION_TOKEN_SETTING, "hachage-a")
                exec("SELECT token_hash, household_id FROM invitations") { rs -> buildList { while (rs.next()) add(rs.getString(1) to rs.getObject(2)) } }!!
            }
            assertEquals(listOf("hachage-a" to f.id.value), seen)
        }
    }

    @Test
    fun `un identifiant de saisie deja pris dans un autre foyer donne une creation normale`() {
        // PUT /events/{id} idempotent (api.md) : rien ne doit révéler que l'identifiant existe ailleurs.
        TestData().use { data ->
            val f1 = data.unFoyer()
            val f2 = data.unFoyer()
            val shared = UUID.randomUUID()
            data.uneCouche(f1, data.unEnfant(f1))
            data.uneSaisie(f1, data.unEnfant(f1), "diaper", id = shared)
            data.uneSaisie(f2, data.unEnfant(f2), "diaper", id = shared)
            assertEquals(2, db.countEvents(f1.id))
            assertEquals(1, db.countEvents(f2.id))
        }
    }

    @Test
    fun `avec seulement le compte ou le lien, on lit mais on ne modifie ni ne supprime rien`() {
        // Un DELETE ne vérifie que USING : les exceptions de lecture ne doivent pas ouvrir l'écriture.
        TestData().use { data ->
            val f = data.unFoyer()
            db.inHousehold(f.id) {
                exec(
                    "INSERT INTO invitations (household_id, token_hash, role, entered_by, expires_at) " +
                        "VALUES ('${f.id}', 'hachage-c', 'caregiver', '${f.parent}', now() + interval '7 days')",
                )
            }
            val rowCount: org.jetbrains.exposed.v1.jdbc.JdbcTransaction.(String) -> Int = { sql ->
                connection.prepareStatement(sql, false).executeUpdate()
            }
            db.asAccount(f.parent) {
                assertEquals(0, rowCount("DELETE FROM memberships WHERE account_id = '${f.parent}'"))
                assertEquals(0, rowCount("UPDATE memberships SET role = 'caregiver' WHERE account_id = '${f.parent}'"))
            }
            db.central {
                declare(Database.INVITATION_TOKEN_SETTING, "hachage-c")
                assertEquals(1L, exec("SELECT count(*) FROM invitations") { rs -> rs.next(); rs.getLong(1) })
                assertEquals(0, rowCount("DELETE FROM invitations WHERE token_hash = 'hachage-c'"))
                assertEquals(0, rowCount("UPDATE invitations SET revoked_at = now() WHERE token_hash = 'hachage-c'"))
            }
            // Témoin : rien n'a bougé.
            db.inHousehold(f.id) {
                assertEquals(1L, exec("SELECT count(*) FROM memberships WHERE role = 'parent'") { rs -> rs.next(); rs.getLong(1) })
                assertEquals(1L, exec("SELECT count(*) FROM invitations WHERE revoked_at IS NULL") { rs -> rs.next(); rs.getLong(1) })
            }
        }
    }
}
