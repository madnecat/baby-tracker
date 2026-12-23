package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

/**
 * Le renvoi de l'e-mail de confirmation, une minute au plus tôt après l'envoi précédent.
 *
 * [sent] est faux quand aucun e-mail ne vient de partir (Connexion avec une adresse non confirmée) : rien à attendre.
 */
internal class ConfirmEmailModel(private val api: SerelinaApi, private val email: String, sent: Boolean = true) : FormModel<Unit>() {
    val emailResend = EmailResend(viewModelScope)

    /** Un renvoi a réussi depuis l'ouverture. Reste vrai si un renvoi suivant échoue : ce lien-là est bien parti. */
    var resentOnce by mutableStateOf(false)
        private set

    init {
        if (sent) emailResend.wait.start()
    }

    fun resend() {
        if (emailResend.wait.seconds > 0) return
        send {
            val result = emailResend.attempt { api.resendVerification(email) }
            if (result is ApiResult.Success) resentOnce = true
            result
        }
    }
}
