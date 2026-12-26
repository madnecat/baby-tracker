package fr.candelaresi.serelina.ui.freezer

import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class BagDraftTest {
    private val bag = FreezerBagResponse("a", 3, 100, "2025-08-02", "2025-12-02", "frozen", notes = "matin")

    @Test
    fun la_date_limite_choisie_reste_celle_calculee_suit_la_congelation() {
        val today = LocalDate(2025, 12, 1)
        val moved = LocalDate(2025, 8, 10)
        assertEquals("2025-12-10", BagDraft.of(bag).frozenOn(moved, other = true, today).toChanges(bag, "matin").expiresOn)
        val chosen = bag.copy(expiresOn = "2025-12-20")
        assertEquals(UpdateFreezerBagRequest(frozenOn = "2025-08-10"), BagDraft.of(chosen).frozenOn(moved, other = true, today).toChanges(chosen, "matin"))
    }

    @Test
    fun seul_ce_qui_change_part() {
        assertEquals(UpdateFreezerBagRequest(), BagDraft.of(bag).toChanges(bag, " matin "))
        assertEquals(UpdateFreezerBagRequest(quantityMl = 120), BagDraft.of(bag).copy(quantityMl = 120, reference = 3).toChanges(bag, "matin"))
    }

    @Test
    fun une_note_videe_efface_l_ancienne() = assertEquals(UpdateFreezerBagRequest(notes = ""), BagDraft.of(bag).toChanges(bag, " "))
}
