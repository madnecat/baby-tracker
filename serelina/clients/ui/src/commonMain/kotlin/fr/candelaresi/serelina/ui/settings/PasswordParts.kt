package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.login_forgot
import fr.candelaresi.serelina.ui.resources.password_forgot_note
import fr.candelaresi.serelina.ui.resources.password_forgot_sent
import fr.candelaresi.serelina.ui.resources.password_too_many
import fr.candelaresi.serelina.ui.resources.password_wrong
import fr.candelaresi.serelina.ui.resources.resend_wait
import org.jetbrains.compose.resources.stringResource

// Commun à « Mot de passe » et « Supprimer mon compte ».

/** Le mot de passe du compte. [refusal] : le code du dernier refus. */
@Composable
internal fun CurrentPasswordField(state: TextFieldState, label: String, refusal: ErrorCode?, imeAction: ImeAction) = TextField(
    state,
    label,
    password = true,
    error = stringResource(Res.string.password_wrong).takeIf { refusal == ErrorCode.CURRENT_PASSWORD_WRONG },
    content = ContentType.Password,
    keyboardOptions = KeyboardOptions(imeAction = imeAction),
    onKeyboardAction = { if (imeAction == ImeAction.Next) it() },
)

/** Ce qui a empêché l'envoi, hors mot de passe faux, qui se dit sous son champ. */
@Composable
internal fun PasswordProblem(problem: ApiProblem?) = when (problem.refusal) {
    ErrorCode.CURRENT_PASSWORD_WRONG -> Unit
    // Le serveur compte cinq essais par quart d'heure.
    ErrorCode.TOO_MANY_ATTEMPTS -> ProblemNote(stringResource(Res.string.password_too_many))
    else -> RefusedNote(problem)
}

/** « Mot de passe oublié ? » : le lien part à l'adresse du compte, sans la redemander. */
@Composable
internal fun ForgottenPassword(place: SettingsPlace) {
    val reset = place.settings.passwordReset
    val email = place.settings.account.email
    val seconds = reset.resend.wait.seconds
    val again = stringResource(Res.string.login_forgot)
    OwnsSending(reset)
    TextAction(
        if (seconds > 0) stringResource(Res.string.resend_wait, again, seconds) else again,
        reset::request,
        Modifier.fillMaxWidth(),
        enabled = seconds == 0 && !reset.sending,
    )
    if (reset.resend.confirmed) DoneNote(stringResource(Res.string.password_forgot_sent, email))
    else HintLine(stringResource(Res.string.password_forgot_note, email), Res.drawable.ic_mail)
    RefusedNote(reset.problem)
}
