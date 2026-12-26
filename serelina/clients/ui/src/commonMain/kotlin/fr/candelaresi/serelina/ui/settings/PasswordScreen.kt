package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.account.NewPasswordField
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_eye
import fr.candelaresi.serelina.ui.resources.ic_eye_off
import fr.candelaresi.serelina.ui.resources.new_password_hide
import fr.candelaresi.serelina.ui.resources.new_password_show
import fr.candelaresi.serelina.ui.resources.new_password_title
import fr.candelaresi.serelina.ui.resources.password_current
import fr.candelaresi.serelina.ui.resources.password_save
import fr.candelaresi.serelina.ui.resources.password_saved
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
