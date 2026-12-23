package fr.candelaresi.serelina.ui.account

import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel

/** Demander un nouveau lien de confirmation quand le premier ne vaut plus. La réponse est l'adresse envoyée. */
internal class ResendVerificationModel(private val api: SerelinaApi) : FormModel<String>() {
    fun resend(email: String) {
        val address = email.trim()
        send { api.resendVerification(address).map { address } }
    }
}
