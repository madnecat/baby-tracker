package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

/**
 * Le lien de confirmation : il part tout seul à l'ouverture de l'écran, avec le mot de passe de l'inscription si l'app l'a
 * encore. Sinon, ou s'il n'est pas le bon, l'écran le demande.
 */
internal class VerifyEmailModel(private val session: AccountSession, private val api: SerelinaApi, private val token: String) :
    FormModel<MeResponse>() {
    val password = TextFieldState()

    /** Le mot de passe a été tapé ici : un refus parle de lui, et plus de celui que l'app avait gardé. */
    var typed by mutableStateOf(false)
        private set

    /** Il manque le mot de passe, ou ce n'est pas le bon. */
    val passwordRefused: Boolean get() = refusedField == "password" || refusal == ErrorCode.INVALID_CREDENTIALS

    val asksPassword: Boolean get() = typed || passwordRefused

    init {
        verify()
    }

    fun verify() = send { session.verifyEmail(token, password = null) }

    fun verifyWithPassword() {
        if (password.text.isEmpty()) return
        typed = true
        send { session.verifyEmail(token, password.text.toString()) }
    }

    /** Pour le renvoi d'un lien, qui a son propre envoi. */
    fun resendModel() = ResendVerificationModel(api)
}
