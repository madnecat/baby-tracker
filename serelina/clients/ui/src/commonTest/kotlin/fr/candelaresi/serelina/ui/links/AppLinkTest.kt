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
    fun le_bouton_de_la_page_de_secours_donne_le_meme_lien() {
        assertEquals(AppLink.ResetPassword("d_2"), AppLink.parse("serelina://open/reset-password#token=d_2"))
        assertEquals(AppLink.ForgotPassword, AppLink.parse("serelina://open/forgot-password"))
    }

    @Test
    fun le_lien_mot_de_passe_oublie_n_a_pas_de_jeton() {
        assertEquals(AppLink.ForgotPassword, AppLink.parse("https://app.example.test/forgot-password"))
        assertNull(AppLink.parse("https://app.example.test/forgot-password-2"))
    }

    @Test
    fun les_parametres_de_suivi_ne_cachent_pas_le_jeton() {
        assertEquals(AppLink.Invitation("E3"), AppLink.parse("https://app.example.test/invitation?fbclid=1&x=2#token=E3"))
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
