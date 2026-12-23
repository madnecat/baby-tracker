package fr.candelaresi.serelina.ui.account

import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel

/** La demande d'un lien pour « Mot de passe oublié » (H7.11). La réponse est l'adresse envoyée. */
internal class ForgotPasswordModel(private val api: SerelinaApi) : FormModel<String>() {
    fun request(email: String) {
        val address = email.trim()
        send { api.requestPasswordReset(address).map { address } }
    }
}
