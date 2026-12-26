package fr.candelaresi.serelina.ui.household

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.live.LiveAnswers
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** Les membres et les invitations du foyer, tenus à jour par le temps réel tant qu'un écran les montre. */
internal class HouseholdModel(private val api: SerelinaApi, live: LiveUpdates, private val householdId: String) : ViewModel(), HouseholdReader {
    private val answers = LiveAnswers(viewModelScope, live, LiveKind.HOUSEHOLD)

    override val household: StateFlow<Resource<HouseholdResponse>> = answers.answer(Unit) { api.household(householdId) }

    override fun retry() = answers.reload()

    /** Après un changement : attend la nouvelle liste. */
    suspend fun refresh() {
        answers.refresh()
    }
}

/** [onDone] : relit la liste. */
internal class InvitationCancelModel(private val api: SerelinaApi, private val householdId: String, private val onDone: suspend () -> Unit) :
    FormModel<String>(), InvitationCancel {
    override fun cancel(invitationId: String) = send {
        val result = api.cancelInvitation(householdId, invitationId)
        // Déjà utilisée, annulée ou expirée : la liste relue le montre.
        if (result is ApiResult.Success || result.problem.refusal == ErrorCode.NOT_FOUND) {
            onDone()
            ApiResult.Success(invitationId)
        } else ApiResult.Failure(result.problem!!)
    }
}
