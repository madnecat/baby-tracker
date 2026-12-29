package fr.candelaresi.serelina.domain.account

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame

/** L'objet métier `Account` et `EmailAddress` (DDD léger, B-103). */
class AccountTest {
    private val now = Instant.parse("2026-03-29T01:30:00Z")
    private val email = checkNotNull(EmailAddress.parse(" alix@example.test "))
    private val fresh = Account.signup(email, "hachage", "Alix", "fr", "2027-01-01", now)

    @Test
    fun `une adresse n'existe que valide, sans espaces`() {
        assertEquals("alix@example.test", email.value)
        assertNull(EmailAddress.parse("élise@example.test"))
        assertNull(EmailAddress.parse("pas-une-adresse"))
        assertEquals("alix@example.test", EmailAddress.parse("ALIX@example.test")!!.key())
        assertEquals("EmailAddress(***)", email.toString())
    }

    @Test
    fun `un compte inscrit n'est pas confirme, et ne peut pas se connecter`() {
        assertEquals(now to "2027-01-01", fresh.healthConsentAt to fresh.consentVersion)
        assertEquals(SignInRefusal.UNVERIFIED, fresh.signInRefusal())
        assertNull(fresh.verify(now).signInRefusal())
        assertEquals(SignInRefusal.BLOCKED, fresh.verify(now).copy(blockedAt = now).signInRefusal())
    }

    @Test
    fun `une nouvelle inscription remplace un compte non confirme, jamais un compte confirme`() {
        val later = now.plusSeconds(120)
        val replaced = assertIs<SignupAgain.Replaced>(fresh.signupAgain("autre", "Basile", "en", "2027-06-01", later)).account
        assertEquals(listOf("autre", "Basile", "en"), listOf(replaced.passwordHash, replaced.displayName, replaced.language))
        assertEquals(fresh.id, replaced.id)
        // L'accord aussi est celui de la nouvelle inscription : sa date et sa version.
        assertEquals(later to "2027-06-01", replaced.healthConsentAt to replaced.consentVersion)
        assertSame(SignupAgain.AlreadyVerified, fresh.verify(now).signupAgain("autre", "Basile", "en", "2027-06-01", later))
    }

    @Test
    fun `un compte bloque ne se confirme pas, et confirmer deux fois ne change rien`() {
        assertFailsWith<IllegalStateException> { fresh.copy(blockedAt = now).verify(now) }
        val verified = fresh.verify(now)
        assertSame(verified, verified.verify(now.plusSeconds(60)))
    }

    @Test
    fun `bloque avant d'etre confirme - une nouvelle inscription ne change rien`() {
        val blocked = fresh.copy(blockedAt = now)
        assertEquals(SignInRefusal.BLOCKED, blocked.signInRefusal())
        assertSame(SignupAgain.Blocked, blocked.signupAgain("autre", "Basile", "en", null, now))
        assertEquals(
            listOf(AccountStatus.BLOCKED, AccountStatus.UNVERIFIED, AccountStatus.ACTIVE),
            listOf(blocked, fresh, fresh.verify(now)).map { it.status },
        )
    }
}
