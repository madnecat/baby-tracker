package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.onboarding.InviteResult
import fr.candelaresi.serelina.ui.onboarding.InviteRole
import fr.candelaresi.serelina.ui.onboarding.InviteRoles
import fr.candelaresi.serelina.ui.onboarding.Inviting
import fr.candelaresi.serelina.ui.onboarding.ShareInvitation
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.household_invite_parent
import fr.candelaresi.serelina.ui.resources.household_invite_scan
import fr.candelaresi.serelina.ui.resources.household_invite_title
import fr.candelaresi.serelina.ui.resources.household_invite_valid
import fr.candelaresi.serelina.ui.resources.ic_eye
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.invite_role
import fr.candelaresi.serelina.ui.resources.member_caregiver_detail
import fr.candelaresi.serelina.ui.resources.tab_household
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Inviter » (planches H5.2 et H10.6) : le rôle d'abord, puis le QR code ou le lien. [inviter] : le nom du compte connecté. */
@Composable
internal fun InviteMemberScreen(navigator: Navigator, model: Inviting, session: HouseholdSession, device: Device, inviter: String) {
    var shared by rememberSaveable { mutableStateOf<String?>(null) }
    val title = stringResource(Res.string.household_invite_title)
    InvitationGone(model.invitation?.id, session.reader) { navigator.back(Screen.Invite) }
    AppScreen(title, back = BackLink(stringResource(Res.string.tab_household)) { navigator.back(Screen.Invite) }) {
        ScrollingColumn {
            if (LocalInSidePane.current) CardTitle(title)
            GroupName(stringResource(Res.string.invite_role), Modifier.padding(start = Space.xs))
            InviteRoles(model)
            InfoNote(
                stringResource(if (model.role == InviteRole.Parent) Res.string.household_invite_parent else Res.string.member_caregiver_detail),
                icon = Res.drawable.ic_eye,
            )
            InviteResult(model) { Text(stringResource(Res.string.household_invite_scan), textAlign = TextAlign.Center, style = Serelina.type.labelStrong) }
            ShareInvitation(model, device, inviter, shared) { shared = it }
            InfoNote(stringResource(Res.string.household_invite_valid), icon = Res.drawable.ic_info)
        }
    }
}

/** L'invitation [shown] a été acceptée, ou annulée dans la liste à côté : son QR code ne sert plus. */
@Composable
private fun InvitationGone(shown: String?, reader: HouseholdReader, onGone: () -> Unit) {
    val answer by reader.household.collectAsStateWithLifecycle()
    val listed = answer.value?.invitations.orEmpty().any { it.id == shown }
    // La liste met un instant à apprendre une invitation toute neuve.
    var known by rememberSaveable(shown) { mutableStateOf(false) }
    LaunchedEffect(listed) { if (listed) known = true else if (known) onGone() }
}
