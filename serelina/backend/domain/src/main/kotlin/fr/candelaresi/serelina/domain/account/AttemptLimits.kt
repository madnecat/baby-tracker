package fr.candelaresi.serelina.domain.account

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Les limites de tentatives (reprises de `server/src/loginThrottle.js` de la 0.20 ; api.md).
 *
 * Seuls les **échecs** comptent pour la connexion et le changement de mot de passe : une tentative est
 * notée avant de vérifier le mot de passe (deux essais en même temps ne passent pas tous les deux),
 * puis retirée s'il était bon.
 */
enum class AttemptLimit(val max: Int, val window: Duration) {
    /**
     * Connexion : 10 mots de passe faux par adresse IP en 15 minutes. Volontairement **pas** de blocage
     * par compte : n'importe qui pourrait sinon empêcher un parent de se connecter en essayant de faux
     * mots de passe sur son adresse (même choix que la 0.20).
     */
    LOGIN_PER_IP(10, 15.minutes),

    /**
     * Mot de passe redemandé à un compte connecté (changement de mot de passe, suppression du compte B-113) :
     * 5 faux par compte en 15 minutes, un seul compteur pour les deux (une session volée ne devine pas).
     */
    PASSWORD_CHANGE_PER_ACCOUNT(5, 15.minutes),

    /**
     * Les e-mails de confirmation : un par minute et par adresse, que le compte existe ou non
     * (inscription et « Renvoyer l'e-mail », H7.2 bis). Personne ne peut bombarder une boîte.
     */
    VERIFICATION_EMAIL_PER_ADDRESS(1, 1.minutes),

    /** « Mot de passe oublié » : un e-mail par minute et par adresse, que le compte existe ou non (B-104). */
    PASSWORD_RESET_EMAIL_PER_ADDRESS(1, 1.minutes),

    /**
     * Liens de mot de passe oublié inconnus, expirés ou déjà utilisés (`inspect` et `confirm`) : 20 par
     * adresse IP en 15 minutes. Les jetons font 256 bits, on ne les devine pas ; la limite coupe seulement
     * un robot qui essaierait quand même. Seuls les échecs comptent.
     */
    RESET_LINK_PER_IP(20, 15.minutes),

    /**
     * Liens d'invitation inconnus, utilisés, annulés ou expirés (`/invitations/inspect` et `accept`, B-105) :
     * 20 par adresse IP en 15 minutes, comme les liens de mot de passe oublié. Seuls les échecs comptent.
     */
    INVITATION_LINK_PER_IP(20, 15.minutes),

    /**
     * Inscriptions, renvois du lien et « Mot de passe oublié » : 20 par adresse IP et par heure, toutes adresses e-mail confondues.
     * Sans elle, un inconnu ferait envoyer des e-mails à autant d'adresses qu'il veut.
     */
    EMAILS_PER_IP(20, 1.hours),

    /** Exports du foyer (B-113) : 10 par compte en 15 minutes, réussis compris. Un export relit toutes les saisies. */
    EXPORT_PER_ACCOUNT(10, 15.minutes),
    ;

    companion object {
        /** Les tentatives sont effacées après 24 heures : l'adresse IP est une donnée personnelle (base-de-donnees.md). */
        val RETENTION: Duration = 24.hours
    }
}
