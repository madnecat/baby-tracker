package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.onboarding.InviteRole
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_eye
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.ic_user_minus
import fr.candelaresi.serelina.ui.resources.invite_role
import fr.candelaresi.serelina.ui.resources.member_caregiver_detail
import fr.candelaresi.serelina.ui.resources.member_caregiver_sees
import fr.candelaresi.serelina.ui.resources.member_entries
import fr.candelaresi.serelina.ui.resources.member_invite_parent
import fr.candelaresi.serelina.ui.resources.member_only_parent
import fr.candelaresi.serelina.ui.resources.member_quit
import fr.candelaresi.serelina.ui.resources.member_remove
import fr.candelaresi.serelina.ui.resources.member_role_note
import fr.candelaresi.serelina.ui.resources.member_since
import fr.candelaresi.serelina.ui.resources.member_title
import fr.candelaresi.serelina.ui.resources.people_you
import fr.candelaresi.serelina.ui.resources.tab_household
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayText
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Un membre du foyer (planches H5.5, H5.13 et H5.15) : son rôle se lit, il ne se change pas. */
@Composable
internal fun MemberScreen(accountId: String, navigator: Navigator, people: People, session: HouseholdSession) {
    val screen = Screen.Member(accountId)
    val answer by session.reader.household.collectAsStateWithLifecycle()
    val household = answer.value
    val member = household?.members?.find { it.accountId == accountId }
    // Retiré, d'ici ou par l'autre parent.
    val gone = household != null && member == null
    LaunchedEffect(gone) { if (gone) navigator.back(screen) }
    AppScreen(stringResource(Res.string.member_title), back = BackLink(stringResource(Res.string.tab_household)) { navigator.back(screen) }) {
        ScrollingColumn {
            if (household == null) return@ScrollingColumn NothingYet(answer.problem, session.reader::retry)
            if (member == null) return@ScrollingColumn
            MemberHeader(member, me = accountId == people.accountId)
            ListCard { ListRow(stringResource(Res.string.invite_role), value = roleText(member.role)) }
            if (accountId != people.accountId) InfoNote(stringResource(Res.string.member_role_note), icon = Res.drawable.ic_info)
            val stuck = accountId == people.accountId && household.hasOnlyOneParent
            if (stuck) OnlyParent { navigator.open(Screen.Invite) }
            if (member.isParent) people.parents.find { it.accountId == accountId }?.let { FeaturesRow(it, navigator) }
            else ListCard { ListRow(stringResource(Res.string.member_caregiver_sees), detail = stringResource(Res.string.member_caregiver_detail), icon = Res.drawable.ic_eye) }
            if (!stuck) ListCard {
                ListRow(
                    stringResource(if (accountId == people.accountId) Res.string.member_quit else Res.string.member_remove),
                    icon = Res.drawable.ic_user_minus,
                    destructive = true,
                ) { navigator.openPanel(Panel.RemoveMember(accountId)) }
            }
        }
    }
}

internal val HouseholdMember.isParent get() = role == InviteRole.Parent.code

/** Un foyer garde toujours un parent : le dernier ne peut pas partir. */
internal val HouseholdResponse.hasOnlyOneParent get() = members.count { it.isParent } == 1

@Composable
private fun MemberHeader(member: HouseholdMember, me: Boolean) = Column(
    Modifier.fillMaxWidth().padding(vertical = Space.s),
    Arrangement.spacedBy(Space.s),
    Alignment.CenterHorizontally,
) {
    val joined = LocalHouseholdClock.current.local(Instant.parse(member.joinedAt)).date
    Avatar(member.displayName, size = AvatarSize.Large)
    Text(member.displayName, style = Serelina.type.sheetTitle)
    Text(
        listOfNotNull(
            stringResource(Res.string.people_you).takeIf { me },
            stringResource(Res.string.member_since, dayText(joined)),
            pluralStringResource(Res.plurals.member_entries, member.entryCount, member.entryCount),
        ).joinToString(SEPARATOR),
        color = Serelina.colors.text2,
        textAlign = TextAlign.Center,
        style = Serelina.type.label,
    )
}

/** Un foyer garde toujours un parent : dire quoi faire, à la place de « Quitter » (planche H5.15). */
@Composable
internal fun OnlyParent(onInvite: () -> Unit) {
    InfoNote(stringResource(Res.string.member_only_parent), icon = Res.drawable.ic_info)
    SecondaryButton(stringResource(Res.string.member_invite_parent), onInvite, Modifier.fillMaxWidth())
}
