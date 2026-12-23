package fr.candelaresi.serelina.ui.links

/**
 * Un lien de Serelina : reçu par e-mail, ou d'une invitation (QR code, message). Le jeton est derrière le `#`
 * (docs/v1/emails.md).
 *
 * L'adresse du site n'est pas vérifiée : le jeton ne part que vers l'API de cette app, qui le refuse s'il n'est pas d'elle.
 */
internal sealed interface AppLink {
    val token: String

    data class VerifyEmail(override val token: String) : AppLink
    data class ResetPassword(override val token: String) : AppLink
    data class Invitation(override val token: String) : AppLink

    companion object {
        private val Form = Regex("""/(verify-email|reset-password|invitation)#token=([A-Za-z0-9_-]+)""")

        /** Le lien contenu dans [text] : un message collé en entier convient aussi. `null` : aucun. */
        fun parse(text: String): AppLink? {
            val (page, token) = Form.find(text)?.destructured ?: return null
            return when (page) {
                "verify-email" -> VerifyEmail(token)
                "reset-password" -> ResetPassword(token)
                else -> Invitation(token)
            }
        }
    }
}
