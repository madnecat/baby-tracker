package fr.candelaresi.serelina.domain.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Mots de passe, adresses, prénoms, sessions (B-103 ; tests.md, « Mots de passe »). */
class AccountRulesTest {
    @Test
    fun `12 caracteres au moins, comptes en caracteres et pas en octets`() {
        assertEquals(PasswordPolicy.Problem.TOO_SHORT, PasswordPolicy.check("onze-caract"))
        assertNull(PasswordPolicy.check("douze-caract"))
        // 12 lettres accentuées : 24 octets en UTF-8, mais 12 caractères.
        assertNull(PasswordPolicy.check("éééééééééééé"))
        // Un émoji compte pour un caractère (deux unités UTF-16).
        assertEquals(PasswordPolicy.Problem.TOO_SHORT, PasswordPolicy.check("🍼".repeat(11)))
        assertEquals(PasswordPolicy.Problem.TOO_LONG, PasswordPolicy.check("a".repeat(1025)))
    }

    @Test
    fun `adresses, ASCII seulement, comme Jakarta Mail`() {
        for (ok in listOf("alix@example.test", "a.b+serelina@sous.example.test", "A@B.CO")) assertTrue(AccountRules.isValidEmail(ok), ok)
        for (bad in listOf("élise@example.test", "alix@exämple.test", "alix", "alix@", "@example.test", "alix@localhost",
            "alix@@example.test", "al ix@example.test", ".alix@example.test", "al..ix@example.test", "alix.@example.test",
            "a".repeat(250) + "@e.test")) {
            assertFalse(AccountRules.isValidEmail(bad), bad)
        }
        assertEquals("alix@example.test", AccountRules.normalizeEmail("  alix@example.test "))
    }

    @Test
    fun `prenom, 1 a 100 caracteres, sans caractere de controle`() {
        assertTrue(AccountRules.isValidDisplayName("Alix"))
        assertFalse(AccountRules.isValidDisplayName(AccountRules.normalizeDisplayName("   ")))
        assertFalse(AccountRules.isValidDisplayName("a".repeat(101)))
        assertFalse(AccountRules.isValidDisplayName("Al\u0000ix"))
    }

    @Test
    fun `la version des textes acceptes est une date`() {
        assertTrue(AccountRules.isConsentVersion("2027-01-01"))
        for (bad in listOf("", "1", "2027-13-01", "2027-02-31", "2027-1-1", "2027-01-01 ", "la dernière")) assertFalse(AccountRules.isConsentVersion(bad), bad)
    }

    @Test
    fun `une session n'est prolongee qu'une fois par heure au plus`() {
        val hour = 3_600_000L
        assertFalse(SessionRules.needsRefresh(lastUsedMillis = 0, nowMillis = hour - 1))
        assertTrue(SessionRules.needsRefresh(lastUsedMillis = 0, nowMillis = hour))
    }
}
