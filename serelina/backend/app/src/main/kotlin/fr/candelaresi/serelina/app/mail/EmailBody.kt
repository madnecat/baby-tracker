package fr.candelaresi.serelina.app.mail

/**
 * Ce que dit la version HTML d'un e-mail, sans aucune mise en forme (docs/v1/emails.md, B-118).
 * [EmailHtml] la met en page. Les textes sont en clair : c'est [EmailHtml] qui les échappe.
 */
data class EmailBody(
    val language: EmailLanguage,
    /** La ligne grise de la boîte de réception, cachée dans l'e-mail. */
    val preview: String,
    val greeting: String,
    /** Avant le bouton. */
    val paragraphs: List<String>,
    /** Ce que fait le bouton (« Confirmer mon adresse »), jamais « Cliquez ici ». */
    val button: String,
    val link: String,
    /** Bouton en contour : le lien n'est qu'un secours, l'action utile est ailleurs. */
    val secondary: Boolean = false,
    /** Après le bouton : combien de temps marche le lien. */
    val validity: String? = null,
    /** Quoi faire si on n'a rien demandé. */
    val notYou: String,
)

/** Les textes de la version HTML : ceux de [EmailTemplates], raccourcis là où le bouton remplace « ouvrez ce lien ». */
internal object EmailBodies {
    fun verify(language: EmailLanguage, greeting: String, validity: String, link: String) = when (language) {
        EmailLanguage.FR -> EmailBody(
            language,
            preview = "Lien valable $validity, pour terminer la création du compte.",
            greeting = greeting,
            paragraphs = listOf("Bienvenue dans Serelina. Pour terminer la création de votre compte, confirmez votre adresse e-mail."),
            button = "Confirmer mon adresse",
            link = link,
            validity = "Ce lien est valable $validity et ne sert qu’une fois.",
            notYou = "Si vous n’avez pas créé de compte Serelina, ignorez cet e-mail\u00A0: sans confirmation, le compte ne sera pas créé.",
        )
        EmailLanguage.EN -> EmailBody(
            language,
            preview = "Link valid for $validity, to finish creating your account.",
            greeting = greeting,
            paragraphs = listOf("Welcome to Serelina. To finish creating your account, confirm your email address."),
            button = "Confirm my address",
            link = link,
            validity = "This link is valid for $validity and works only once.",
            notYou = "If you didn’t create a Serelina account, ignore this email: without confirmation, the account won’t be created.",
        )
    }

    fun reset(language: EmailLanguage, greeting: String, validity: String, link: String) = when (language) {
        EmailLanguage.FR -> EmailBody(
            language,
            preview = "Lien valable $validity. Rien demandé\u00A0? Ignorez cet e-mail.",
            greeting = greeting,
            paragraphs = listOf("Vous avez demandé un nouveau mot de passe pour votre compte Serelina."),
            button = "Choisir un nouveau mot de passe",
            link = link,
            validity = "Ce lien est valable $validity et ne sert qu’une fois. Par sécurité, vos autres appareils seront ensuite déconnectés.",
            notYou = "Si vous n’avez rien demandé, ignorez cet e-mail\u00A0: votre mot de passe ne change pas.",
        )
        EmailLanguage.EN -> EmailBody(
            language,
            preview = "Link valid for $validity. Didn’t ask for this? Ignore this email.",
            greeting = greeting,
            paragraphs = listOf("You asked for a new password for your Serelina account."),
            button = "Choose a new password",
            link = link,
            validity = "This link is valid for $validity and works only once. For your security, your other devices will then be signed out.",
            notYou = "If you didn’t ask for this, ignore this email: your password stays the same.",
        )
    }

    fun accountExists(language: EmailLanguage, greeting: String, link: String) = when (language) {
        EmailLanguage.FR -> EmailBody(
            language,
            preview = "Il n’y a rien à créer\u00A0: connectez-vous avec cette adresse.",
            greeting = greeting,
            paragraphs = listOf(
                "Quelqu’un a voulu créer un compte Serelina avec cette adresse e-mail, mais elle a déjà un compte.",
                "Il n’y a rien à créer\u00A0: connectez-vous avec cette adresse et votre mot de passe. Mot de passe oublié\u00A0?",
            ),
            button = "Choisir un nouveau mot de passe",
            link = link,
            secondary = true,
            notYou = "Si vous n’avez rien demandé, ignorez cet e-mail\u00A0: votre compte ne change pas.",
        )
        EmailLanguage.EN -> EmailBody(
            language,
            preview = "There’s nothing to create: sign in with this address.",
            greeting = greeting,
            paragraphs = listOf(
                "Someone tried to create a Serelina account with this email address, but it already has one.",
                "There’s nothing to create: sign in with this address and your password. Forgot your password?",
            ),
            button = "Choose a new password",
            link = link,
            secondary = true,
            notYou = "If you didn’t ask for this, ignore this email: your account stays the same.",
        )
    }
}
