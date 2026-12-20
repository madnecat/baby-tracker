package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import kotlin.test.Test
import kotlin.test.assertEquals

/** Supprimer un enfant efface tout ce qui est à lui, et rien d'autre (B-106 ; base-de-donnees.md, clés `ON DELETE CASCADE`). */
class ChildrenTest {
    private val tables = listOf("events", "medications", "growth_measurements", "person_features")

    @Test
    fun `supprimer un enfant efface ses saisies, medicaments, mesures et fonctions, pas ceux des autres`() {
        TestData().use { data ->
            val foyer = data.unFoyer()
            val temoin = data.unFoyer()
            val lea = data.unEnfant(foyer)
            val tom = data.unEnfant(foyer)
            val autre = data.unEnfant(temoin)
            for ((f, enfant) in listOf(foyer to lea, foyer to tom, temoin to autre)) {
                data.uneTetee(f, enfant)
                data.unePrise(f, enfant, data.unMedicament(f, enfant))
                data.uneMesure(f, enfant)
            }
            // La personne affichée par le parent : Léa. Elle redevient vide.
            data.inHousehold(foyer.id) { conn ->
                conn.prepareStatement("INSERT INTO display_preferences (account_id, household_id, displayed_person_id) VALUES (?, ?, ?)").use {
                    it.setObject(1, foyer.parent.value); it.setObject(2, foyer.id.value); it.setObject(3, lea.value); it.executeUpdate()
                }
            }
            val before = counts(foyer.id.value)

            Database(TestPostgres.appSettings).use { db -> db.inHousehold(foyer.id) { deleteChild(foyer.id, lea) } }

            val after = counts(foyer.id.value)
            // Chaque table perd exactement les lignes de Léa : une saisie de tétée + une prise, un médicament, une mesure, ses fonctions.
            assertEquals(before.getValue("events") - 2, after.getValue("events"))
            assertEquals(before.getValue("medications") - 1, after.getValue("medications"))
            assertEquals(before.getValue("growth_measurements") - 1, after.getValue("growth_measurements"))
            assertEquals(0L, rows("SELECT count(*) FROM serelina.person_features WHERE person_id = '${lea.value}'"))
            assertEquals(1L, rows("SELECT count(*) FROM serelina.events WHERE person_id = '${autre.value}' AND type = 'breastfeeding'"))
            assertEquals(2L, rows("SELECT count(*) FROM serelina.events WHERE person_id = '${tom.value}'"))
            assertEquals(1L, rows("SELECT count(*) FROM serelina.display_preferences WHERE account_id = '${foyer.parent.value}' AND displayed_person_id IS NULL"))
        }
    }

    @Test
    fun `un enfant d'un autre foyer ne se supprime pas, meme sans la regle par ligne`() {
        TestData().use { data ->
            val foyer = data.unFoyer()
            val autre = data.unFoyer()
            val enfant = data.unEnfant(autre)
            Database(TestPostgres.appSettings).use { db -> db.inHousehold(foyer.id) { deleteChild(foyer.id, enfant) } }
            assertEquals(1L, rows("SELECT count(*) FROM serelina.persons WHERE id = '${enfant.value}'"))
        }
    }

    /** Le nombre de lignes de chaque table pour ce foyer seulement (les autres tests écrivent dans la même base). */
    private fun counts(household: java.util.UUID): Map<String, Long> =
        tables.associateWith { rows("SELECT count(*) FROM serelina.$it WHERE household_id = '$household'") }

    private fun rows(sql: String): Long =
        TestPostgres.superuserConnection().use { conn -> conn.createStatement().use { st -> st.executeQuery(sql).use { it.next(); it.getLong(1) } } }
}
