package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.household.ChildDateSheet
import fr.candelaresi.serelina.ui.household.ChildNameSheet
import fr.candelaresi.serelina.ui.household.RemoveChildSheet
import fr.candelaresi.serelina.ui.household.RemoveExpectedSheet
import fr.candelaresi.serelina.ui.household.RemoveMemberSheet
import fr.candelaresi.serelina.ui.household.isParent
import fr.candelaresi.serelina.ui.household.ofName
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_birth_date
import fr.candelaresi.serelina.ui.resources.child_due_date
import fr.candelaresi.serelina.ui.resources.child_name
import fr.candelaresi.serelina.ui.resources.member_quit_title
import fr.candelaresi.serelina.ui.resources.member_remove_title
import fr.candelaresi.serelina.ui.resources.profile_remove_expected_title
import fr.candelaresi.serelina.ui.resources.profile_remove_title
import org.jetbrains.compose.resources.stringResource

/** Les feuilles du Foyer : le profil d'un enfant, et les départs. */
internal class HouseholdPanels(private val navigator: Navigator, private val data: MainData) {
    private val session get() = data.household

    /** `null` : [panel] n'est pas à elle. */
    @Composable
    fun title(panel: Panel): String? = when (panel) {
        is Panel.ChildName -> stringResource(Res.string.child_name)
        is Panel.ChildDate -> stringResource(if (rememberChild(panel.childId)?.isExpected == true) Res.string.child_due_date else Res.string.child_birth_date)
        is Panel.RemoveChild -> removeTitle(rememberChild(panel.childId))
        is Panel.RemoveMember -> if (panel.accountId == data.people.accountId) stringResource(Res.string.member_quit_title)
        else stringResource(Res.string.member_remove_title, rememberMember(panel.accountId)?.displayName.orEmpty())
        else -> null
    }

    @Composable
    private fun removeTitle(child: MePerson?) =
        if (child == null || child.isExpected) stringResource(Res.string.profile_remove_expected_title)
        else stringResource(Res.string.profile_remove_title, ofName(nameOf(child)))

    @Composable
    fun Content(panel: Panel, close: () -> Unit) {
        when (panel) {
            is Panel.ChildName -> WithChild(panel.childId, close) { ChildNameSheet(it, session.profile, close) }
            is Panel.ChildDate -> WithChild(panel.childId, close) { ChildDateSheet(it, session.profile, close) }
            is Panel.RemoveChild -> {
                OwnsSending(session.childRemoval)
                OnDone(session.childRemoval) { close() }
                WithChild(panel.childId, close) {
                    if (it.isExpected) RemoveExpectedSheet(it, data.people, session.childRemoval, close) else RemoveChildSheet(it, session.childRemoval, close)
                }
            }
            is Panel.RemoveMember -> RemoveMember(panel.accountId, close)
            else -> Unit
        }
    }

    /** L'enfant de cette feuille. Supprimé, il reste à l'écran le temps qu'elle se ferme. */
    @Composable
    private fun WithChild(childId: String, close: () -> Unit, sheet: @Composable (MePerson) -> Unit) {
        val gone = data.people.children.none { it.id == childId }
        LaunchedEffect(gone) { if (gone) close() }
        rememberChild(childId)?.let { sheet(it) }
    }

    @Composable
    private fun rememberChild(childId: String): MePerson? = rememberLast(childId, data.people.children.find { it.id == childId })

    @Composable
    private fun rememberMember(accountId: String): HouseholdMember? {
        val answer by session.reader.household.collectAsStateWithLifecycle()
        return rememberLast(accountId, answer.value?.members?.find { it.accountId == accountId })
    }

    @Composable
    private fun RemoveMember(accountId: String, close: () -> Unit) {
        OwnsSending(session.memberRemoval)
        OnDone(session.memberRemoval) { close() }
        val answer by session.reader.household.collectAsStateWithLifecycle()
        val household = answer.value ?: return NothingYet(answer.problem, session.reader::retry)
        val gone = household.members.none { it.accountId == accountId }
        LaunchedEffect(gone) { if (gone) close() }
        val member = rememberMember(accountId) ?: return
        RemoveMemberSheet(
            member,
            session.memberRemoval,
            me = accountId == data.people.accountId,
            onlyParent = household.members.count { it.isParent } == 1,
            onInvite = {
                navigator.open(Screen.Invite)
                close()
            },
            close,
        )
    }
}

/** La dernière valeur connue de [key] : ce qui vient de disparaître reste affiché le temps d'en sortir. */
@Composable
private fun <T : Any> rememberLast(key: Any, value: T?): T? {
    val last = remember(key) { mutableStateOf(value) }
    if (value != null) last.value = value
    return last.value
}
