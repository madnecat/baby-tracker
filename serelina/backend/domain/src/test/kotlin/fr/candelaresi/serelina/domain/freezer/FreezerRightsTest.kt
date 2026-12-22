package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.domain.household.Role
import java.time.Instant
import java.time.LocalDate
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

    @Test
    fun `la carte de l'aidant - une poche au congelateur, ou une decongelation a lui encore annulable`() {
        val thawedAt = Instant.parse("2026-10-25T10:00:00Z")
        val day = LocalDate.parse("2026-10-25")
        val frozen = FreezerBag(FreezerBagId.random(), 1, 120, day, day.plusMonths(4), BagStatus.FROZEN, statusAt = null, notes = null)
        val thawed = frozen.copy(status = BagStatus.USED, statusAt = thawedAt)
        fun card(bag: FreezerBag?, by: AccountId?, minutes: Long = 0): Boolean {
            val freezer = Freezer(listOfNotNull(bag), HouseholdTimezone.trusted("Europe/Paris"), thawedAt.plusSeconds(minutes * 60))
            return FreezerRights.caregiverHasAction(freezer, sacha, bag?.let { mapOf(it.id to by) }.orEmpty())
        }
        assertEquals(false, card(null, by = null))
        assertEquals(true, card(frozen, by = null))
        assertEquals(true, card(thawed, by = sacha, minutes = 59))
        assertEquals(false, card(thawed, by = sacha, minutes = 60))
        assertEquals(false, card(thawed, by = alix))
        assertEquals(false, card(thawed, by = null))
    }
}
