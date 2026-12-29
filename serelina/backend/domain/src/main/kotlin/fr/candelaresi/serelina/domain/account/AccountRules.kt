package fr.candelaresi.serelina.domain.account

/**
 * Les règles d'un compte, à l'inscription (docs/v1/api.md, `POST /auth/signup`) et dans les Réglages ([ProfileChanges]).
 */
object AccountRules {
    const val DISPLAY_NAME_MAX = 100
    const val EMAIL_MAX = 254
    val LANGUAGES = setOf("fr", "en")

    /** Une seule préférence d'unités, métrique ou impérial (H6.5, B-113) : la conversion se fait à l'affichage. */
    val UNITS = setOf("metric", "imperial")

    /** Les apparences choisies ; « Auto » (suivre le téléphone) se garde comme une absence de choix. */
    val THEMES = setOf("light", "dark")

    /**
     * Les adresses acceptées : ASCII seulement, une `@`, un domaine avec au moins un point.
     * C'est la règle de Jakarta Mail, qui envoie les e-mails (docs/v1/emails.md, « Adresses en ASCII ») :
     * un compte créé avec `élise@…` ne pourrait jamais recevoir son lien de confirmation.
     */
    private val EMAIL = Regex(
        "[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]{1,64}@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+",
    )

    /** L'adresse telle qu'on la garde : sans espaces autour. La casse est gardée ; la base compare sans elle. */
    fun normalizeEmail(email: String): String = email.trim()

    fun isValidEmail(email: String): Boolean =
        email.length <= EMAIL_MAX && EMAIL.matches(email) && !email.startsWith('.') && !email.contains("..") &&
            !email.substringBefore('@').endsWith('.')

    /** La version des textes acceptés : une date, `AAAA-MM-JJ` (P-30). L'app l'envoie, le serveur la garde sans la comparer. */
    fun isConsentVersion(version: String): Boolean = CONSENT_VERSION.matches(version)

    private val CONSENT_VERSION = Regex("20[0-9]{2}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])")

    /** Le prénom tel qu'on le garde : sans espaces autour. */
    fun normalizeDisplayName(name: String): String = name.trim()

    fun isValidDisplayName(name: String): Boolean =
        name.isNotEmpty() && name.codePointCount(0, name.length) <= DISPLAY_NAME_MAX && name.none { it.isISOControl() }
}
