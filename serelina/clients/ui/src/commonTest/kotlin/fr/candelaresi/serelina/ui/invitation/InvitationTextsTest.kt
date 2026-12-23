package fr.candelaresi.serelina.ui.invitation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class InvitationTextsTest {
    @Test
    fun de_s_elide_devant_une_voyelle_ou_un_h() {
        assertEquals("de Léa", frenchOf("Léa"))
        assertEquals("d’Emma", frenchOf("Emma"))
        assertEquals("d’Élise", frenchOf("Élise"))
        assertEquals("d’Hugo", frenchOf("Hugo"))
        assertEquals("d’Yves", frenchOf("Yves"))
        assertEquals("de Yann", frenchOf("Yann"))
    }

    @Test
    fun les_jours_restants_comptent_le_jour_entame_et_au_moins_un() {
        val now = Instant.parse("2026-12-23T12:00:00Z")
        assertEquals(7, daysLeft("2026-12-30T11:59:00Z", now))
        assertEquals(5, daysLeft("2026-12-27T13:00:00Z", now))
        assertEquals(1, daysLeft("2026-12-23T11:00:00Z", now))
        assertNull(daysLeft("demain", now))
    }
}
