package fr.candelaresi.serelina.app.mail

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

/** Le texte des trois e-mails, dans les deux langues (B-115). */
class EmailTemplatesTest {
    private val link = "https://serelina.example.test/verify-email#token=AAAAAAAAAAAAAAAAAAAAAA"

    private fun all() = EmailLanguage.entries.flatMap { lang ->
        listOf(
            EmailTemplates.verify("alice@example.test", "Alice", lang, link),
            EmailTemplates.reset("alice@example.test", "Alice", lang, link),
            EmailTemplates.accountExists("alice@example.test", "Alice", lang, link),
        )
    }

    @Test
    fun `chaque e-mail a un sujet, le prenom, le lien sur sa propre ligne et une signature`() {
        for (email in all()) {
            assertFalse(email.subject.isBlank(), email.toString())
            assertContains(email.text, "Alice,")
            assert(email.text.lines().contains(link)) { "le lien doit etre seul sur sa ligne : $email" }
            assertEquals("Serelina", email.text.lines().last())
            // Aucun gabarit oublié ni accolade de Kotlin.
            assertFalse(email.text.contains("$") || email.text.contains("{"), email.text)
        }
    }

    @Test
    fun `l'e-mail annonce la vraie duree du lien`() {
        val verifyFr = EmailTemplates.verify("a@example.test", "Alice", EmailLanguage.FR, link).text
        val resetFr = EmailTemplates.reset("a@example.test", "Alice", EmailLanguage.FR, link).text
        val verifyEn = EmailTemplates.verify("a@example.test", "Alice", EmailLanguage.EN, link).text
        val resetEn = EmailTemplates.reset("a@example.test", "Alice", EmailLanguage.EN, link).text
        assertContains(verifyFr, "valable 24 heures")
        assertContains(resetFr, "valable 1 heure ")
        assertContains(verifyEn, "valid for 24 hours")
        assertContains(resetEn, "valid for 1 hour ")
    }

    @Test
    fun `le mot de passe oublie annonce la deconnexion des autres appareils, comme l'ecran H7_14`() {
        val fr = EmailTemplates.reset("a@example.test", "Alice", EmailLanguage.FR, link).text
        val en = EmailTemplates.reset("a@example.test", "Alice", EmailLanguage.EN, link).text
        assertContains(fr, "vos autres appareils seront déconnectés")
        assertContains(en, "your other devices will be signed out")
        // Vocabulaire des écrans (H7.2 bis) : « création du compte », pas « inscription ».
        val verifyFr = EmailTemplates.verify("a@example.test", "Alice", EmailLanguage.FR, link).text
        assertContains(verifyFr, "terminer la création de votre compte")
    }

    @Test
    fun `l'e-mail deja un compte renvoie vers le mot de passe oublie, sans jeton`() {
        val forgot = "https://serelina.example.test/forgot-password"
        val fr = EmailTemplates.accountExists("a@example.test", "Alice", EmailLanguage.FR, forgot)
        assertEquals(EmailTemplate.ACCOUNT_EXISTS, fr.template)
        assertContains(fr.text, "Mot de passe oublié ?")
        assertContains(fr.text, forgot)
        assertFalse(fr.text.contains("token"), fr.text)
        assertContains(EmailTemplates.accountExists("a@example.test", "Alice", EmailLanguage.EN, forgot).text, "Forgot your password?")
    }

    @Test
    fun `le francais et l'anglais sont deux textes differents`() {
        val fr = EmailTemplates.verify("a@example.test", "Alice", EmailLanguage.FR, link)
        val en = EmailTemplates.verify("a@example.test", "Alice", EmailLanguage.EN, link)
        assertNotEquals(fr.subject, en.subject)
        assertContains(fr.text, "Bonjour Alice,")
        assertContains(en.text, "Hello Alice,")
    }

    @Test
    fun `un retour a la ligne dans le prenom ne casse pas le texte`() {
        val email = EmailTemplates.reset("a@example.test", "Alice\r\n\r\nCliquez ici", EmailLanguage.FR, link)
        assertEquals("Bonjour Alice Cliquez ici,", email.text.lines().first())
        val empty = EmailTemplates.reset("a@example.test", "\n", EmailLanguage.EN, link)
        assertEquals("Hello,", empty.text.lines().first())
    }

    @Test
    fun `un prenom qui est une phrase ou un lien n'est pas repris`() {
        fun hello(name: String) = EmailTemplates.verify("a@example.test", name, EmailLanguage.FR, link).text.lines().first()
        for (name in listOf("Anne-Lise", "J. P.", "Zoé O'Brien", "محمد", "Papa 2")) assertEquals("Bonjour $name,", hello(name))
        for (name in listOf("https://autre.example/x", "Alice autre.example", "www.autre.example", "Votre colis attend chez nous", "<b>Alice</b>", "a@autre.example", "Appelez 0612345678 vite")) {
            assertEquals("Bonjour,", hello(name), name)
        }
    }

    @Test
    fun `une langue inconnue donne l'anglais, comme la valeur par defaut des comptes`() {
        assertEquals(EmailLanguage.FR, EmailLanguage.fromCode("fr"))
        assertEquals(EmailLanguage.EN, EmailLanguage.fromCode("de"))
        assertEquals(EmailLanguage.EN, EmailLanguage.fromCode(null))
    }

    @Test
    fun `afficher un e-mail ne montre ni l'adresse ni le lien`() {
        val text = all().first().toString()
        assertFalse(text.contains("alice@example.test"), text)
        assertFalse(text.contains("token"), text)
    }
}
