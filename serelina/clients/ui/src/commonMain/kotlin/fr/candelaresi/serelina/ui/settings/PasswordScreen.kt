package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.account.NewPasswordField
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_eye
import fr.candelaresi.serelina.ui.resources.ic_eye_off
import fr.candelaresi.serelina.ui.resources.login_forgot
import fr.candelaresi.serelina.ui.resources.new_password_hide
import fr.candelaresi.serelina.ui.resources.new_password_show
import fr.candelaresi.serelina.ui.resources.new_password_title
import fr.candelaresi.serelina.ui.resources.password_current
import fr.candelaresi.serelina.ui.resources.password_forgot_note
import fr.candelaresi.serelina.ui.resources.password_forgot_sent
import fr.candelaresi.serelina.ui.resources.password_save
import fr.candelaresi.serelina.ui.resources.password_saved
import fr.candelaresi.serelina.ui.resources.password_too_many
import fr.candelaresi.serelina.ui.resources.password_wrong
import fr.candelaresi.serelina.ui.resources.resend_wait
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Mot de passe » (planche H6.7) : l'actuel, puis le nouveau. */
@Composable
internal fun PasswordScreen(place: SettingsPlace, form: PasswordForm) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    val filled = form.current.text.isNotEmpty() && form.new.state.text.isNotEmpty()
    val refusal = form.problem.refusal
    SettingScreen(place, SettingKind.Password) {
        CurrentPasswordField(form.current, stringResource(Res.string.password_current), refusal, ImeAction.Next)
        NewPasswordField(
            form.new.state,
            stringResource(Res.string.new_password_title),
            refused = form.new.triedTooShort || refusal == ErrorCode.PASSWORD_TOO_SHORT,
            revealed = revealed,
            onKeyboardAction = { if (filled) form.save() },
        )
        // Décalé de sa marge : l'icône s'aligne sur le champ.
        TextAction(
            stringResource(if (revealed) Res.string.new_password_hide else Res.string.new_password_show),
            { revealed = !revealed },
            Modifier.offset(x = -Space.s),
            icon = if (revealed) Res.drawable.ic_eye_off else Res.drawable.ic_eye,
        )
        // Tant qu'on ne retape rien.
        DoneNote(form.done?.takeIf { !filled }?.let { stringResource(Res.string.password_saved) })
        PasswordProblem(form.problem?.takeIf { refusal != ErrorCode.PASSWORD_TOO_SHORT })
        PrimaryButton(stringResource(Res.string.password_save), form::save, Modifier.fillMaxWidth(), enabled = filled, busy = form.sending)
        ForgottenPassword(place)
    }
}

/** Le mot de passe du compte. [refusal] : le code du dernier refus. */
@Composable
internal fun CurrentPasswordField(state: TextFieldState, label: String, refusal: ErrorCode?, imeAction: ImeAction, onValidate: () -> Unit = {}) = TextField(
    state,
    label,
    password = true,
    error = stringResource(Res.string.password_wrong).takeIf { refusal == ErrorCode.CURRENT_PASSWORD_WRONG },
    content = ContentType.Password,
    keyboardOptions = KeyboardOptions(imeAction = imeAction),
    onKeyboardAction = {
        if (imeAction == ImeAction.Next) it()
        onValidate()
    },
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
        Modifier.offset(x = -Space.s),
        enabled = seconds == 0 && !reset.sending,
    )
    if (reset.resend.confirmed) DoneNote(stringResource(Res.string.password_forgot_sent, email))
    else CardLabel(stringResource(Res.string.password_forgot_note, email))
    RefusedNote(reset.problem)
}
