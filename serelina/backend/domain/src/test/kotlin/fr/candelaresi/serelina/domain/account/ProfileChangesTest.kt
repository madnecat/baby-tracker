package fr.candelaresi.serelina.domain.account

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Les réglages d'un compte (B-113) : seulement ce qui est envoyé change, et le premier champ faux est nommé. */
class ProfileChangesTest {
    private fun valid(displayName: String? = null, language: String? = null, units: String? = null, theme: String? = null) =
        assertIs<ProfileResult.Valid>(ProfileChanges.check(displayName, language, units, theme)).changes

    private fun refusedField(displayName: String? = null, language: String? = null, units: String? = null, theme: String? = null) =
        assertIs<ProfileResult.Invalid>(ProfileChanges.check(displayName, language, units, theme)).field

    @Test
    fun `rien d'envoye, rien ne change`() {
        assertTrue(valid().isEmpty)
    }

    @Test
    fun `le prenom est nettoye, et un prenom vide ou trop long est refuse`() {
        assertEquals("Alix", valid(displayName = "  Alix ").displayName)
        assertEquals("displayName", refusedField(displayName = "   "))
        assertEquals("displayName", refusedField(displayName = "a".repeat(AccountRules.DISPLAY_NAME_MAX + 1)))
    }

    @Test
    fun `auto efface le choix d'apparence, l'absence de theme n'y touche pas`() {
        assertEquals(ThemeChoice(null), valid(theme = "auto").theme)
        assertEquals(ThemeChoice("dark"), valid(theme = "dark").theme)
        assertNull(valid(units = "imperial").theme)
    }

    @Test
    fun `une langue, une unite ou un theme inconnus sont refuses`() {
        assertEquals("language", refusedField(language = "de"))
        assertEquals("units", refusedField(units = "kg"))
        assertEquals("theme", refusedField(theme = "Dark"))
    }
}
