package fr.candelaresi.serelina.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.ChoiceTile
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.diaper_consistency
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Couche » (planche H2.7). La consistance ne se demande que s'il y a des selles. */
@Composable
internal fun DiaperSheet(entries: EntryForm, close: () -> Unit) {
    val id = rememberEntryId()
    var diaper by rememberSaveable { mutableStateOf<Diaper?>(null) }
    var consistency by rememberSaveable { mutableStateOf<Consistency?>(null) }
    var moment by rememberMoment()
    OwnsSending(entries)
    ClosesOnSaved(entries, id, close)

    // Sans écart entre les tuiles et la consistance : cachée, elle ne doit rien ajouter.
    Column {
        EqualRow(Modifier.fillMaxWidth().selectableGroup(), gap = 10.dp) {
            Diaper.entries.forEach { ChoiceTile(stringResource(it.label), it == diaper, { diaper = it }) }
        }
        Appearing(diaper?.takeIf { it.dirty }) {
            Column(Modifier.padding(top = Space.l), Arrangement.spacedBy(Space.m)) {
                GroupName(stringResource(Res.string.diaper_consistency))
                SingleChoiceChips(
                    Consistency.entries.map { stringResource(it.label) },
                    consistency?.ordinal,
                    { index -> consistency = Consistency.entries[index].takeIf { it != consistency } },
                )
            }
        }
    }
    MomentPicker(moment, { moment = it })
    SaveButton(entries, { diaper?.let { entries.save(EntryDraft.diaper(id, moment, it, consistency)) } }, enabled = diaper != null)
}
