package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel

/**
 * La création du compte. La réponse est l'adresse envoyée, pour l'écran suivant. Le mot de passe est ici, pas dans
 * l'état sauvegardé.
 */
internal class SignupModel(private val api: SerelinaApi, private val invitation: String?) : FormModel<String>() {
    val password = TextFieldState()

    /** Un envoi a été essayé avec un mot de passe trop court : le champ le dit sans attendre qu'on le quitte. */
    var triedTooShort by mutableStateOf(false)
        private set

    fun signup(displayName: String, email: String, language: String, healthConsent: Boolean, termsAccepted: Boolean) {
        if (password.text.length < PASSWORD_MIN_LENGTH) {
            triedTooShort = true
            return
        }
        val address = email.trim()
        val request = SignupRequest(
            displayName.trim(), address, password.text.toString(), language, healthConsent, termsAccepted, invitation,
        )
        send { api.signup(request).map { address } }
    }
}
