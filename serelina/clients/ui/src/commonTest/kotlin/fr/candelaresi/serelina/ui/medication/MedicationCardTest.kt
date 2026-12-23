package fr.candelaresi.serelina.ui.medication

import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.MedicationStateResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MedicationCardTest {
    private val sachet = MedicationResponse("1", "lea", "Smecta", null, 1.0, "sachet", 300, false, 2, MedicationStateResponse(true, dosesLast24h = 0))

    @Test
    fun rien_n_est_choisi_d_office() {
        val card = MedicationCard(preset = "paracetamol")
        assertNull(card.toRequest(""))
        assertNull(card.copy(rhythm = Rhythm.Every(360)).toRequest(""))
        assertNotNull(card.copy(rhythm = Rhythm.Every(360), limit = NO_LIMIT).toRequest(""))
    }

    @Test
    fun une_fois_par_jour_ne_demande_pas_de_maximum() {
        val request = MedicationCard(preset = "vitamin_d", rhythm = Rhythm.Daily, limit = 4).toRequest("")
        assertEquals(MedicationRequest(presetKey = "vitamin_d", doseUnit = "ml", daily = true), request)
    }

    @Test
    fun un_nom_tape_ne_peut_pas_etre_vide() {
        val card = MedicationCard(typed = true, rhythm = Rhythm.OnDemand, limit = NO_LIMIT)
        assertNull(card.toRequest("  "))
        assertEquals("Doliprane", card.toRequest(" Doliprane ")?.name)
    }

    @Test
    fun une_fiche_se_rend_telle_qu_elle_est() {
        assertEquals(MedicationRequest(null, "Smecta", 1.0, "sachet", 300, false, 2), MedicationCard.of(sachet).toRequest("Smecta"))
    }

    @Test
    fun une_seule_fiche_par_medicament() {
        assertEquals(sachet, MedicationCard(typed = true).existingIn(listOf(sachet), "smecta "))
        assertNull(MedicationCard(preset = "iron").existingIn(listOf(sachet), "smecta"))
        assertEquals("p", MedicationCard(preset = "iron").existingIn(listOf(sachet.copy(id = "p", name = "Iron", presetKey = "iron")), "")?.id)
    }

    @Test
    fun un_nom_suggere_tape_a_la_main_ne_fait_pas_une_deuxieme_fiche() {
        val names = mapOf("paracetamol" to "Paracétamol")
        val typed = MedicationCard(typed = true).recognized(" paracetamol ", names)
        assertEquals("paracetamol", typed.preset)
        assertEquals("p", typed.existingIn(listOf(sachet.copy(id = "p", name = "Paracetamol", presetKey = "paracetamol")), "paracetamol", "Paracétamol")?.id)
        // Et l'inverse : la fiche écrite à la main existe, on touche la pastille.
        assertEquals("p", MedicationCard(preset = "paracetamol").existingIn(listOf(sachet.copy(id = "p", name = "PARACETAMOL")), "", "Paracétamol")?.id)
        assertEquals(MedicationCard(typed = true), MedicationCard(typed = true).recognized("Smecta", names))
    }
}
