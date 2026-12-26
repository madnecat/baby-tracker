package fr.candelaresi.serelina.ui.household

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.onboarding.Inviting
import kotlinx.coroutines.flow.StateFlow

/** Le Foyer : ce qu'il lit, et ce qu'il change. Vient du serveur, ou de la page de démonstration. */
internal class HouseholdSession(
    val reader: HouseholdReader,
    val invitations: InvitationCancel,
    /** Le prénom et la date d'un enfant, depuis une feuille. */
    val profile: ProfileForm,
    /** Le sexe d'un enfant, changé sur place : à part, une feuille peut s'ouvrir par-dessus. */
    val sex: ProfileForm,
    val childRemoval: ChildRemoval,
    val memberRemoval: MemberRemoval,
    val features: FeatureSwitches,
    /** « Inviter », pour l'écran qui l'ouvre et tant qu'il reste ouvert : une invitation se crée dès l'affichage. */
    val inviting: @Composable () -> Inviting,
)

/** Les membres et les invitations en attente. Les enfants, eux, sont dans `People`. Parents seulement. */
internal interface HouseholdReader {
    val household: StateFlow<Resource<HouseholdResponse>>

    fun retry()
}

/** Annule une invitation en attente. La réponse : son identifiant. */
internal interface InvitationCancel : Sending<String> {
    fun cancel(invitationId: String)
}

/** Change le profil d'un enfant. [sentFor] et [sent] : le dernier changement, pour l'afficher sans attendre. */
internal interface ProfileForm : Sending<Unit> {
    val sentFor: String?
    val sent: UpdateChildRequest?

    fun change(personId: String, changes: UpdateChildRequest)
}

/** [hideContractionsOf] : les parents à qui masquer « Grossesse et contractions » en même temps (planche H5.19). */
internal interface ChildRemoval : Sending<Unit> {
    fun remove(personId: String, hideContractionsOf: List<String> = emptyList())
}

/** Retire un membre, ou quitte le foyer quand c'est le compte connecté. */
internal interface MemberRemoval : Sending<Unit> {
    fun remove(accountId: String)
}

/** Les fonctions à la carte. Chaque interrupteur s'applique tout de suite ; plusieurs peuvent partir en même temps. */
internal interface FeatureSwitches {
    /** Pourquoi le dernier changement n'est pas passé. L'interrupteur est revenu à sa place. */
    val problem: ApiProblem?

    fun isOn(person: MePerson, feature: String): Boolean

    fun set(person: MePerson, feature: String, on: Boolean)

    /** L'écran s'ouvre : l'échec d'une visite précédente ne le concerne pas. */
    fun opened()
}
