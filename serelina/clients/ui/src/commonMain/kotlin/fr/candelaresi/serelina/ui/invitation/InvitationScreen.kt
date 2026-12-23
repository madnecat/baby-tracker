package fr.candelaresi.serelina.ui.invitation

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.Spinner
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_back
import fr.candelaresi.serelina.ui.resources.flow_continue
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.ic_link_2_off
import fr.candelaresi.serelina.ui.resources.ic_users
import fr.candelaresi.serelina.ui.resources.invitation_already_member
import fr.candelaresi.serelina.ui.resources.invitation_expired
import fr.candelaresi.serelina.ui.resources.invitation_expired_title
import fr.candelaresi.serelina.ui.resources.invitation_other_household
import fr.candelaresi.serelina.ui.resources.invitation_title
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Où mène l'invitation. [onSignup] et [onLogin] : pour qui n'est pas connecté. */
internal class InvitationExits(val onBack: () -> Unit, val onSignup: () -> Unit, val onLogin: () -> Unit, val onJoined: () -> Unit)

/** Ce que montre l'écran. */
private enum class Step { Loading, Failed, Offer, Expired, AlreadyMember, OtherHousehold }

/** « Invitation reçue » (planche H7.8). */
@Composable
internal fun InvitationScreen(model: InvitationModel, signedIn: Boolean, exits: InvitationExits) {
    OnDone(model) { exits.onJoined() }
    // Revenir couperait l'appel, alors que le serveur a peut-être déjà accepté.
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = model.sending) {}
    val step = when {
        model.expired -> Step.Expired
        model.refusal == ErrorCode.ALREADY_MEMBER -> Step.AlreadyMember
        model.refusal == ErrorCode.ALREADY_IN_HOUSEHOLD -> Step.OtherHousehold
        model.invitation == null -> Step.Loading
        model.invitation is ApiResult.Failure -> Step.Failed
        else -> Step.Offer
    }
    Crossfade(step) {
        when (it) {
            Step.Loading -> FlowScreen(stringResource(Res.string.invitation_title), exits.onBack) {
                Box(Modifier.fillMaxWidth().padding(top = Space.xl), Alignment.Center) { Spinner() }
            }
            Step.Failed -> FlowScreen(
                stringResource(Res.string.invitation_title),
                exits.onBack,
                footer = { PrimaryButton(stringResource(Res.string.flow_retry), model::inspect, Modifier.fillMaxWidth()) },
            ) { model.invitation?.problem?.let { problem -> ProblemNote(flowProblemText(problem)) } }
            Step.Offer -> (model.invitation as? ApiResult.Success)?.let { found ->
                InvitationOffer(found.value, model, signedIn, exits)
            }
            Step.Expired -> InvitationEnd(
                Res.string.invitation_expired_title, Res.drawable.ic_link_2_off, Res.string.invitation_expired,
                Res.string.flow_back, exits.onBack,
            )
            Step.AlreadyMember -> InvitationEnd(
                Res.string.invitation_title, Res.drawable.ic_users, Res.string.invitation_already_member,
                Res.string.flow_continue, exits.onJoined,
            )
            Step.OtherHousehold -> InvitationEnd(
                Res.string.invitation_title, Res.drawable.ic_users, Res.string.invitation_other_household,
                Res.string.flow_back, exits.onBack,
            )
        }
    }
}

/** Une invitation qui ne peut pas aboutir : pourquoi, et un seul bouton. */
@Composable
private fun InvitationEnd(
    title: StringResource,
    icon: DrawableResource,
    message: StringResource,
    button: StringResource,
    onClick: () -> Unit,
) = FlowScreen(
    stringResource(title),
    footer = { PrimaryButton(stringResource(button), onClick, Modifier.fillMaxWidth()) },
) {
    FlowMessage(icon, AnnotatedString(stringResource(message)))
}
