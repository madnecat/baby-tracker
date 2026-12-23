package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.emphasized
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_change_email
import fr.candelaresi.serelina.ui.resources.confirm_detail
import fr.candelaresi.serelina.ui.resources.confirm_open_mail
import fr.candelaresi.serelina.ui.resources.confirm_resend
import fr.candelaresi.serelina.ui.resources.confirm_resent
import fr.candelaresi.serelina.ui.resources.confirm_sent
import fr.candelaresi.serelina.ui.resources.confirm_title
import fr.candelaresi.serelina.ui.resources.confirm_unverified
import fr.candelaresi.serelina.ui.resources.confirm_unverified_detail
import fr.candelaresi.serelina.ui.resources.ic_mail
import org.jetbrains.compose.resources.stringResource

/**
 * « Confirmer l'adresse » (planche H7.2 bis). Tant qu'aucun e-mail n'est parti ([sent] faux et aucun renvoi), l'écran
 * ne prétend pas le contraire.
 */
@Composable
internal fun ConfirmEmailScreen(
    email: String,
    model: ConfirmEmailModel,
    device: Device,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    sent: Boolean = true,
) {
    val linkSent = sent || model.resentOnce
    FlowScreen(
        stringResource(Res.string.confirm_title),
        onBack,
        footer = {
            if (device.canOpenMail) {
                PrimaryButton(stringResource(Res.string.confirm_open_mail), device::openMail, Modifier.fillMaxWidth())
            }
            ResendButton(stringResource(Res.string.confirm_resend), model.emailResend.wait, model::resend)
            TextAction(stringResource(Res.string.confirm_change_email), onChangeEmail)
        },
    ) {
        FlowMessage(
            Res.drawable.ic_mail,
            emphasized(stringResource(if (linkSent) Res.string.confirm_sent else Res.string.confirm_unverified, email), email),
            stringResource(if (linkSent) Res.string.confirm_detail else Res.string.confirm_unverified_detail),
        )
        ResentNote(model.emailResend.confirmed, stringResource(Res.string.confirm_resent))
        model.problem?.let { ProblemNote(flowProblemText(it)) }
    }
}
