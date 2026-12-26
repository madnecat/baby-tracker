package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.PendingInvitation
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.invitation.daysLeft
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.main.shownPerson
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.household_invite
import fr.candelaresi.serelina.ui.resources.household_members
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.resources.invitation_cancel
import fr.candelaresi.serelina.ui.resources.invitation_cancel_spoken
import fr.candelaresi.serelina.ui.resources.invitation_expires_in
import fr.candelaresi.serelina.ui.resources.invitation_pending
import fr.candelaresi.serelina.ui.resources.nochild_add_child
import fr.candelaresi.serelina.ui.resources.people_children
import fr.candelaresi.serelina.ui.resources.people_you
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentMinute
import org.jetbrains.compose.resources.stringResource

/** « Enfants », et « Ajouter un enfant ». */
@Composable
internal fun ChildrenCard(navigator: Navigator, people: People, onAddChild: () -> Unit) = PeopleGroup(stringResource(Res.string.people_children)) {
    people.children.forEach { child ->
        val screen = Screen.Child(child.id)
        ListRow(
            childName(child, people),
            detail = childDetail(child),
            mark = { Avatar(shownPerson(child), size = AvatarSize.Row) },
            divider = true,
            selected = navigator.isBeside(screen),
        ) { navigator.open(screen) }
    }
    ListRow(stringResource(Res.string.nochild_add_child), icon = Res.drawable.ic_plus, strong = true, onClick = onAddChild)
}

/** « Membres » : leur rôle, les invitations en attente, et « Inviter ». */
@Composable
internal fun MembersCard(navigator: Navigator, people: People, session: HouseholdSession) {
    val answer by session.reader.household.collectAsStateWithLifecycle()
    val household = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
    val cancel = session.invitations
    OnDone(cancel) {
        // Le QR code affiché à côté est peut-être celui qu'on vient d'annuler.
        navigator.back(Screen.Invite)
    }
    RefusedNote(answer.problem, session.reader::retry)
    PeopleGroup(stringResource(Res.string.household_members)) {
        household.members.forEach { member ->
            val screen = Screen.Member(member.accountId)
            ListRow(
                member.displayName,
                detail = listOfNotNull(roleText(member.role), stringResource(Res.string.people_you).takeIf { member.accountId == people.accountId }).joinToString(SEPARATOR),
                mark = { Avatar(member.displayName, size = AvatarSize.Row) },
                divider = true,
                selected = navigator.isBeside(screen),
            ) { navigator.open(screen) }
        }
        household.invitations.forEach { InvitationRow(it) { cancel.cancel(it.id) } }
        ListRow(
            stringResource(Res.string.household_invite),
            icon = Res.drawable.ic_plus,
            strong = true,
            selected = navigator.isBeside(Screen.Invite),
        ) { navigator.open(Screen.Invite) }
    }
    RefusedNote(cancel.problem)
}

/** Une invitation en attente : son rôle et sa durée, pas de nom. Son QR code ne se remontre pas, seul « Annuler » sert : pas de fiche. */
@Composable
private fun InvitationRow(invitation: PendingInvitation, onCancel: () -> Unit) {
    val role = roleText(invitation.role)
    val left = daysLeft(invitation.expiresAt, currentMinute())?.let { stringResource(Res.string.invitation_expires_in, it) }
    val spoken = stringResource(Res.string.invitation_cancel_spoken, role)
    ListRow(
        stringResource(Res.string.invitation_pending),
        detail = listOfNotNull(role, left).joinToString(SEPARATOR),
        mark = {
            Box(Modifier.size(AvatarSize.Row.diameter).border(Sizes.buttonLine, Serelina.colors.text2, Shapes.pill), Alignment.Center) {
                Icon(Res.drawable.ic_mail, label = null, size = 18.dp, color = Serelina.colors.text2)
            }
        },
        divider = true,
        // Décalé de sa marge : le mot s'aligne sur les chevrons.
        end = { TextAction(stringResource(Res.string.invitation_cancel), onCancel, Modifier.offset(x = Space.s).semantics { contentDescription = spoken }) },
    )
}

@Composable
private fun PeopleGroup(title: String, rows: @Composable ColumnScope.() -> Unit) {
    GroupName(title, Modifier.padding(start = Space.xs, top = Space.s))
    ListCard(content = rows)
}
