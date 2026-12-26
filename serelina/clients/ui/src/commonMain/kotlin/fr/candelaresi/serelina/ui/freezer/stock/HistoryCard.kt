package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.RowAction
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.history_all
import fr.candelaresi.serelina.ui.resources.history_less
import fr.candelaresi.serelina.ui.resources.history_title
import fr.candelaresi.serelina.ui.resources.history_undo
import fr.candelaresi.serelina.ui.resources.history_undo_spoken
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.units.volumeText
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Au-delà, il faut les demander. Le serveur en garde trente. */
private const val HISTORY_SHOWN = 5

/** Les poches sorties, jetées ou périmées (planche H5.21). « Annuler » reste une heure sur une poche décongelée. */
@Composable
internal fun HistoryCard(freezer: FreezerResponse, undo: ThawUndo) {
    if (freezer.history.isEmpty()) return
    var all by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.parse(freezer.today)
    val now = currentMinute()
    val shown = if (all) freezer.history else freezer.history.take(HISTORY_SHOWN)
    val more = freezer.history.size > HISTORY_SHOWN
    OwnsSending(undo)
    OnDone(undo) {}
    GroupName(stringResource(Res.string.history_title), Modifier.padding(start = Space.xs, top = Space.s))
    StockProblemNote(undo.problem)
    ListCard(Modifier.animateContentSize()) {
        shown.forEachIndexed { index, bag ->
            val undoable = bag.undoableUntil?.let { Instant.parse(it) > now } ?: false
            ListRow(
                volumeText(bag.quantityMl),
                detail = historyText(bag, today),
                mark = { ReferenceMark(bag.reference, pale = true) },
                pale = true,
                divider = more || index < shown.lastIndex,
                end = if (undoable) ({
                    // Un seul envoi à la fois : un second appui se perdrait.
                    RowAction(
                        stringResource(Res.string.history_undo),
                        stringResource(Res.string.history_undo_spoken, bag.reference),
                        { undo.undo(listOf(bag.id)) },
                        enabled = !undo.sending,
                    )
                }) else null,
            )
        }
        if (more) ListRow(stringResource(if (all) Res.string.history_less else Res.string.history_all), expanded = all) { all = !all }
    }
}
