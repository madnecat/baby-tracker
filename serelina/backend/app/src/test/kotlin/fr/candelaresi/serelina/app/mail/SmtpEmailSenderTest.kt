package fr.candelaresi.serelina.app.mail

import com.icegreen.greenmail.util.GreenMail
import com.icegreen.greenmail.util.GreenMailUtil
import com.icegreen.greenmail.util.ServerSetupTest
import fr.candelaresi.serelina.app.FIXED_CLOCK
import fr.candelaresi.serelina.app.config.MailOptions
import fr.candelaresi.serelina.app.config.SmtpSecurity
import jakarta.mail.MessagingException
import jakarta.mail.internet.InternetAddress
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
        assertTrue(received.contentType.startsWith("text/plain"), received.contentType)
        val body = received.content as String
        assertContains(body, "Bonjour Cléo,")
        assertContains(body, link)
        assertTrue(GreenMailUtil.getBody(received).isNotBlank())
    }

    @Test
    fun `avec TLS ou STARTTLS, l'app ne parle jamais en clair a un serveur non chiffre`() {
        val email = EmailTemplates.verify("cleo@example.test", "Cléo", EmailLanguage.EN, link)
        for (security in listOf(SmtpSecurity.TLS, SmtpSecurity.STARTTLS)) {
            assertFailsWith<MessagingException>(security.name) {
                SmtpEmailSender(options(security), FIXED_CLOCK).send(email)
            }
        }
        assertEquals(0, smtp.receivedMessages.size)
    }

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
