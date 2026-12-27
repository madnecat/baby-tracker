package fr.candelaresi.serelina.app.mail

/**
 * Un e-mail prêt à partir, et les trois seuls modèles de la v1.0 (docs/v1/emails.md, B-115).
 *
 * Pas d'e-mail de rappel, pas d'invitation par e-mail (les invitations passent par un lien ou un
 * QR code, B-105). Un nouveau modèle se discute avec Thomas avant d'être ajouté.
 */
data class OutgoingEmail(
    val to: String,
    val template: EmailTemplate,
    val language: EmailLanguage,
    val subject: String,
    /** Texte brut : pour les messageries sans HTML, et ce que lisent les tests. */
    val text: String,
    /** Le même message aux couleurs de Serelina (B-118) ; les deux versions partent ensemble. */
    val html: String,
) {
    /** Affichable sans risque : ni l'adresse, ni le contenu (il contient le lien et son jeton). */
    override fun toString(): String = "OutgoingEmail(template=${template.code}, language=${language.code})"
}

/** Les modèles, avec le code écrit dans le champ `template` des logs `mail.*` (docs/v1/logs.md). */
enum class EmailTemplate(val code: String) {
    /** « Confirmez votre adresse », après l'inscription (B-103). */
    VERIFY("verify"),

    /** « Mot de passe oublié » (B-104). */
    RESET("reset"),

    /** « Vous avez déjà un compte », inscription sur une adresse déjà confirmée (B-103). */
    ACCOUNT_EXISTS("exists"),
}

/** Les langues des e-mails : celles de la colonne `accounts.language`. */
enum class EmailLanguage(val code: String) {
    FR("fr"),
    EN("en"),
    ;

    companion object {
        /** Une langue inconnue donne l'anglais, comme la valeur par défaut de `accounts.language`. */
        fun fromCode(code: String?): EmailLanguage = entries.firstOrNull { it.code == code } ?: EN
    }
}
