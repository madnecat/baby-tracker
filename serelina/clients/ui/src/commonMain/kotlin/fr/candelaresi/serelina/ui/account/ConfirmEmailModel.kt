package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel

/** Le renvoi de l'e-mail de confirmation, une minute au plus tôt après l'ouverture ou le renvoi précédent. */
internal class ConfirmEmailModel(private val api: SerelinaApi, private val email: String) : FormModel<Unit>() {
    val wait = ResendWait(viewModelScope)

    /** Le dernier renvoi a réussi. */
    var resent by mutableStateOf(false)
        private set

    init {
        wait.start()
    }

    fun resend() {
        if (wait.seconds > 0) return
        send {
            resent = false
            val result = api.resendVerification(email)
            resent = result is ApiResult.Success
            // Trop d'essais : un e-mail vient de partir, on attend aussi.
            if (resent || (result.problem as? ApiProblem.Refused)?.code == ErrorCode.TOO_MANY_ATTEMPTS) wait.start()
            result
        }
    }
}
