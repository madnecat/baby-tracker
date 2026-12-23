package fr.candelaresi.serelina.ui.account

import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel

/** Le lien de confirmation : il part tout seul à l'ouverture de l'écran. */
internal class VerifyEmailModel(private val session: AccountSession, private val api: SerelinaApi, private val token: String) :
    FormModel<MeResponse>() {
    init {
        verify()
    }

    fun verify() = send { session.verifyEmail(token) }

    /** Pour le renvoi d'un lien, qui a son propre envoi. */
    fun resendModel() = ResendVerificationModel(api)
}

/** Demander un nouveau lien quand celui-ci ne vaut plus. La réponse est l'adresse envoyée. */
internal class ResendVerificationModel(private val api: SerelinaApi) : FormModel<String>() {
    fun resend(email: String) {
        val address = email.trim()
        send { api.resendVerification(address).map { address } }
    }
}
