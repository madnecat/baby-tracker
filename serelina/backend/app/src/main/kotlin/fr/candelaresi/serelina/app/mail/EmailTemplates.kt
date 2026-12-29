package fr.candelaresi.serelina.app.mail

import fr.candelaresi.serelina.domain.account.EmailLinkValidity
import kotlin.time.Duration

/**
 * Les trois e-mails, en français et en anglais (docs/v1/backlog.md, B-115 ; docs/v1/emails.md) : la
 * version texte est ici, celle de la version HTML dans [EmailBodies].
 *
 * Le ton suit l'app : vouvoiement, phrases courtes, rien d'alarmant. Chaque e-mail dit ce qu'il faut
 * faire, combien de temps le lien marche, et quoi faire si on n'a rien demandé.
 */
object EmailTemplates {
    fun verify(to: String, displayName: String, language: EmailLanguage, link: String): OutgoingEmail {
        val hello = greeting(displayName, language)
        val validity = hours(EmailLinkValidity.ADDRESS_VERIFICATION, language)
        val body = EmailBodies.verify(language, hello, validity, link)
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
                html = EmailHtml.render("Confirmez votre adresse e-mail", body),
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
                html = EmailHtml.render("Confirm your email address", body),
            )
        }
    }

    fun reset(to: String, displayName: String, language: EmailLanguage, link: String): OutgoingEmail {
        val hello = greeting(displayName, language)
        val validity = hours(EmailLinkValidity.PASSWORD_RESET, language)
        val body = EmailBodies.reset(language, hello, validity, link)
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
                html = EmailHtml.render("Choisissez un nouveau mot de passe", body),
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
                html = EmailHtml.render("Choose a new password", body),
            )
        }
    }

    /**
     * Inscription sur une adresse qui a déjà un compte confirmé (docs/v1/api.md, `POST /auth/signup`).
     * Sans jeton : l'API répond comme pour une nouvelle adresse, et seul le titulaire de la boîte apprend
     * que le compte existe. Le lien mène à « Mot de passe oublié ? ».
     */
    fun accountExists(to: String, displayName: String, language: EmailLanguage, forgotPasswordLink: String): OutgoingEmail {
        val hello = greeting(displayName, language)
        val body = EmailBodies.accountExists(language, hello, forgotPasswordLink)
        return when (language) {
            EmailLanguage.FR -> OutgoingEmail(
                to, EmailTemplate.ACCOUNT_EXISTS, language,
                subject = "Vous avez déjà un compte Serelina",
                text = """
                    |$hello
                    |
                    |Quelqu'un a voulu créer un compte Serelina avec cette adresse e-mail, mais elle a déjà un compte. Il n'y a rien à créer : connectez-vous avec cette adresse et votre mot de passe.
                    |
                    |Mot de passe oublié ? Pour en choisir un nouveau, ouvrez ce lien :
                    |
                    |$forgotPasswordLink
                    |
                    |Si vous n'avez rien demandé, ignorez cet e-mail : votre compte ne change pas.
                    |
                    |Serelina
                """.trimMargin(),
                html = EmailHtml.render("Vous avez déjà un compte Serelina", body),
            )
            EmailLanguage.EN -> OutgoingEmail(
                to, EmailTemplate.ACCOUNT_EXISTS, language,
                subject = "You already have a Serelina account",
                text = """
                    |$hello
                    |
                    |Someone tried to create a Serelina account with this email address, but it already has one. There's nothing to create: sign in with this address and your password.
                    |
                    |Forgot your password? To choose a new one, open this link:
                    |
                    |$forgotPasswordLink
                    |
                    |If you didn't ask for this, ignore this email: your account stays the same.
                    |
                    |Serelina
                """.trimMargin(),
                html = EmailHtml.render("You already have a Serelina account", body),
            )
        }
    }

    /**
     * « Bonjour Alice, » avec le prénom tel que saisi, sans caractère de contrôle : un retour à la
     * ligne dans le prénom ne casse pas le texte.
     *
     * Sans le prénom s'il ressemble à une phrase ou à un lien : l'adresse n'est pas encore confirmée, et l'e-mail ne porte
     * que nos mots.
     */
    private fun greeting(displayName: String, language: EmailLanguage): String {
        val name = displayName.replace(Regex("\\p{Cntrl}+"), " ").trim()
        val hello = when (language) {
            EmailLanguage.FR -> "Bonjour"
            EmailLanguage.EN -> "Hello"
        }
        return if (PLAIN_NAME.matches(name)) "$hello $name," else "$hello,"
    }

    /** Trois mots courts au plus (« Anne-Lise », « J. P. », « Zoé O'Brien »), sans point au milieu d'un mot (une adresse web en a un) ni trois chiffres de suite (un numéro). */
    private val PLAIN_NAME = Regex("(?!.*\\p{N}{3})[\\p{L}\\p{M}\\p{N}'’-]{1,20}\\.?( [\\p{L}\\p{M}\\p{N}'’-]{1,20}\\.?){0,2}")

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
