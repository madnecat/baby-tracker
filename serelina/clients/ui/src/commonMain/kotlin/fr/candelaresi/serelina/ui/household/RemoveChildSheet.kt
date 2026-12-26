package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.child.CONTRACTIONS
import fr.candelaresi.serelina.ui.components.AlertButton
import fr.candelaresi.serelina.ui.components.Checkbox
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SwitchRow
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.main.isExpected
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.profile_hide_contractions
import fr.candelaresi.serelina.ui.resources.profile_hide_contractions_detail
import fr.candelaresi.serelina.ui.resources.profile_remove_agree
import fr.candelaresi.serelina.ui.resources.profile_remove_backups
import fr.candelaresi.serelina.ui.resources.profile_remove_confirm
import fr.candelaresi.serelina.ui.resources.profile_remove_expected_confirm
import fr.candelaresi.serelina.ui.resources.profile_remove_expected_text
import fr.candelaresi.serelina.ui.resources.profile_remove_text
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/**
 * « Supprimer le profil de Charlie ? » (planche H5.17), le geste le plus lourd du Foyer : une case à cocher, et du rouge.
 * [exportFirst] : le bouton qui garde une copie avant.
 */
@Composable
internal fun RemoveChildSheet(child: MePerson, form: ChildRemoval, close: () -> Unit, exportFirst: @Composable () -> Unit) {
    OwnsSending(form)
    OnDone(form) { close() }
    var agreed by rememberSaveable { mutableStateOf(false) }
    Text(stringResource(Res.string.profile_remove_text), style = Serelina.type.body)
    InfoNote(stringResource(Res.string.profile_remove_backups), icon = Res.drawable.ic_info)
    Checkbox(stringResource(Res.string.profile_remove_agree), agreed, { agreed = it }, Modifier.fillMaxWidth())
    NotSavedNote(form.problem)
    AlertButton(stringResource(Res.string.profile_remove_confirm), { form.remove(child.id) }, Modifier.fillMaxWidth(), enabled = agreed, busy = form.sending)
    exportFirst()
    TextAction(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}

/** « Retirer ce profil ? » d'un enfant à venir (planche H5.19) : une grossesse peut s'arrêter, l'écran reste sobre. */
@Composable
internal fun RemoveExpectedSheet(child: MePerson, people: People, form: ChildRemoval, close: () -> Unit) {
    OwnsSending(form)
    OnDone(form) { close() }
    // Plus d'enfant à venir : la fonction n'a peut-être plus de raison d'être.
    val tracking = people.parents.filter { CONTRACTIONS in it.features }.map { it.id }
        .takeIf { people.children.none { other -> other.isExpected && other.id != child.id } }.orEmpty()
    var hide by rememberSaveable { mutableStateOf(true) }
    Text(stringResource(Res.string.profile_remove_expected_text), style = Serelina.type.body)
    if (tracking.isNotEmpty()) {
        SwitchRow(stringResource(Res.string.profile_hide_contractions), hide, { hide = it }, detail = stringResource(Res.string.profile_hide_contractions_detail))
    }
    SaveButton(form, { form.remove(child.id, tracking.takeIf { hide }.orEmpty()) }, text = stringResource(Res.string.profile_remove_expected_confirm))
    SecondaryButton(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}
