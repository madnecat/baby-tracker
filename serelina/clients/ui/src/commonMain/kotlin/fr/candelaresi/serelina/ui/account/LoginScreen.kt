package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.field_password
import fr.candelaresi.serelina.ui.resources.login_confirm_email
import fr.candelaresi.serelina.ui.resources.login_forgot
import fr.candelaresi.serelina.ui.resources.login_not_verified
import fr.candelaresi.serelina.ui.resources.login_submit
import fr.candelaresi.serelina.ui.resources.login_title
import fr.candelaresi.serelina.ui.resources.login_wrong
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** Le mot de passe est ici et pas dans `rememberSaveable` : Android écrirait l'état sauvegardé hors de l'app. */
internal class LoginModel(private val session: AccountSession) : FormModel<MeResponse>() {
    val password = TextFieldState()

    fun login(email: String) = send { session.login(email.trim(), password.text.toString()) }
}

/**
 * « Connexion » (planche H7.9). L'écran modèle des formulaires : un `FormModel` pour l'envoi, `FlowScreen` pour la mise
 * en page, l'erreur d'un champ sous ce champ, les autres dans un encart.
 *
 * [onForgot] et [onConfirmEmail] reçoivent l'adresse tapée, pour ne pas la redemander.
 */
@Composable
internal fun LoginScreen(
    initialEmail: String,
    model: LoginModel,
    onBack: () -> Unit,
    onForgot: (String) -> Unit,
    onConfirmEmail: (String) -> Unit,
    onLoggedIn: (MeResponse) -> Unit,
) {
    val email = rememberTextFieldState(initialEmail)
    val filled = email.text.isNotBlank() && model.password.text.isNotEmpty()
    val submit = { if (filled) model.login(email.text.toString()) }
    val wrong = model.refusal == ErrorCode.INVALID_CREDENTIALS
    OnDone(model, onLoggedIn)

    FlowScreen(
        stringResource(Res.string.login_title),
        onBack,
        footer = {
            PrimaryButton(stringResource(Res.string.login_submit), submit, Modifier.fillMaxWidth(), enabled = filled, busy = model.sending)
        },
    ) {
        EmailField(email, ImeAction.Next)
        TextField(
            model.password,
            stringResource(Res.string.field_password),
            password = true,
            error = stringResource(Res.string.login_wrong).takeIf { wrong },
            content = ContentType.Password,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            onKeyboardAction = { submit() },
        )
        LoginProblem(model, onConfirmEmail = { onConfirmEmail(email.text.toString().trim()) })
        // Décalé de sa marge : le texte s'aligne sur les champs.
        TextAction(stringResource(Res.string.login_forgot), { onForgot(email.text.toString().trim()) }, Modifier.offset(x = -Space.s))
    }
}

/** Ce qui empêche de se connecter, hors mot de passe faux. L'API ne le dit qu'après un mot de passe juste. */
@Composable
private fun LoginProblem(model: LoginModel, onConfirmEmail: () -> Unit) {
    val problem = model.problem ?: return
    when (model.refusal) {
        ErrorCode.INVALID_CREDENTIALS -> Unit
        ErrorCode.EMAIL_NOT_VERIFIED -> {
            ProblemNote(stringResource(Res.string.login_not_verified))
            SecondaryButton(stringResource(Res.string.login_confirm_email), onConfirmEmail, Modifier.fillMaxWidth())
        }
        else -> ProblemNote(accountProblemText(problem))
    }
}
