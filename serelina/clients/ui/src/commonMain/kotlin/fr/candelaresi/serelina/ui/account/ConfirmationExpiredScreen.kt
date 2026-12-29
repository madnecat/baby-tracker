package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_resend
import fr.candelaresi.serelina.ui.resources.ic_link_2_off
import fr.candelaresi.serelina.ui.resources.signup_email_wrong
import fr.candelaresi.serelina.ui.resources.verify_expired
import fr.candelaresi.serelina.ui.resources.verify_expired_title
import fr.candelaresi.serelina.ui.resources.verify_login
import org.jetbrains.compose.resources.stringResource

/** Le lien de confirmation ne vaut plus : on en demande un autre en donnant son adresse. */
@Composable
internal fun ExpiredConfirmation(model: ResendVerificationModel, onBack: () -> Unit, onResent: (String) -> Unit, onLogin: () -> Unit) {
    val email = rememberTextFieldState()
    val filled = email.text.isNotBlank()
    val submit = { if (filled) model.resend(email.text.toString()) }
    val problem = model.problem
    val wrongEmail = model.refusedField == "email"
    OnDone(model, onResent)

    FlowScreen(
        stringResource(Res.string.verify_expired_title),
        onBack,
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
        if (problem != null && !wrongEmail) ProblemNote(flowProblemText(problem))
    }
}
