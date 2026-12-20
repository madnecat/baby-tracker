package fr.candelaresi.serelina.domain.household

import fr.candelaresi.serelina.domain.HouseholdId
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** L'invitation : 7 jours, usage unique, annulable, et qui peut l'accepter (B-105). */
class InvitationTest {
    private val now = Instant.parse("2026-03-29T01:30:00Z")
    private val target = HouseholdId.random()
    private val invitation = Invitation.create(target, Role.CAREGIVER, now)
    private val empty = HouseholdUsage(otherMembers = 0, otherPersons = 0, records = 0)

    @Test
    fun `valable 7 jours, puis plus en attente`() {
        assertEquals(Instant.parse("2026-04-05T01:30:00Z"), invitation.expiresAt)
        assertTrue(invitation.isPending(now.plusSeconds(7 * 24 * 3600 - 1)))
        assertFalse(invitation.isPending(invitation.expiresAt))
    }

    @Test
    fun `utilisee ou annulee, elle n'est plus en attente`() {
        assertFalse(invitation.copy(usedAt = now).isPending(now))
        assertFalse(invitation.copy(revokedAt = now).isPending(now))
    }

    @Test
    fun `un compte sans foyer, ou avec un foyer vide, peut l'accepter`() {
        assertNull(invitation.joinRefusal(current = null, currentUsage = null))
        assertNull(invitation.joinRefusal(current = HouseholdId.random(), currentUsage = empty))
    }

    @Test
    fun `deja membre, ou un foyer actuel qui n'est pas vide`() {
        assertEquals(JoinRefusal.ALREADY_MEMBER, invitation.joinRefusal(current = target, currentUsage = empty))
        for (usage in listOf(empty.copy(otherMembers = 1), empty.copy(otherPersons = 1), empty.copy(records = 3))) {
            assertEquals(JoinRefusal.CURRENT_HOUSEHOLD_NOT_EMPTY, invitation.joinRefusal(HouseholdId.random(), usage))
        }
    }
}
