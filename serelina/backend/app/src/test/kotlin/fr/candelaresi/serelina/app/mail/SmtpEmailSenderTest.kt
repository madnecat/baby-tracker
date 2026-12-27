package fr.candelaresi.serelina.app.mail

import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.GreenMailUtil
import com.icegreen.greenmail.util.ServerSetupTest
import fr.candelaresi.serelina.app.FIXED_CLOCK
import fr.candelaresi.serelina.app.config.MailOptions
import fr.candelaresi.serelina.app.config.SmtpSecurity
import jakarta.mail.MessagingException
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeBodyPart
import jakarta.mail.internet.MimeMultipart
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * L'envoi SMTP réel, contre un serveur SMTP en mémoire (GreenMail) : ce que le parent recevrait
 * vraiment, en-têtes compris. Le serveur de test n'est pas chiffré : on vérifie aussi qu'avec
 * `TLS` ou `STARTTLS`, l'app refuse de lui parler en clair.
 */
class SmtpEmailSenderTest {
    private val smtp = GreenMail(ServerSetupTest.SMTP.dynamicPort())
    private val link = "https://serelina.example.test/verify-email#token=Zm9vYmFyLWZpY3RpZi1qZXRvbi0xMjM0"

    @BeforeTest
    fun start() = smtp.start()

    @AfterTest
    fun stop() = smtp.stop()

    private fun options(security: SmtpSecurity) = MailOptions(
        host = "127.0.0.1",
        port = smtp.smtp.port,
        security = security,
        fromAddress = "serelina@example.test",
    )

    @Test
    fun `l'e-mail arrive avec l'expediteur Serelina, le sujet accentue et le lien`() {
        val email = EmailTemplates.reset("cleo@example.test", "Cléo", EmailLanguage.FR, link)
        SmtpEmailSender(options(SmtpSecurity.NONE), FIXED_CLOCK).send(email)

        val received = smtp.receivedMessages.single()
        assertEquals(InternetAddress("serelina@example.test", "Serelina", "UTF-8"), received.from.single())
        assertEquals("cleo@example.test", received.allRecipients.single().toString())
        assertEquals("Choisissez un nouveau mot de passe", received.subject)
        assertEquals("auto-generated", received.getHeader("Auto-Submitted").single())
        assertEquals("fr", received.getHeader("Content-Language").single())
        assertEquals(FIXED_CLOCK.instant(), received.sentDate.toInstant())
        // Les deux versions partent, le texte d'abord ; le bandeau est joint à la version HTML.
        val versions = received.content as MimeMultipart
        assertTrue(versions.contentType.startsWith("multipart/alternative"), versions.contentType)
        assertEquals(2, versions.count)
        val text = versions.getBodyPart(0)
        assertTrue(text.isMimeType("text/plain"), text.contentType)
        assertContains(text.content as String, "Bonjour Cléo,")
        assertContains(text.content as String, link)
        val related = versions.getBodyPart(1).content as MimeMultipart
        val html = related.getBodyPart(0)
        assertTrue(html.isMimeType("text/html"), html.contentType)
        assertContains(html.content as String, "Bonjour Cléo,")
        assertContains(html.content as String, "src=\"cid:${EmailHtml.BANNER_CID}\"")
        val banner = related.getBodyPart(1) as MimeBodyPart
        assertTrue(banner.isMimeType("image/png"), banner.contentType)
        assertEquals("<${EmailHtml.BANNER_CID}>", banner.contentID)
        assertEquals("inline", banner.disposition)
        assertTrue(GreenMailUtil.getBody(received).isNotBlank())
        // Le Message-ID finit par le domaine d'expédition, pas par le nom de la machine.
        assertTrue(received.messageID.endsWith("@example.test>"), received.messageID)
    }

    @Test
    fun `avec TLS ou STARTTLS, l'app ne parle jamais en clair a un serveur non chiffre`() {
        val email = EmailTemplates.verify("cleo@example.test", "Cléo", EmailLanguage.EN, link)
        // TLS : la poignée de main échoue, le serveur ne parle pas TLS.
        val tls = assertFailsWith<MessagingException> { SmtpEmailSender(options(SmtpSecurity.TLS), FIXED_CLOCK).send(email) }
        assertTrue(causes(tls).any { it is SSLException }, causes(tls).toString())
        // STARTTLS : le passage au chiffré échoue (certificat de test non reconnu), et l'app s'arrête au
        // lieu de continuer en clair.
        val starttls = assertFailsWith<MessagingException> { SmtpEmailSender(options(SmtpSecurity.STARTTLS), FIXED_CLOCK).send(email) }
        assertTrue(causes(starttls).any { it is SSLException }, causes(starttls).toString())
        assertEquals(0, smtp.receivedMessages.size)
    }

    @Test
    fun `un serveur chiffre dont le certificat n'est pas reconnu est refuse`() {
        val smtps = GreenMail(ServerSetupTest.SMTPS.dynamicPort())
        smtps.start()
        try {
            val options = MailOptions(host = "127.0.0.1", port = smtps.smtps.port, security = SmtpSecurity.TLS, fromAddress = "serelina@example.test")
            val email = EmailTemplates.verify("cleo@example.test", "Cléo", EmailLanguage.EN, link)
            val e = assertFailsWith<MessagingException> { SmtpEmailSender(options, FIXED_CLOCK).send(email) }
            assertTrue(causes(e).any { it is SSLHandshakeException }, causes(e).toString())
            assertEquals(0, smtps.receivedMessages.size)
        } finally {
            smtps.stop()
        }
    }

    private fun causes(e: Throwable): List<Throwable> = generateSequence(e) { it.cause }.toList()

    @Test
    fun `les reglages imposent le chiffrement et la verification du certificat`() {
        val tls = SmtpEmailSender.sessionProperties(options(SmtpSecurity.TLS))
        assertEquals("true", tls["mail.smtp.ssl.enable"])
        assertEquals("true", tls["mail.smtp.ssl.checkserveridentity"])

        val starttls = SmtpEmailSender.sessionProperties(options(SmtpSecurity.STARTTLS))
        assertEquals("true", starttls["mail.smtp.starttls.required"])
        assertEquals("true", starttls["mail.smtp.ssl.checkserveridentity"])

        val none = SmtpEmailSender.sessionProperties(options(SmtpSecurity.NONE))
        assertEquals("false", none["mail.smtp.auth"])
        assertEquals("15000", none["mail.smtp.timeout"])
    }
}
