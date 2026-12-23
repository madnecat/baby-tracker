package fr.candelaresi.serelina.ui.invitation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.ui.account.accountProblemText
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_users
import fr.candelaresi.serelina.ui.resources.invitation_accept
import fr.candelaresi.serelina.ui.resources.invitation_days_left
import fr.candelaresi.serelina.ui.resources.invitation_login
import fr.candelaresi.serelina.ui.resources.invitation_role
import fr.candelaresi.serelina.ui.resources.invitation_role_caregiver
import fr.candelaresi.serelina.ui.resources.invitation_role_caregiver_detail
import fr.candelaresi.serelina.ui.resources.invitation_role_parent
import fr.candelaresi.serelina.ui.resources.invitation_role_parent_detail
import fr.candelaresi.serelina.ui.resources.invitation_signup
import fr.candelaresi.serelina.ui.resources.invitation_title
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import kotlin.time.Clock
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** L'invitation elle-même : qui invite, avec quel rôle, et comment l'accepter. */
@Composable
internal fun InvitationOffer(
    invitation: InvitationInspectResponse,
    model: InvitationModel,
    signedIn: Boolean,
    exits: InvitationExits,
) = FlowScreen(
    stringResource(Res.string.invitation_title),
    exits.onBack.takeUnless { model.sending },
    footer = {
        if (signedIn) {
            PrimaryButton(stringResource(Res.string.invitation_accept), { model.accept() }, Modifier.fillMaxWidth(), busy = model.sending)
        } else {
            PrimaryButton(stringResource(Res.string.invitation_signup), exits.onSignup, Modifier.fillMaxWidth())
            SecondaryButton(stringResource(Res.string.invitation_login), exits.onLogin, Modifier.fillMaxWidth())
        }
        val days = remember(invitation.expiresAt) { daysLeft(invitation.expiresAt, Clock.System.now()) }
        if (days != null) {
            Text(
                pluralStringResource(Res.plurals.invitation_days_left, days, days),
                color = Serelina.colors.text2,
                style = Serelina.type.label,
            )
        }
    },
) {
    val inviter = invitation.inviterName
    if (inviter == null) {
        FlowMessage(Res.drawable.ic_users, invitationSentence(invitation))
    } else {
        Column(Modifier.fillMaxWidth().padding(top = 24.dp), Arrangement.spacedBy(Space.m), Alignment.CenterHorizontally) {
            Avatar(inviter, size = AvatarSize.Large)
            Text(
                invitationSentence(invitation),
                textAlign = TextAlign.Center,
                style = Serelina.type.body.copy(fontSize = 20.sp, lineHeight = 28.sp),
            )
        }
    }
    RoleCard(invitation.role)
    model.problem?.let { ProblemNote(accountProblemText(it)) }
}

@Composable
private fun RoleCard(role: String) {
    val parent = role == "parent"
    Card(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Text(stringResource(Res.string.invitation_role), color = Serelina.colors.text2, style = Serelina.type.label)
        Text(
            stringResource(if (parent) Res.string.invitation_role_parent else Res.string.invitation_role_caregiver),
            style = Serelina.type.sheetTitle,
        )
        Text(
            stringResource(if (parent) Res.string.invitation_role_parent_detail else Res.string.invitation_role_caregiver_detail),
            color = Serelina.colors.text2,
            style = Serelina.type.body,
        )
    }
}
