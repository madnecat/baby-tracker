package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.input.TextFieldState
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.flow.FormModel

/** Le mot de passe est ici et pas dans `rememberSaveable` : Android écrirait l'état sauvegardé hors de l'app. */
internal class LoginModel(private val session: AccountSession) : FormModel<MeResponse>() {
    val password = TextFieldState()

    fun login(email: String) = send { session.login(email.trim(), password.text.toString()) }
}
