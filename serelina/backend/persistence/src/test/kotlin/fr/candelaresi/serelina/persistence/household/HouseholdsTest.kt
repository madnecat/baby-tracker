package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.account.setPendingInvitation
import fr.candelaresi.serelina.persistence.account.takePendingInvitation
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.domain.household.Invitation
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Les dépôts du foyer, des membres et des invitations (B-105), sous la règle par ligne (V003). */
class HouseholdsTest {
    private val now = Instant.parse("2026-03-29T01:30:00Z")

    private fun tokenHash() = UUID.randomUUID().toString().replace("-", "").repeat(2)

    @Test
    fun `le foyer d'un nouveau parent, foyer, fiche adulte et adhesion, sous la regle par ligne`() {
        val account = TestData().use { it.unCompte(prenom = "Noa") }
        Database(TestPostgres.appSettings).use { db ->
            val household = db.central { createHouseholdForParent(account, "Noa", HouseholdTimezone.trusted("Europe/Paris"), now) }
            val membership = assertNotNull(db.asAccount(account) { findMembership(account) })
            assertEquals(household, membership.householdId)
            assertEquals(Role.PARENT, membership.role)
            assertNotNull(membership.personId)
            db.inHousehold(household) {
                assertEquals("Europe/Paris", findHousehold(household)?.timezone?.value)
                assertEquals(listOf("adult" to "Noa"), listPersons(household, childrenOnly = false).map { it.kind.code to it.displayName })
                assertEquals(emptyList(), listPersons(household, childrenOnly = true))
                assertTrue(householdUsage(household, account).isEmpty)
            }
            // Sans foyer déclaré, rien n'est visible.
            db.central { assertNull(findHousehold(household)) }
        }
    }

    @Test
    fun `un foyer n'est plus vide avec un enfant, un autre membre ou une saisie`() {
        TestData().use { data ->
            val avecEnfant = data.unFoyer().also { data.unEnfant(it) }
            val avecMembre = data.unFoyer().also { data.unMembre(it) }
            val avecSaisie = data.unFoyer().also { data.uneTetee(it, it.parentPerson) }
            Database(TestPostgres.appSettings).use { db ->
                for ((foyer, attendu) in listOf(avecEnfant to "enfant", avecMembre to "membre", avecSaisie to "saisie")) {
                    val usage = db.inHousehold(foyer.id) { householdUsage(foyer.id, foyer.parent) }
                    assertFalse(usage.isEmpty, attendu)
                }
            }
        }
    }

    @Test
    fun `membres, changement de role et retrait`() {
        TestData().use { data ->
            val foyer = data.unFoyer()
            val aidant = data.unMembre(foyer, role = "caregiver")
            Database(TestPostgres.appSettings).use { db ->
                db.inHousehold(foyer.id) {
                    assertTrue(lockHousehold(foyer.id))
                    assertEquals(listOf(Role.PARENT, Role.CAREGIVER), listMembers(foyer.id).map { it.role })
                    updateMemberRole(foyer.id, aidant, Role.PARENT, "Camille", now)
                    assertEquals(2, loadHousehold(foyer.id).members.count { it.role == Role.PARENT })
                    // Devenu parent : une fiche adulte à son prénom.
                    assertTrue("Camille" in listPersons(foyer.id, childrenOnly = false).map { it.displayName })
                    updateMemberRole(foyer.id, foyer.parent, Role.CAREGIVER, "inutilisé", now)
                    deleteMembership(foyer.id, foyer.parent)
                    assertEquals(listOf(aidant), loadHousehold(foyer.id).members.map { it.accountId })
                    // La fiche de l'ancien parent reste, avec ses saisies.
                    assertTrue(listPersons(foyer.id, childrenOnly = false).any { it.id == foyer.parentPerson })
                }
            }
        }
    }

    @Test
    fun `une invitation se lit par son lien, puis ne sert qu'une fois meme avec des clics simultanes`() {
        val foyer = TestData().use { it.unFoyer() }
        val invites = TestData().use { data -> (1..8).map { data.unCompte() } }
        val hash = tokenHash()
        Database(TestPostgres.appSettings.copy(maxPoolSize = 8)).use { db ->
            val invitation = Invitation.create(foyer.id, Role.CAREGIVER, now)
            db.inHousehold(foyer.id) {
                insertInvitation(invitation, hash, foyer.parent)
                assertEquals(listOf(invitation.id), listPendingInvitations(foyer.id, now).map { it.id })
            }
            val read = assertNotNull(db.central { findInvitationByToken(hash) })
            assertEquals(foyer.id, read.invitation.householdId)
            assertNotNull(read.inviterName)
            // Sans le lien ni le foyer, l'invitation est invisible.
            db.central { assertNull(findInvitationByToken(tokenHash())) }

            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(invites.size)
            val results = invites.map { account ->
                pool.submit<AccountId?> {
                    start.await()
                    db.central {
                        declare(Database.HOUSEHOLD_SETTING, foyer.id.value.toString())
                        consumeInvitation(foyer.id, hash, account, now)?.let { account }
                    }
                }
            }
            start.countDown()
            val winners = results.mapNotNull { it.get(10, TimeUnit.SECONDS) }
            pool.shutdown()
            assertEquals(1, winners.size)
            db.inHousehold(foyer.id) { assertEquals(emptyList(), listPendingInvitations(foyer.id, now)) }
        }
    }

    @Test
    fun `une invitation annulee ou expiree ne sert pas`() {
        val foyer = TestData().use { it.unFoyer() }
        val invite = TestData().use { it.unCompte() }
        Database(TestPostgres.appSettings).use { db ->
            val revoked = Invitation.create(foyer.id, Role.PARENT, now)
            val expired = Invitation.create(foyer.id, Role.PARENT, now.minusSeconds(8 * 24 * 3600))
            val revokedHash = tokenHash()
            val expiredHash = tokenHash()
            db.inHousehold(foyer.id) {
                insertInvitation(revoked, revokedHash, foyer.parent)
                insertInvitation(expired, expiredHash, foyer.parent)
                assertEquals(listOf(revoked.id), listPendingInvitations(foyer.id, now).map { it.id })
                assertTrue(revokeInvitation(foyer.id, revoked.id, now))
                assertFalse(revokeInvitation(foyer.id, revoked.id, now))
                assertFalse(revokeInvitation(foyer.id, expired.id, now))
                assertNull(consumeInvitation(foyer.id, revokedHash, invite, now))
                assertNull(consumeInvitation(foyer.id, expiredHash, invite, now))
            }
        }
    }

    @Test
    fun `l'invitation notee a l'inscription ne se lit qu'une fois`() {
        val account = TestData().use { it.unCompte() }
        Database(TestPostgres.appSettings).use { db ->
            val hash = tokenHash()
            db.central { setPendingInvitation(account, hash) }
            assertEquals(hash, db.central { takePendingInvitation(account) })
            assertNull(db.central { takePendingInvitation(account) })
        }
    }

    @Test
    fun `l'invitation notee a l'inscription ne se lit qu'une fois, meme en parallele`() {
        val account = TestData().use { it.unCompte() }
        Database(TestPostgres.appSettings.copy(maxPoolSize = 8)).use { db ->
            val hash = tokenHash()
            db.central { setPendingInvitation(account, hash) }
            val pool = Executors.newFixedThreadPool(8)
            val start = CountDownLatch(1)
            val results = (1..8).map { pool.submit<String?> { start.await(); db.central { takePendingInvitation(account) } } }
            start.countDown()
            val read = results.map { it.get(30, TimeUnit.SECONDS) }
            pool.shutdown()
            assertEquals(listOf(hash), read.filterNotNull())
        }
    }

    @Test
    fun `parents d'abord meme arrives apres un aidant, avec le nombre de saisies de chacun`() {
        TestData().use { data ->
            val foyer = data.unFoyer()
            val enfant = data.unEnfant(foyer)
            val aidant = data.unMembre(foyer, role = "caregiver")
            val second = data.unMembre(foyer, role = "parent")
            data.uneTetee(foyer, enfant)
            data.uneTetee(foyer, enfant)
            data.uneSaisie(foyer, enfant, "diaper", details = """{"wet": true, "dirty": false}""", saisiePar = aidant)
            Database(TestPostgres.appSettings).use { db ->
                val members = db.inHousehold(foyer.id) { listMembers(foyer.id) }
                assertEquals(listOf(foyer.parent, second, aidant), members.map { it.accountId })
                assertEquals(listOf(2, 0, 1), members.map { it.entryCount })
            }
        }
    }

    @Test
    fun `le verrou partage attend un changement de membres en cours`() {
        val foyer = TestData().use { it.unFoyer() }
        Database(TestPostgres.appSettings.copy(maxPoolSize = 4)).use { db ->
            val pool = Executors.newSingleThreadExecutor()
            val locked = CountDownLatch(1)
            val release = CountDownLatch(1)
            val writer = pool.submit {
                db.inHousehold(foyer.id) {
                    lockHousehold(foyer.id)
                    locked.countDown()
                    release.await(30, TimeUnit.SECONDS)
                }
            }
            assertTrue(locked.await(30, TimeUnit.SECONDS))
            // Pendant le changement : le verrou partagé n'est pas accordé (NOWAIT échouerait, un délai court suffit).
            val blocked = runCatching {
                db.inHousehold(foyer.id) {
                    exec("SET LOCAL lock_timeout = '200ms'")
                    shareLockHousehold(foyer.id)
                }
            }
            assertTrue(blocked.isFailure)
            release.countDown()
            writer.get(30, TimeUnit.SECONDS)
            pool.shutdown()
            assertTrue(db.inHousehold(foyer.id) { shareLockHousehold(foyer.id) })
        }
    }

    @Test
    fun `supprimer un foyer emporte ses adhesions et ses personnes`() {
        val foyer = TestData().use { it.unFoyer() }
        Database(TestPostgres.appSettings).use { db ->
            db.inHousehold(foyer.id) { deleteHousehold(foyer.id) }
            assertNull(db.asAccount(foyer.parent) { findMembership(foyer.parent) })
        }
    }
}
