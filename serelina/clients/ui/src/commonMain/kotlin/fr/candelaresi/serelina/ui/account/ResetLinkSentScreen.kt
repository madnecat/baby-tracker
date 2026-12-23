package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.emphasized
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.sent_back_to_login
import fr.candelaresi.serelina.ui.resources.sent_detail
import fr.candelaresi.serelina.ui.resources.sent_message
import fr.candelaresi.serelina.ui.resources.sent_resend
import fr.candelaresi.serelina.ui.resources.sent_resent
import fr.candelaresi.serelina.ui.resources.sent_title
import org.jetbrains.compose.resources.stringResource

/** « Vérifiez vos e-mails » (planche H7.12). Ne dit jamais si le compte existe. */
@Composable
internal fun ResetLinkSentScreen(email: String, model: ForgotPasswordModel, onBack: () -> Unit, onLogin: () -> Unit) {
    FlowScreen(
        stringResource(Res.string.sent_title),
        onBack,
        footer = {
            ResendButton(stringResource(Res.string.sent_resend), model.wait) { model.request(email) }
            PrimaryButton(stringResource(Res.string.sent_back_to_login), onLogin, Modifier.fillMaxWidth())
        },
    ) {
        FlowMessage(
            Res.drawable.ic_mail,
            emphasized(stringResource(Res.string.sent_message, email), email),
            stringResource(Res.string.sent_detail),
        )
        ResentNote(model.resent && model.wait.seconds > 0, stringResource(Res.string.sent_resent))
        model.problem?.let { ProblemNote(accountProblemText(it)) }
    }
}
