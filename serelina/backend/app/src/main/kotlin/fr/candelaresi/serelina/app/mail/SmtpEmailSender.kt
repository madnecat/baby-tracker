package fr.candelaresi.serelina.app.mail

import fr.candelaresi.serelina.app.config.MailOptions
import fr.candelaresi.serelina.app.config.SmtpSecurity
import jakarta.mail.Message
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import java.time.Clock
import java.util.Date
import java.util.Properties

/**
 * Envoie un e-mail par SMTP, avec Jakarta Mail. Reprend `server/src/mailer.js` de la 0.20 :
 * - jamais d'identifiant envoyé sans chiffrement (TLS dès la connexion, ou STARTTLS obligatoire) ;
 * - le nom du serveur est vérifié contre son certificat ;
 * - délais courts (15 s par opération réseau) : un serveur SMTP bloqué ne retient pas l'app.
 */
class SmtpEmailSender(
    private val options: MailOptions,
    private val clock: Clock,
) : EmailSender {
    private val session: Session = Session.getInstance(sessionProperties(options))

    override fun send(email: OutgoingEmail) {
        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(options.fromAddress, FROM_NAME, "UTF-8"))
            setRecipient(Message.RecipientType.TO, InternetAddress(email.to, true))
            setSubject(email.subject, "UTF-8")
            setText(email.text, "UTF-8")
            sentDate = Date.from(clock.instant())
            setHeader("Content-Language", email.language.code)
            // Un e-mail envoyé par une machine : les répondeurs automatiques ne répondent pas (RFC 3834).
            setHeader("Auto-Submitted", "auto-generated")
        }
        if (options.username != null) {
            Transport.send(message, options.username, options.password)
        } else {
            Transport.send(message)
        }
    }

    companion object {
        const val FROM_NAME = "Serelina"
        private const val TIMEOUT_MS = "15000"

        /** Les réglages de Jakarta Mail (noms `mail.smtp.*` de la documentation d'Angus Mail). */
        fun sessionProperties(options: MailOptions): Properties = Properties().apply {
            this["mail.transport.protocol"] = "smtp"
            // Le nom annoncé au serveur (EHLO) et la fin du Message-ID : le domaine d'expédition,
            // pas le nom de la machine (qui fuiterait et fait mauvais effet aux filtres anti-spam).
            this["mail.from"] = options.fromAddress
            this["mail.smtp.localhost"] = options.fromAddress.substringAfter('@')
            this["mail.smtp.host"] = options.host
            this["mail.smtp.port"] = options.port.toString()
            this["mail.smtp.auth"] = (options.username != null).toString()
            this["mail.smtp.connectiontimeout"] = TIMEOUT_MS
            this["mail.smtp.timeout"] = TIMEOUT_MS
            this["mail.smtp.writetimeout"] = TIMEOUT_MS
            when (options.security) {
                SmtpSecurity.TLS -> {
                    this["mail.smtp.ssl.enable"] = "true"
                    this["mail.smtp.ssl.checkserveridentity"] = "true"
                    this["mail.smtp.ssl.protocols"] = "TLSv1.3 TLSv1.2"
                }
                SmtpSecurity.STARTTLS -> {
                    this["mail.smtp.starttls.enable"] = "true"
                    // Si le serveur ne propose pas STARTTLS, on s'arrête au lieu de continuer en clair.
                    this["mail.smtp.starttls.required"] = "true"
                    this["mail.smtp.ssl.checkserveridentity"] = "true"
                    this["mail.smtp.ssl.protocols"] = "TLSv1.3 TLSv1.2"
                }
                SmtpSecurity.NONE -> Unit
            }
        }
    }
}
