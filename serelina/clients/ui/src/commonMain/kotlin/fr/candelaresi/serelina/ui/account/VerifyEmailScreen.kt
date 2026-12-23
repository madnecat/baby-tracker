package fr.candelaresi.serelina.ui.account

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_resend
import fr.candelaresi.serelina.ui.resources.confirm_title
import fr.candelaresi.serelina.ui.resources.ic_link_2_off
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.retry_action
import fr.candelaresi.serelina.ui.resources.signup_email_wrong
import fr.candelaresi.serelina.ui.resources.verify_expired
import fr.candelaresi.serelina.ui.resources.verify_expired_title
import fr.candelaresi.serelina.ui.resources.verify_login
import fr.candelaresi.serelina.ui.resources.verify_pending
import org.jetbrains.compose.resources.stringResource

/** Ce que montre l'écran du lien de confirmation. */
private enum class Verification { Pending, Expired, Failed }

/**
 * Le lien de confirmation vient d'être ouvert. Pas de planche : la mise en page de « Confirmer l'adresse » (H7.2 bis)
 * et du lien expiré (H7.15).
 */
@Composable
internal fun VerifyEmailScreen(model: VerifyEmailModel, onVerified: (MeResponse) -> Unit, onResent: (String) -> Unit, onLogin: () -> Unit) {
    OnDone(model, onVerified)
    val state = when {
        model.sending || model.problem == null -> Verification.Pending
        model.refusal == ErrorCode.TOKEN_INVALID -> Verification.Expired
        else -> Verification.Failed
    }
    Crossfade(state) {
        when (it) {
            Verification.Pending -> FlowScreen(stringResource(Res.string.confirm_title)) {
                FlowMessage(Res.drawable.ic_mail, AnnotatedString(stringResource(Res.string.verify_pending)))
            }
            Verification.Expired -> ExpiredConfirmation(viewModel { model.resendModel() }, onResent, onLogin)
            Verification.Failed -> FlowScreen(
                stringResource(Res.string.confirm_title),
                footer = {
                    PrimaryButton(stringResource(Res.string.retry_action), { model.verify() }, Modifier.fillMaxWidth())
                    TextAction(stringResource(Res.string.verify_login), onLogin)
                },
            ) { model.problem?.let { problem -> ProblemNote(accountProblemText(problem)) } }
        }
    }
}

@Composable
private fun ExpiredConfirmation(model: ResendVerificationModel, onResent: (String) -> Unit, onLogin: () -> Unit) {
    val email = rememberTextFieldState()
    val filled = email.text.isNotBlank()
    val submit = { if (filled) model.resend(email.text.toString()) }
    val problem = model.problem
    val wrongEmail = model.refusal == ErrorCode.VALIDATION_FAILED && (problem as? ApiProblem.Refused)?.field == "email"
    OnDone(model, onResent)

    FlowScreen(
        stringResource(Res.string.verify_expired_title),
        footer = {
            PrimaryButton(stringResource(Res.string.confirm_resend), submit, Modifier.fillMaxWidth(), enabled = filled, busy = model.sending)
            // L'adresse est peut-être déjà confirmée.
            TextAction(stringResource(Res.string.verify_login), onLogin)
        },
    ) {
        FlowMessage(Res.drawable.ic_link_2_off, AnnotatedString(stringResource(Res.string.verify_expired)))
        EmailField(
            email,
            ImeAction.Send,
            error = stringResource(Res.string.signup_email_wrong).takeIf { wrongEmail },
            onKeyboardAction = { submit() },
        )
        if (problem != null && !wrongEmail) ProblemNote(accountProblemText(problem))
    }
}
