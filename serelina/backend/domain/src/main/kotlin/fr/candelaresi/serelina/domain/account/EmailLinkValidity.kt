package fr.candelaresi.serelina.domain.account

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Durée de validité des liens envoyés par e-mail (docs/v1/tests.md, « Liens à usage unique »).
 *
 * B-115 (e-mails transactionnels) l'écrit dans le texte de l'e-mail ; B-103 (comptes et connexion par
 * e-mail) et B-104 (mot de passe oublié) s'en servent pour remplir `email_tokens.expires_at`.
 * Une seule source, pour que l'e-mail annonce toujours la vraie durée.
 */
object EmailLinkValidity {
    /** Confirmation de l'adresse, après l'inscription. */
    val ADDRESS_VERIFICATION: Duration = 24.hours

    /** Mot de passe oublié. */
    val PASSWORD_RESET: Duration = 1.hours
}
