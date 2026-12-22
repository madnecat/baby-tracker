package fr.candelaresi.serelina.domain.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** La règle « un foyer a toujours au moins un parent » (B-105). */
class HouseholdTest {
    private val parent = AccountId.random()
    private val secondParent = AccountId.random()
    private val caregiver = AccountId.random()

    private fun household(vararg members: Pair<AccountId, Role>) =
        Household(HouseholdId.random(), members.map { Household.Member(it.first, it.second) })

    @Test
    fun `le dernier parent ne peut pas partir`() {
        val h = household(parent to Role.PARENT, caregiver to Role.CAREGIVER)
        assertEquals(MemberRemoval.LastParent, h.remove(parent))
    }

    @Test
    fun `avec un second parent, l'un peut partir`() {
        val h = household(parent to Role.PARENT, secondParent to Role.PARENT)
        val removed = assertIs<MemberRemoval.Done>(h.remove(parent)).household
        assertEquals(listOf(secondParent), removed.members.map { it.accountId })
    }

    @Test
    fun `un aidant se retire, et un inconnu n'est pas membre`() {
        val h = household(parent to Role.PARENT, caregiver to Role.CAREGIVER)
        assertIs<MemberRemoval.Done>(h.remove(caregiver))
        assertEquals(MemberRemoval.NotMember, h.remove(AccountId.random()))
    }

    @Test
    fun `un compte supprime laisse le foyer s'il reste un parent, sinon tout le foyer part`() {
        val two = household(parent to Role.PARENT, secondParent to Role.PARENT, caregiver to Role.CAREGIVER)
        assertEquals(AccountClosure.HouseholdStays, two.closeAccount(parent))
        assertEquals(AccountClosure.HouseholdStays, two.closeAccount(caregiver))
        val one = household(parent to Role.PARENT, caregiver to Role.CAREGIVER)
        assertEquals(AccountClosure.HouseholdEnds(listOf(caregiver)), one.closeAccount(parent))
        assertEquals(AccountClosure.HouseholdEnds(emptyList()), household(parent to Role.PARENT).closeAccount(parent))
        assertEquals(null, one.closeAccount(AccountId.random()))
    }

    @Test
    fun `seul un parent gere le foyer`() {
        val h = household(parent to Role.PARENT, caregiver to Role.CAREGIVER)
        assertTrue(h.canManage(parent))
        assertFalse(h.canManage(caregiver))
        assertFalse(h.canManage(AccountId.random()))
    }

    @Test
    fun `les roles de l'API`() {
        assertEquals(Role.CAREGIVER, Role.parse("caregiver"))
        assertEquals(null, Role.parse("admin"))
        assertEquals(null, Role.parse("Parent"))
    }
}
