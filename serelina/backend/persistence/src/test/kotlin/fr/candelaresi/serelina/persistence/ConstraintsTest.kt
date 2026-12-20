package fr.candelaresi.serelina.persistence

import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestData.Companion.DATE_FIXE
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.sql.SQLException
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Ce que la base garde elle-même, quoi que fasse le code (docs/v1/tests.md, « Les contraintes » ;
 * base-de-donnees.md, « Conventions » et « Sécurité du modèle », points 6 et 8).
 */
class ConstraintsTest {
    /** Le code d'erreur PostgreSQL de l'exception (23503 clé étrangère, 23505 doublon, 23514 CHECK). */
    private fun sqlState(block: () -> Unit): String {
        val e = assertFailsWith<SQLException> { block() }
        return e.sqlState
    }

    @Test
    fun `une saisie ne peut pas viser la personne d'un autre foyer`() {
        TestData().use { data ->
            val f1 = data.unFoyer()
            val f2 = data.unFoyer()
            val enfantDuFoyer2 = data.unEnfant(f2)
            assertEquals("23503", sqlState { data.uneCouche(f1, enfantDuFoyer2) })
        }
    }

    @Test
    fun `un membre ne peut pas avoir pour fiche la personne d'un autre foyer`() {
        TestData().use { data ->
            val f1 = data.unFoyer()
            val f2 = data.unFoyer()
            val compte = data.unCompte()
            assertEquals(
                "23503",
                sqlState {
                    data.inHousehold(f1.id) { conn ->
                        conn.prepareStatement("INSERT INTO memberships (household_id, account_id, role, person_id) VALUES (?, ?, 'parent', ?)").use {
                            it.setObject(1, f1.id.value); it.setObject(2, compte.value); it.setObject(3, f2.parentPerson.value); it.executeUpdate()
                        }
                    }
                },
            )
        }
    }

    @Test
    fun `une prise ne vise qu'un medicament de la meme personne`() {
        TestData().use { data ->
            val f = data.unFoyer()
            val lea = data.unEnfant(f)
            val tom = data.unEnfant(f)
            val doliprane = data.unMedicament(f, lea)
            data.unePrise(f, lea, doliprane)
            assertEquals("23503", sqlState { data.unePrise(f, tom, doliprane) })
            // Et une prise sans médicament n'existe pas.
            assertEquals("23514", sqlState { data.uneSaisie(f, lea, "medication") })
        }
    }

    @Test
    fun `la fin d'une saisie n'est jamais avant son debut`() {
        TestData().use { data ->
            val f = data.unFoyer()
            val e = data.unEnfant(f)
            assertEquals("23514", sqlState { data.unSommeil(f, e, debut = DATE_FIXE, fin = DATE_FIXE.minusSeconds(60)) })
            // Un minuteur en cours n'a pas de fin, et une saisie ponctuelle finit à son début.
            data.unSommeil(f, e, fin = null)
            data.uneCouche(f, e)
        }
    }

    @Test
    fun `details de plus de 4 Ko est refuse`() {
        TestData().use { data ->
            val f = data.unFoyer()
            val e = data.unEnfant(f)
            val big = """{"note": "${"x".repeat(4100)}"}"""
            assertEquals("23514", sqlState { data.uneSaisie(f, e, "outing", details = big) })
            assertEquals("23514", sqlState { data.uneSaisie(f, e, "outing", details = "[1, 2]") })
        }
    }

    @Test
    fun `un type de saisie inconnu est refuse`() {
        TestData().use { data ->
            val f = data.unFoyer()
            assertEquals("23514", sqlState { data.uneSaisie(f, data.unEnfant(f), "pumping") })
        }
    }

    @Test
    fun `deux poches congelees du foyer ne partagent pas un numero, mais une poche utilisee le libere`() {
        TestData().use { data ->
            val f = data.unFoyer(congelateur = true)
            data.unePoche(f, numero = 7)
            assertEquals("23505", sqlState { data.unePoche(f, numero = 7) })
            data.unePoche(f, numero = 8, statut = "used")
            data.unePoche(f, numero = 8)
            // Un autre foyer a ses propres numéros.
            val autre = data.unFoyer(congelateur = true)
            data.unePoche(autre, numero = 7)
        }
    }

    @Test
    fun `une poche contient de 1 a 500 ml`() {
        TestData().use { data ->
            val f = data.unFoyer(congelateur = true)
            assertEquals("23514", sqlState { data.unePoche(f, numero = 1, quantiteMl = 0) })
            assertEquals("23514", sqlState { data.unePoche(f, numero = 1, quantiteMl = 501) })
            data.unePoche(f, numero = 1, quantiteMl = 500)
        }
    }

    @Test
    fun `un aidant n'a pas de fiche`() {
        TestData().use { data ->
            val f = data.unFoyer()
            val compte = data.unCompte()
            assertEquals(
                "23514",
                sqlState {
                    data.inHousehold(f.id) { conn ->
                        conn.prepareStatement("INSERT INTO memberships (household_id, account_id, role, person_id) VALUES (?, ?, 'caregiver', ?)").use {
                            it.setObject(1, f.id.value); it.setObject(2, compte.value); it.setObject(3, f.parentPerson.value); it.executeUpdate()
                        }
                    }
                },
            )
        }
    }

    @Test
    fun `un compte n'appartient qu'a un foyer`() {
        TestData().use { data ->
            val f1 = data.unFoyer()
            val f2 = data.unFoyer()
            assertEquals("23505", sqlState { data.unMembre(f2, role = "caregiver", compte = f1.parent) })
        }
    }

    @Test
    fun `une adresse e-mail ne sert qu'une fois, majuscules comprises`() {
        TestData().use { data ->
            val email = "alix.${UUID.randomUUID().toString().take(8)}@example.test"
            data.unCompte(email = email)
            assertEquals("23505", sqlState { data.unCompte(email = email.uppercase()) })
        }
    }

    @Test
    fun `supprimer un compte garde ses saisies, sans auteur`() {
        TestData().use { data ->
            val f = data.unFoyer()
            val aidant = data.unMembre(f, role = "caregiver")
            val enfant = data.unEnfant(f)
            val saisie = data.uneSaisie(f, enfant, "diaper", saisiePar = aidant)
            data.central { conn -> conn.prepareStatement("DELETE FROM accounts WHERE id = ?").use { it.setObject(1, aidant.value); it.executeUpdate() } }
            data.inHousehold(f.id) { conn ->
                conn.prepareStatement("SELECT entered_by FROM events WHERE id = ?").use {
                    it.setObject(1, saisie)
                    it.executeQuery().use { rs -> rs.next(); assertEquals(null, rs.getObject(1)) }
                }
                conn.prepareStatement("SELECT count(*) FROM memberships").use {
                    it.executeQuery().use { rs -> rs.next(); assertEquals(1, rs.getInt(1)) }
                }
            }
        }
    }

    @Test
    fun `supprimer un foyer supprime toutes ses lignes`() {
        TestData().use { data ->
            val f = data.unFoyer(congelateur = true)
            val e = data.unEnfant(f)
            data.unePrise(f, e, data.unMedicament(f, e))
            data.uneTetee(f, e)
            data.unePoche(f, numero = 1)
            data.uneMesure(f, e)
            data.inHousehold(f.id) { conn ->
                conn.prepareStatement("DELETE FROM households WHERE id = ?").use { it.setObject(1, f.id.value); it.executeUpdate() }
            }
            TestPostgres.superuserConnection().use { conn ->
                for (t in listOf("persons", "person_features", "memberships", "events", "medications", "freezer_bags", "growth_measurements")) {
                    conn.prepareStatement("SELECT count(*) FROM serelina.$t WHERE household_id = ?").use {
                        it.setObject(1, f.id.value)
                        it.executeQuery().use { rs -> rs.next(); assertEquals(0, rs.getInt(1), t) }
                    }
                }
            }
        }
    }

    @Test
    fun `seul un enfant a venir peut ne pas avoir de prenom, et un enfant a toujours une date`() {
        TestData().use { data ->
            val f = data.unFoyer()
            fun child(name: String?, birth: String?, due: String?) = data.inHousehold(f.id) { conn ->
                conn.prepareStatement(
                    "INSERT INTO persons (household_id, kind, display_name, sex, birth_date, due_date) VALUES (?, 'child', ?, 'unspecified', ?::date, ?::date)",
                ).use {
                    it.setObject(1, f.id.value); it.setString(2, name); it.setString(3, birth); it.setString(4, due); it.executeUpdate()
                }
            }
            child(null, null, "2026-06-01")
            assertEquals("23514", sqlState { child(null, "2026-01-12", null) })
            assertEquals("23514", sqlState { child("Léa", null, null) })
            assertEquals(
                "23514",
                sqlState {
                    data.inHousehold(f.id) { conn ->
                        conn.prepareStatement("UPDATE persons SET display_name = NULL WHERE id = ?").use { it.setObject(1, f.parentPerson.value); it.executeUpdate() }
                    }
                },
            )
        }
    }
}
