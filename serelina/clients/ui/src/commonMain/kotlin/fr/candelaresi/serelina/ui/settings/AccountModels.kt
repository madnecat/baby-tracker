package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.UpdateMeRequest
import fr.candelaresi.serelina.ui.account.EmailResend
import fr.candelaresi.serelina.ui.account.NewPassword
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel

// Les envois du compte, un petit modèle chacun.

/** [onUnseen] : refusé, une fois l'écran quitté. */
internal class NameModel(private val session: AccountSession, private val onUnseen: () -> Unit) : FormModel<Unit>(), NameForm {
    override fun rename(name: String) = send { session.update(UpdateMeRequest(displayName = name)).map { } }

    override fun unseen(result: ApiResult<Unit>) {
        if (result.problem != null) onUnseen()
    }
}

internal class AccountActionModel(private val call: suspend () -> ApiResult<Unit>) : FormModel<Unit>(), AccountAction {
    override fun run() {
        consumeDone()
        send(call)
    }
}

internal class PasswordResetModel(private val api: SerelinaApi, private val email: String) : FormModel<Unit>(), PasswordReset {
    override val resend = EmailResend(viewModelScope)

    override fun request() = send { resend.attempt { api.requestPasswordReset(email) } }
}

internal class PasswordModel(private val api: SerelinaApi) : FormModel<Unit>(), PasswordForm {
    override val current = TextFieldState()
    override val new = NewPassword()

    override fun save() {
        if (!new.accepted()) return
        consumeDone()
        send {
            api.changePassword(current.text.toString(), new.state.text.toString()).also {
                if (it is ApiResult.Success) {
                    current.clearText()
                    new.clear()
                }
            }
        }
    }
}

internal class AccountDeletionModel(private val session: AccountSession) : FormModel<Unit>(), AccountDeletion {
    override val password = TextFieldState()

    override fun delete() = send { session.delete(password.text.toString()) }
}
