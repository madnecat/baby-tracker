package fr.candelaresi.serelina.ui.household

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel

/** Annule une invitation en attente. [onDone] : relit la liste. */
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
