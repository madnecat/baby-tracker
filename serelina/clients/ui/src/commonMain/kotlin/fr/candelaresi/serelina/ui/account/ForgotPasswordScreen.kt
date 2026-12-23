package fr.candelaresi.serelina.ui.account

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.forgot_from_login
import fr.candelaresi.serelina.ui.resources.forgot_intro
import fr.candelaresi.serelina.ui.resources.forgot_submit
import fr.candelaresi.serelina.ui.resources.forgot_title
import fr.candelaresi.serelina.ui.resources.signup_email_wrong
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/** « Mot de passe oublié » (planche H7.11). */
@Composable
internal fun ForgotPasswordScreen(initialEmail: String, model: ForgotPasswordModel, onBack: () -> Unit, onSent: (String) -> Unit) {
    val email = rememberTextFieldState(initialEmail)
    val filled = email.text.isNotBlank()
    val submit = { if (filled) model.request(email.text.toString()) }
    val problem = model.problem
    val wrongEmail = model.refusal == ErrorCode.VALIDATION_FAILED && (problem as? ApiProblem.Refused)?.field == "email"
    OnDone(model, onSent)

    FlowScreen(
        stringResource(Res.string.forgot_title),
        onBack,
        footer = {
            PrimaryButton(stringResource(Res.string.forgot_submit), submit, Modifier.fillMaxWidth(), enabled = filled, busy = model.sending)
        },
    ) {
        FlowIntro(stringResource(Res.string.forgot_intro))
        EmailField(
            email,
            ImeAction.Send,
            error = stringResource(Res.string.signup_email_wrong).takeIf { wrongEmail },
            onKeyboardAction = { submit() },
        )
        AnimatedVisibility(initialEmail.isNotEmpty() && email.text.toString() == initialEmail) {
            Text(stringResource(Res.string.forgot_from_login), color = Serelina.colors.text2, style = Serelina.type.label)
        }
        if (problem != null && !wrongEmail) ProblemNote(accountProblemText(problem))
    }
}
