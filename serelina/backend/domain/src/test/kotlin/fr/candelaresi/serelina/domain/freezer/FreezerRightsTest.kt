package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.household.Role
import kotlin.test.Test
import kotlin.test.assertEquals

class FreezerRightsTest {
    private val sacha = AccountId.random()
    private val alix = AccountId.random()

    @Test
    fun `le stock est aux parents, l'aidant n'annule que sa decongelation`() {
        assertEquals(true, FreezerRights.canManageStock(Role.PARENT))
        assertEquals(false, FreezerRights.canManageStock(Role.CAREGIVER))
        assertEquals(true, FreezerRights.canUndoThaw(Role.PARENT, alix, thawedBy = sacha))
        assertEquals(true, FreezerRights.canUndoThaw(Role.CAREGIVER, sacha, thawedBy = sacha))
        assertEquals(false, FreezerRights.canUndoThaw(Role.CAREGIVER, sacha, thawedBy = alix))
        assertEquals(false, FreezerRights.canUndoThaw(Role.CAREGIVER, sacha, thawedBy = null))
    }
}
