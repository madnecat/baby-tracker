package fr.candelaresi.serelina.ui.invitation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel
import kotlinx.coroutines.launch

/** L'invitation reçue : ce qu'elle contient, puis, pour un compte connecté, l'entrée dans le foyer. */
internal class InvitationModel(private val session: AccountSession, private val api: SerelinaApi, private val token: String) :
    FormModel<MeResponse>() {
    /** `null` pendant qu'on attend. */
    var invitation by mutableStateOf<ApiResult<InvitationInspectResponse>?>(null)
        private set

    init {
        inspect()
    }

    fun inspect() {
        invitation = null
        viewModelScope.launch { invitation = api.inspectInvitation(token) }
    }

    fun accept() = send { session.acceptInvitation(token) }

    /** Plus valable, qu'on l'apprenne à l'ouverture ou en acceptant. */
    val expired: Boolean
        get() = refusal == ErrorCode.INVITATION_INVALID ||
            (invitation?.problem as? ApiProblem.Refused)?.code == ErrorCode.INVITATION_INVALID
}
