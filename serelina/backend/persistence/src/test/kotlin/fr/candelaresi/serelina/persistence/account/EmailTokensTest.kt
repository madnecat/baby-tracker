package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Les liens envoyés par e-mail ne servent qu'une fois, même cliqués deux fois en même temps
 * (tests.md, « Liens à usage unique », niveau 2 ; reporté de B-102 vers B-103).
 */
class EmailTokensTest {
    private val now = Instant.parse("2026-03-29T01:30:00Z")

    @Test
    fun `deux consommations simultanees du meme lien, exactement un succes`() {
        val account = TestData().use { it.unCompte() }
        val hash = "a".repeat(60) + UUID.randomUUID().toString().take(4)
        Database(TestPostgres.appSettings.copy(maxPoolSize = 8)).use { db ->
            db.central { insertEmailToken(hash, account, EmailTokenPurpose.VERIFY_EMAIL, now.plusSeconds(3600), now) }

            val tries = 8
            val start = CountDownLatch(1)
            val pool = Executors.newFixedThreadPool(tries)
            val results = (1..tries).map {
                pool.submit<AccountId?> {
                    start.await()
                    db.central { consumeEmailToken(hash, EmailTokenPurpose.VERIFY_EMAIL, now) }
                }
            }
            start.countDown()
            val winners = results.mapNotNull { it.get(10, TimeUnit.SECONDS) }
            pool.shutdown()
            assertEquals(listOf(account), winners)
        }
    }

    @Test
    fun `un lien expire, d'un autre usage, ou annule ne sert pas`() {
        val account = TestData().use { it.unCompte() }
        Database(TestPostgres.appSettings).use { db ->
            val expired = "b".repeat(60) + UUID.randomUUID().toString().take(4)
            val reset = "c".repeat(60) + UUID.randomUUID().toString().take(4)
            val revoked = "d".repeat(60) + UUID.randomUUID().toString().take(4)
            db.central {
                insertEmailToken(expired, account, EmailTokenPurpose.VERIFY_EMAIL, now, now.minusSeconds(60))
                insertEmailToken(reset, account, EmailTokenPurpose.RESET_PASSWORD, now.plusSeconds(3600), now)
                insertEmailToken(revoked, account, EmailTokenPurpose.VERIFY_EMAIL, now.plusSeconds(3600), now)
                revokeEmailTokens(account, EmailTokenPurpose.VERIFY_EMAIL, now)
            }
            db.central {
                assertNull(consumeEmailToken(expired, EmailTokenPurpose.VERIFY_EMAIL, now))
                assertNull(consumeEmailToken(reset, EmailTokenPurpose.VERIFY_EMAIL, now))
                assertNull(consumeEmailToken(revoked, EmailTokenPurpose.VERIFY_EMAIL, now))
                // Le lien de mot de passe oublié n'a pas été annulé par la confirmation d'adresse.
                assertNotNull(consumeEmailToken(reset, EmailTokenPurpose.RESET_PASSWORD, now))
            }
        }
    }

    @Test
    fun `le foyer d'un nouveau parent, foyer, fiche adulte et adhesion, sous la regle par ligne`() {
        val account = TestData().use { it.unCompte(prenom = "Noa") }
        Database(TestPostgres.appSettings).use { db ->
            val household = db.central { createHouseholdForParent(account, "Noa", HouseholdTimezone.trusted("Europe/Paris"), now) }
            val membership = assertNotNull(db.asAccount(account) { findMembership(account) })
            assertEquals(household, membership.householdId)
            assertEquals("parent", membership.role)
            db.inHousehold(household) {
                assertEquals("Europe/Paris", findHousehold(household)?.timezone?.value)
                assertEquals(listOf("adult" to "Noa"), listPersons(childrenOnly = false).map { it.kind to it.displayName })
                assertEquals(emptyList(), listPersons(childrenOnly = true))
            }
            // Sans foyer déclaré, rien n'est visible.
            db.central { assertNull(findHousehold(household)) }
        }
    }
}
