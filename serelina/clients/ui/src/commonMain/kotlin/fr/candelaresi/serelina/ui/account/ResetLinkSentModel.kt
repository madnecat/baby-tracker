package fr.candelaresi.serelina.ui.account

import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

/** Le renvoi du lien de « Vérifiez vos e-mails » (H7.12), une minute au plus tôt après le précédent. */
internal class ResetLinkSentModel(private val api: SerelinaApi, private val email: String) : FormModel<Unit>() {
    val emailResend = EmailResend(viewModelScope)

    init {
        // L'écran s'ouvre quand un lien vient de partir.
        emailResend.wait.start()
    }

    fun resend() {
        if (emailResend.wait.seconds > 0) return
        send { emailResend.attempt { api.requestPasswordReset(email) } }
    }
}
