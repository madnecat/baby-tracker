package fr.candelaresi.serelina.app.mail

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** La version HTML des trois e-mails (B-118) : le bon lien, rien à télécharger, un prénom sans danger. */
class EmailHtmlTest {
    private val link = "https://serelina.example.test/verify-email#token=AAAAAAAAAAAAAAAAAAAAAA"

    private fun all(name: String = "Alice") = EmailLanguage.entries.flatMap { lang ->
        listOf(
            EmailTemplates.verify("alice@example.test", name, lang, link),
            EmailTemplates.reset("alice@example.test", name, lang, link),
            EmailTemplates.accountExists("alice@example.test", name, lang, link),
        )
    }

    @Test
    fun `le bouton et le lien ecrit dessous menent au meme endroit, et nulle part ailleurs`() {
        for (email in all()) {
            val targets = Regex("href=\"([^\"]*)\"").findAll(email.html).map { it.groupValues[1] }.toList()
            assertEquals(listOf(link, link), targets, email.toString())
            assertContains(email.html, ">$link</a>")
            assertContains(email.html, "Alice,")
            assertContains(email.html, "<title>${email.subject}</title>")
        }
    }

    @Test
    fun `aucune image ni feuille de style n'est telechargee`() {
        for (email in all()) {
            val sources = Regex("src=\"([^\"]*)\"").findAll(email.html).map { it.groupValues[1] }.toList()
            assertEquals(listOf("cid:${EmailHtml.BANNER_CID}"), sources)
            assertFalse(email.html.contains("url(") || email.html.contains("<link"), email.toString())
        }
    }

    @Test
    fun `la version HTML annonce la vraie duree du lien`() {
        fun html(email: OutgoingEmail) = email.html
        assertContains(html(EmailTemplates.verify("a@example.test", "Alice", EmailLanguage.FR, link)), "Ce lien est valable 24 heures")
        assertContains(html(EmailTemplates.reset("a@example.test", "Alice", EmailLanguage.EN, link)), "This link is valid for 1 hour ")
    }

    @Test
    fun `un prenom avec une balise n'est pas repris`() {
        for (email in all("<a href=\"https://evil.example\">Alice</a>")) assertFalse("evil.example" in email.html, email.toString())
    }

    @Test
    fun `la mise en page echappe le texte qu'elle recoit`() {
        val name = "<a href=\"https://evil.example\">Alice</a> & Bob"
        val html = EmailHtml.render("Sujet", EmailBodies.verify(EmailLanguage.FR, "Bonjour $name,", "24 heures", "https://serelina.example.test/"))
        assertFalse("<a href=\"https://evil.example" in html)
        assertContains(html, "&lt;a href=&quot;https://evil.example&quot;&gt;Alice&lt;/a&gt; &amp; Bob,")
    }
}
