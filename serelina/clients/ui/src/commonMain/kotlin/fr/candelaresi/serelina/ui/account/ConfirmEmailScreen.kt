package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.emphasized
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_change_email
import fr.candelaresi.serelina.ui.resources.confirm_detail
import fr.candelaresi.serelina.ui.resources.confirm_open_mail
import fr.candelaresi.serelina.ui.resources.confirm_resend
import fr.candelaresi.serelina.ui.resources.confirm_resent
import fr.candelaresi.serelina.ui.resources.confirm_sent
import fr.candelaresi.serelina.ui.resources.confirm_title
import fr.candelaresi.serelina.ui.resources.ic_mail
import org.jetbrains.compose.resources.stringResource

/** « Confirmer l'adresse » (planche H7.2 bis). */
@Composable
internal fun ConfirmEmailScreen(email: String, model: ConfirmEmailModel, device: Device, onBack: () -> Unit, onChangeEmail: () -> Unit) {
    FlowScreen(
        stringResource(Res.string.confirm_title),
        onBack,
        footer = {
            if (device.canOpenMail) {
                PrimaryButton(stringResource(Res.string.confirm_open_mail), device::openMail, Modifier.fillMaxWidth())
            }
            ResendButton(stringResource(Res.string.confirm_resend), model.wait, model::resend)
            TextAction(stringResource(Res.string.confirm_change_email), onChangeEmail)
        },
    ) {
        FlowMessage(
            Res.drawable.ic_mail,
            emphasized(stringResource(Res.string.confirm_sent, email), email),
            stringResource(Res.string.confirm_detail),
        )
        ResentNote(model.resent && model.wait.seconds > 0, stringResource(Res.string.confirm_resent))
        model.problem?.let { ProblemNote(accountProblemText(it)) }
    }
}
