package fr.candelaresi.serelina.ui

import fr.candelaresi.serelina.ui.account.NewPassword
import fr.candelaresi.serelina.ui.child.ChildDraft
import fr.candelaresi.serelina.ui.links.AppLink
import kotlinx.serialization.Serializable

/**
 * Une étape de l'app en dehors des onglets, et ses paramètres : une route typée, comme `Screen` dans les onglets.
 *
 * Gardées dans l'état sauvegardé : Android peut fermer l'app en arrière-plan et la rouvrir au même endroit. Jamais de
 * mot de passe ici. Les jetons des liens y sont : ils ne servent qu'une fois, expirent vite, et l'app est exclue des
 * sauvegardes d'Android.
 */
@Serializable
internal sealed interface Area {
    /** Ne s'affiche que si un compte est connecté. */
    @Serializable
    sealed interface NeedsAccount : Area

    /** Ouvert par un lien et son jeton : perdre la session ne le ferme pas, il n'en a pas besoin. */
    @Serializable
    sealed interface FromLink : Area

    @Serializable
    data object Welcome : Area

    // Le compte. `invitation` : le jeton de l'invitation qui a mené là.
    @Serializable
    data class Signup(val email: String = "", val invitation: String? = null) : Area

    /** `sent` : faux si aucun e-mail ne vient de partir. */
    @Serializable
    data class ConfirmEmail(val email: String, val invitation: String? = null, val sent: Boolean = true) : Area

    /** Le lien de confirmation vient d'être ouvert. */
    @Serializable
    data class VerifyEmail(val token: String) : FromLink

    @Serializable
    data class Login(val email: String = "", val invitation: String? = null) : Area

    // Mot de passe oublié.
    @Serializable
    data class ForgotPassword(val email: String = "", val invitation: String? = null) : Area

    @Serializable
    data class ResetLinkSent(val email: String, val invitation: String? = null) : Area

    @Serializable
    data class NewPassword(val token: String) : FromLink

    @Serializable
    data object PasswordChanged : NeedsAccount

    // Rejoindre un foyer, avec ou sans compte.
    @Serializable
    data object Join : Area

    @Serializable
    data class Invitation(val token: String) : FromLink

    // Les premiers pas. `firstSteps` : faux quand l'écran est ouvert plus tard, depuis l'app.
    @Serializable
    data object NowWhat : NeedsAccount

    @Serializable
    data class Child(val firstSteps: Boolean) : NeedsAccount

    @Serializable
    data class Features(val child: ChildDraft, val firstSteps: Boolean) : NeedsAccount

    @Serializable
    data class Invite(val firstSteps: Boolean) : NeedsAccount

    /** Les onglets. */
    @Serializable
    data object Main : NeedsAccount

    /** Dans les versions de test seulement. S'affiche même sans réponse du serveur. */
    @Serializable
    sealed interface Demo : Area

    @Serializable
    data object Showcase : Demo

    @Serializable
    data object ShowcaseNavigation : Demo
}

/** Les onglets, ceux du compte ou ceux de la démonstration. */
internal val Area.hasTabs get() = this == Area.Main || this == Area.ShowcaseNavigation

/** L'écran qu'ouvre un lien. */
internal fun AppLink.area(): Area = when (this) {
    is AppLink.VerifyEmail -> Area.VerifyEmail(token)
    is AppLink.ResetPassword -> Area.NewPassword(token)
    is AppLink.Invitation -> Area.Invitation(token)
    AppLink.ForgotPassword -> Area.ForgotPassword()
}
