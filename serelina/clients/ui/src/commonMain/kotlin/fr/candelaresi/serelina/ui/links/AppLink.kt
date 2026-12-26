package fr.candelaresi.serelina.ui.links

/**
 * Un lien de Serelina : reçu par e-mail, ou d'une invitation (QR code, message). Le jeton, s'il y en a un, est derrière
 * le `#` (docs/v1/emails.md).
 *
 * L'adresse du site n'est pas vérifiée : le jeton ne part que vers l'API de cette app, qui le refuse s'il n'est pas d'elle.
 */
internal sealed interface AppLink {
    data class VerifyEmail(val token: String) : AppLink
    data class ResetPassword(val token: String) : AppLink
    data class Invitation(val token: String) : AppLink

    /** De l'e-mail « Vous avez déjà un compte » : demander un nouveau mot de passe. Sans jeton. */
    data object ForgotPassword : AppLink

    companion object {
        // Certaines messageries ajoutent leurs paramètres de suivi (`?…`) avant le `#`.
        private val WithToken = Regex("""/(verify-email|reset-password|invitation)(?:\?[^#\s]*)?#token=([A-Za-z0-9_-]+)""")
        private val WithoutToken = Regex("""://[^/\s]+/forgot-password(?![\w/-])""")

        /** Le lien contenu dans [text] : un message collé en entier convient aussi. `null` : aucun. */
        fun parse(text: String): AppLink? {
            val (page, token) = WithToken.find(text)?.destructured
                ?: return if (WithoutToken.containsMatchIn(text)) ForgotPassword else null
            return when (page) {
                "verify-email" -> VerifyEmail(token)
                "reset-password" -> ResetPassword(token)
                else -> Invitation(token)
            }
        }
    }
}
