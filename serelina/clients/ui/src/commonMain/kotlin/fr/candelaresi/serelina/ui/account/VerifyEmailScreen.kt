package fr.candelaresi.serelina.ui.account

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_title
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.verify_login
import fr.candelaresi.serelina.ui.resources.verify_pending
import org.jetbrains.compose.resources.stringResource

/** Ce que montre l'écran du lien de confirmation. */
private enum class Verification { Pending, Password, Expired, Failed }

/**
 * Le lien de confirmation vient d'être ouvert. Pas de planche : la mise en page de « Confirmer l'adresse » (H7.2 bis)
 * et du lien expiré (H7.15).
 */
@Composable
internal fun VerifyEmailScreen(
    model: VerifyEmailModel,
    onBack: () -> Unit,
    onVerified: (MeResponse) -> Unit,
    onResent: (String) -> Unit,
    onLogin: () -> Unit,
    onForgot: () -> Unit,
) {
    OnDone(model, onVerified)
    val state = when {
        !model.sending && model.refusal == ErrorCode.TOKEN_INVALID -> Verification.Expired
        model.asksPassword -> Verification.Password
        model.sending || model.problem == null -> Verification.Pending
        else -> Verification.Failed
    }
    Crossfade(state) {
        when (it) {
            Verification.Pending -> FlowScreen(stringResource(Res.string.confirm_title), onBack) {
                FlowMessage(Res.drawable.ic_mail, AnnotatedString(stringResource(Res.string.verify_pending)))
            }
            Verification.Password -> ConfirmationPassword(model, onBack, onForgot)
            Verification.Expired -> ExpiredConfirmation(viewModel { model.resendModel() }, onBack, onResent, onLogin)
            Verification.Failed -> FlowScreen(
                stringResource(Res.string.confirm_title),
                onBack,
                footer = {
                    PrimaryButton(stringResource(Res.string.flow_retry), { model.verify() }, Modifier.fillMaxWidth())
                    TextAction(stringResource(Res.string.verify_login), onLogin)
                },
            ) { model.problem?.let { problem -> ProblemNote(flowProblemText(problem)) } }
        }
    }
}
