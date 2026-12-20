package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.mail.EmailToken

/**
 * Le lien d'une invitation (B-105 ; docs/v1/api.md, « Authentification ») : le jeton est après `#`, une
 * partie de l'adresse qui ne part jamais vers un serveur, donc dans aucun log d'accès. L'app (lien d'app,
 * C-215) ou le site le lit et l'envoie à `/invitations/inspect` puis `/accept`.
 *
 * Mêmes jetons que les liens des e-mails (256 bits, seul le hachage est gardé) : [EmailToken] sera
 * renommé `SecretToken` par P-09 (DDD complet).
 */
class InvitationLinks(private val webOrigin: String) {
    fun url(token: String): String {
        require(EmailToken.isWellFormed(token)) { "token must be base64url, at least 128 bits" }
        return "$webOrigin$INVITATION_PATH#token=$token"
    }

    companion object {
        /** La page qui lit le jeton : lien d'app (App Links, Universal Links) ou, à défaut, le site. */
        const val INVITATION_PATH = "/invitation"

        fun generate(): String = EmailToken.generate()

        /** Le hachage à chercher en base, ou `null` si le texte reçu n'a pas la forme d'un jeton. */
        fun hashOf(token: String): String? = if (EmailToken.isWellFormed(token)) EmailToken.hash(token) else null
    }
}
