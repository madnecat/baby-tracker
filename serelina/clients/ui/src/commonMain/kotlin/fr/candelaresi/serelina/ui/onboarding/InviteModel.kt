package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import kotlinx.coroutines.launch

/** L'ordre des deux segments, avec la valeur de l'API. */
internal enum class InviteRole(val code: String) { Parent("parent"), Caregiver("caregiver") }

/** L'invitation affichée, et le rôle qu'elle donne. Vient du serveur, ou de la page de démonstration. */
internal interface Inviting {
    val role: InviteRole

    /** `null` pendant la création, et après un échec. */
    val invitation: CreateInvitationResponse?
    val problem: ApiProblem?

    fun choose(role: InviteRole)

    /** Quelqu'un a reçu le lien affiché : changer de rôle ne doit plus l'annuler. */
    fun keepShared()

    /** Aussi « Réessayer ». */
    fun renew()
}

/**
 * L'invitation affichée : créée à l'ouverture, refaite à chaque changement de rôle.
 *
 * Une seule boucle parle au serveur, et un appel parti n'est jamais abandonné : deux changements rapides ne laissent
 * donc pas deux invitations en attente. Une invitation déjà partagée reste valable.
 */
internal class InviteModel(private val api: SerelinaApi, private val householdId: String) : ViewModel(), Inviting {
    override var role by mutableStateOf(InviteRole.Parent)
        private set

    override var invitation by mutableStateOf<CreateInvitationResponse?>(null)
        private set
    override var problem by mutableStateOf<ApiProblem?>(null)
        private set

    /** Celle qui est en attente sur le serveur. */
    private var pending: String? = null

    override fun keepShared() {
        pending = null
    }

    private var working = false

    init {
        renew()
    }

    override fun choose(role: InviteRole) {
        if (role == this.role) return
        this.role = role
        renew()
    }

    override fun renew() {
        invitation = null
        problem = null
        if (working) return
        working = true
        viewModelScope.launch {
            do {
                val asked = role
                // Un échec est sans conséquence : le lien expire de lui-même, et personne ne l'a vu.
                pending?.let { api.cancelInvitation(householdId, it) }
                pending = null
                val result = api.createInvitation(householdId, asked.code)
                if (result is ApiResult.Success) pending = result.value.id
                // Le rôle a changé entre-temps : cette réponse ne sert pas.
                if (asked == role) {
                    invitation = (result as? ApiResult.Success)?.value
                    problem = result.problem
                }
            } while (asked != role)
            working = false
        }
    }
}
