package fr.candelaresi.serelina.app.mail

import fr.candelaresi.serelina.domain.account.EmailLinkValidity
import kotlin.time.Duration

/**
 * Le texte des deux e-mails, en français et en anglais (docs/v1/backlog.md, B-115).
 *
 * Le ton suit l'app : vouvoiement, phrases courtes, rien d'alarmant. Chaque e-mail dit ce qu'il faut
 * faire, combien de temps le lien marche, et quoi faire si on n'a rien demandé.
 */
object EmailTemplates {
    fun verify(to: String, displayName: String, language: EmailLanguage, link: String): OutgoingEmail {
        val hello = greeting(displayName, language)
        val validity = hours(EmailLinkValidity.ADDRESS_VERIFICATION, language)
        return when (language) {
            EmailLanguage.FR -> OutgoingEmail(
                to, EmailTemplate.VERIFY, language,
                subject = "Confirmez votre adresse e-mail",
                text = """
                    |$hello
                    |
                    |Bienvenue dans Serelina. Pour terminer la création de votre compte, confirmez votre adresse e-mail en ouvrant ce lien :
                    |
                    |$link
                    |
                    |Ce lien est valable $validity et ne sert qu'une fois.
                    |
                    |Si vous n'avez pas créé de compte Serelina, ignorez cet e-mail : sans confirmation, le compte ne sera pas créé.
                    |
                    |Serelina
                """.trimMargin(),
            )
            EmailLanguage.EN -> OutgoingEmail(
                to, EmailTemplate.VERIFY, language,
                subject = "Confirm your email address",
                text = """
                    |$hello
                    |
                    |Welcome to Serelina. To finish creating your account, confirm your email address by opening this link:
                    |
                    |$link
                    |
                    |This link is valid for $validity and works only once.
                    |
                    |If you didn't create a Serelina account, ignore this email: without confirmation, the account won't be created.
                    |
                    |Serelina
                """.trimMargin(),
            )
        }
    }

    fun reset(to: String, displayName: String, language: EmailLanguage, link: String): OutgoingEmail {
        val hello = greeting(displayName, language)
        val validity = hours(EmailLinkValidity.PASSWORD_RESET, language)
        return when (language) {
            EmailLanguage.FR -> OutgoingEmail(
                to, EmailTemplate.RESET, language,
                subject = "Choisissez un nouveau mot de passe",
                text = """
                    |$hello
                    |
                    |Vous avez demandé un nouveau mot de passe pour votre compte Serelina. Pour le choisir, ouvrez ce lien :
                    |
                    |$link
                    |
                    |Ce lien est valable $validity et ne sert qu'une fois. Par sécurité, une fois le nouveau mot de passe choisi, vos autres appareils seront déconnectés.
                    |
                    |Si vous n'avez rien demandé, ignorez cet e-mail : votre mot de passe ne change pas.
                    |
                    |Serelina
                """.trimMargin(),
            )
            EmailLanguage.EN -> OutgoingEmail(
                to, EmailTemplate.RESET, language,
                subject = "Choose a new password",
                text = """
                    |$hello
                    |
                    |You asked for a new password for your Serelina account. To choose it, open this link:
                    |
                    |$link
                    |
                    |This link is valid for $validity and works only once. For your security, once you've chosen it, your other devices will be signed out.
                    |
                    |If you didn't ask for this, ignore this email: your password stays the same.
                    |
                    |Serelina
                """.trimMargin(),
            )
        }
    }

    /**
     * « Bonjour Alice, » avec le prénom tel que saisi, sans caractère de contrôle : un retour à la
     * ligne dans le prénom ne casse pas le texte.
     */
    private fun greeting(displayName: String, language: EmailLanguage): String {
        val name = displayName.replace(Regex("\\p{Cntrl}+"), " ").trim()
        val hello = when (language) {
            EmailLanguage.FR -> "Bonjour"
            EmailLanguage.EN -> "Hello"
        }
        return if (name.isEmpty()) "$hello," else "$hello $name,"
    }

    /** « 24 heures », « 1 heure », « 24 hours », « 1 hour ». */
    private fun hours(duration: Duration, language: EmailLanguage): String {
        val n = duration.inWholeHours
        require(n >= 1 && duration == Duration.parse("${n}h")) { "link validity must be a whole number of hours" }
        return when (language) {
            EmailLanguage.FR -> if (n == 1L) "1 heure" else "$n heures"
            EmailLanguage.EN -> if (n == 1L) "1 hour" else "$n hours"
        }
    }
}
