package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.ui.components.AlertButton
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.member_quit_confirm
import fr.candelaresi.serelina.ui.resources.member_quit_sheet
import fr.candelaresi.serelina.ui.resources.member_quit_text
import fr.candelaresi.serelina.ui.resources.member_remove_confirm
import fr.candelaresi.serelina.ui.resources.member_remove_sheet
import fr.candelaresi.serelina.ui.resources.member_remove_text
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/**
 * « Retirer Nounou ? » (planche H5.6), ou « Quitter le foyer ? » (planche H5.14). [onInvite] : le dernier parent doit
 * d'abord en inviter un autre. [exportFirst] : le bouton qui garde une copie avant de partir.
 */
@Composable
internal fun RemoveMemberSheet(
    member: HouseholdMember,
    form: MemberRemoval,
    me: Boolean,
    onlyParent: Boolean,
    onInvite: () -> Unit,
    close: () -> Unit,
    exportFirst: @Composable () -> Unit,
) {
    OwnsSending(form)
    OnDone(form) { close() }
    // L'autre parent vient de partir.
    if (me && onlyParent) return OnlyParent(onInvite)
    Text(stringResource(if (me) Res.string.member_quit_text else Res.string.member_remove_text), style = Serelina.type.body)
    if (member.isParent) InfoNote(stringResource(if (me) Res.string.member_quit_sheet else Res.string.member_remove_sheet), icon = Res.drawable.ic_info)
    NotSavedNote(form.problem)
    AlertButton(
        stringResource(if (me) Res.string.member_quit_confirm else Res.string.member_remove_confirm),
        { form.remove(member.accountId) },
        Modifier.fillMaxWidth(),
        busy = form.sending,
    )
    if (me) {
        exportFirst()
        TextAction(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
    } else SecondaryButton(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}
