package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel

/**
 * La demande d'un lien, pour « Mot de passe oublié » (H7.11) et pour le renvoi de « Vérifiez vos e-mails » (H7.12).
 * La réponse est l'adresse envoyée.
 */
internal class ForgotPasswordModel(private val api: SerelinaApi) : FormModel<String>() {
    /** Ne sert qu'à H7.12, qui s'ouvre quand un lien vient de partir. */
    val wait = ResendWait(viewModelScope)

    /** La dernière demande a réussi. */
    var resent by mutableStateOf(false)
        private set

    init {
        wait.start()
    }

    fun request(email: String) {
        val address = email.trim()
        send {
            resent = false
            val result = api.requestPasswordReset(address)
            resent = result is ApiResult.Success
            if (resent || (result.problem as? ApiProblem.Refused)?.code == ErrorCode.TOO_MANY_ATTEMPTS) wait.start()
            result.map { address }
        }
    }
}
