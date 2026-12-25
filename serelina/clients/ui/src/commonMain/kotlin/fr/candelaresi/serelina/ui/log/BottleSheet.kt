package fr.candelaresi.serelina.ui.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.VolumeStepper
import fr.candelaresi.serelina.ui.event.contents
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bottle_contents
import fr.candelaresi.serelina.ui.resources.bottle_first
import fr.candelaresi.serelina.ui.resources.bottle_from_last
import fr.candelaresi.serelina.ui.resources.bottle_from_last_at
import fr.candelaresi.serelina.ui.resources.bottle_like_last_at
import fr.candelaresi.serelina.ui.resources.log_volume
import fr.candelaresi.serelina.ui.time.listTime
import org.jetbrains.compose.resources.stringResource

/** Sans biberon noté : de quoi partir, en ml. */
private const val START_ML = 100

internal val Volumes = 1..1000

/** « Biberon » (planche H2.8). [lastMl] : le volume du dernier ; [last] : ce dernier biberon, si Aujourd'hui le connaît. */
@Composable
internal fun BottleSheet(lastMl: Int?, last: EventResponse?, entries: EntryForm, close: () -> Unit) {
    val id = rememberEntryId()
    var volume by rememberSaveable { mutableIntStateOf(lastMl ?: START_ML) }
    var contents by rememberSaveable { mutableStateOf(BottleContents.of(last?.contents)) }
    var moment by rememberMoment()
    var typed by remember { mutableStateOf(true) }
    OwnsSending(entries)
    ClosesOnSaved(entries, id, close)

    GroupName(stringResource(Res.string.log_volume))
    VolumeStepper(volume, Volumes, stringResource(Res.string.log_volume), { typed = it }) { volume = it }
    InfoNote(
        when {
            lastMl == null -> stringResource(Res.string.bottle_first)
            last != null -> stringResource(if (last.contents == null) Res.string.bottle_from_last_at else Res.string.bottle_like_last_at, listTime(last.start))
            else -> stringResource(Res.string.bottle_from_last)
        },
    )
    GroupName(stringResource(Res.string.bottle_contents))
    SingleChoiceChips(BottleContents.entries.map { stringResource(it.label) }, contents?.ordinal, { contents = BottleContents.entries[it].takeIf { it != contents } })
    MomentPicker(moment, { moment = it })
    SaveButton(entries, { entries.save(EntryDraft.bottle(id, moment, volume, contents)) }, enabled = typed)
}
