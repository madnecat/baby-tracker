package fr.candelaresi.serelina.ui.account

import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.SerelinaApi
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
