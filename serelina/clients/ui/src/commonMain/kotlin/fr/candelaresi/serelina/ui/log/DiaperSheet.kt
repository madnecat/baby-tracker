package fr.candelaresi.serelina.ui.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton

/** « Couche » (planche H2.7). La consistance ne se demande que s'il y a des selles. */
@Composable
internal fun DiaperSheet(entries: EntryForm, close: () -> Unit) {
    val id = rememberEntryId()
    var diaper by rememberSaveable { mutableStateOf<Diaper?>(null) }
    var consistency by rememberSaveable { mutableStateOf<Consistency?>(null) }
    var moment by rememberMoment()
    OwnsSending(entries)
    ClosesOnSaved(entries, id, close)

    DiaperChoices(diaper, { diaper = it }, consistency, { consistency = it })
    MomentPicker(moment, { moment = it })
    SaveButton(entries, { diaper?.let { entries.save(EntryDraft.diaper(id, moment, it, consistency)) } }, enabled = diaper != null)
}
