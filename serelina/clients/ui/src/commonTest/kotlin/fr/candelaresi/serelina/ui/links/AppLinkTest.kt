package fr.candelaresi.serelina.ui.links

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppLinkTest {
    @Test
    fun les_trois_liens_sont_reconnus() {
        assertEquals(AppLink.VerifyEmail("abc-1"), AppLink.parse("https://app.example.test/verify-email#token=abc-1"))
        assertEquals(AppLink.ResetPassword("d_2"), AppLink.parse("https://app.example.test/reset-password#token=d_2"))
        assertEquals(AppLink.Invitation("E3"), AppLink.parse("https://app.example.test/invitation#token=E3"))
    }

    @Test
    fun un_message_colle_en_entier_convient() {
        val message = "Camille vous invite sur Serelina :\nhttps://app.example.test/invitation#token=abc123.\nÀ bientôt !"
        assertEquals(AppLink.Invitation("abc123"), AppLink.parse(message))
    }

    @Test
    fun un_texte_sans_lien_ne_donne_rien() {
        assertNull(AppLink.parse("Voici le code : abc123"))
        assertNull(AppLink.parse("https://app.example.test/invitation"))
    }
}
