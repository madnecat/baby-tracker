package fr.candelaresi.serelina.ui.account

import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel

/**
 * La création du compte. La réponse est l'adresse envoyée, pour l'écran suivant. Le mot de passe est ici, pas dans
 * l'état sauvegardé.
 */
internal class SignupModel(private val session: AccountSession, private val invitation: String?) : FormModel<String>() {
    val password = NewPassword()

    fun signup(displayName: String, email: String, language: String, healthConsent: Boolean, termsAccepted: Boolean) {
        if (!password.accepted()) return
        val address = email.trim()
        val request = SignupRequest(
            displayName.trim(), address, password.state.text.toString(), language, healthConsent, termsAccepted,
            invitationToken = invitation,
            consentVersion = LEGAL_VERSION,
        )
        send { session.signup(request).map { address } }
    }
}
