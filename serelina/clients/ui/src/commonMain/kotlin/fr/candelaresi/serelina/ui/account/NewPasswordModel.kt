package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.PasswordResetInspectResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel
import kotlinx.coroutines.launch

/** Le nouveau mot de passe : d'abord à qui est le lien, puis l'envoi. */
internal class NewPasswordModel(private val session: AccountSession, private val api: SerelinaApi, private val token: String) :
    FormModel<MeResponse>() {
    val password = TextFieldState()

    /** La réponse de la vérification du lien ; `null` pendant qu'on attend. */
    var link by mutableStateOf<ApiResult<PasswordResetInspectResponse>?>(null)
        private set

    /** Un envoi a été essayé avec un mot de passe trop court. */
    var triedTooShort by mutableStateOf(false)
        private set

    /** Le lien ne vaut plus, qu'on l'apprenne à l'ouverture ou à l'envoi. */
    val expired: Boolean
        get() = refusal == ErrorCode.TOKEN_INVALID || (link?.problem as? ApiProblem.Refused)?.code == ErrorCode.TOKEN_INVALID

    init {
        inspect()
    }

    fun inspect() {
        link = null
        viewModelScope.launch { link = api.inspectPasswordReset(token) }
    }

    fun save() {
        if (password.text.length < PASSWORD_MIN_LENGTH) {
            triedTooShort = true
            return
        }
        send { session.resetPassword(token, password.text.toString()) }
    }
}
