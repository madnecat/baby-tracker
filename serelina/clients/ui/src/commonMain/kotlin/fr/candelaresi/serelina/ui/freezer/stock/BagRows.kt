package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.DayWheel
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.freezer.BagDraft
import fr.candelaresi.serelina.ui.freezer.ExpiryWheel
import fr.candelaresi.serelina.ui.freezer.NoteField
import fr.candelaresi.serelina.ui.freezer.ReferenceStepper
import fr.candelaresi.serelina.ui.freezer.firstFrozenOn
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bag_frozen_on
import fr.candelaresi.serelina.ui.resources.bag_note
import fr.candelaresi.serelina.ui.resources.bag_optional
import fr.candelaresi.serelina.ui.resources.bag_reference
import fr.candelaresi.serelina.ui.resources.bag_reference_max
import fr.candelaresi.serelina.ui.resources.bag_until_label
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.dayText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Les lignes d'une poche à corriger. Toucher une ligne ouvre son réglage dessous. */
private enum class BagRow { Reference, FrozenOn, Expiry, Note }

/** Numéro, dates et note (planche H5.10). [reference] : celui de la poche. [next] : le prochain libre. [onComplete] : voir [Typing]. */
@Composable
internal fun BagRows(bag: BagDraft, reference: Int, next: Int, today: LocalDate, note: TextFieldState, onComplete: (Boolean) -> Unit, onChange: (BagDraft) -> Unit) {
    // Une seule à la fois : deux roues ouvertes pousseraient les boutons hors de l'écran.
    var open by rememberSaveable { mutableStateOf<BagRow?>(null) }

    @Composable
    fun Row(row: BagRow, label: String, value: String, setting: @Composable () -> Unit) {
        ListRow(label, value = value, divider = open != row && row != BagRow.Note, expanded = open == row) { open = row.takeIf { it != open } }
        Appearing(Unit.takeIf { open == row }) {
            Column {
                Column(Modifier.padding(vertical = Space.m), Arrangement.spacedBy(Space.m)) { setting() }
                if (row != BagRow.Note) ListDivider()
            }
        }
    }
    ListCard {
        val number = bag.reference ?: reference
        Row(BagRow.Reference, stringResource(Res.string.bag_reference), "$number") {
            ReferenceStepper(number, next, onComplete) { onChange(bag.copy(reference = it)) }
            CardLabel(stringResource(Res.string.bag_reference_max, BagDraft.references(next).last))
        }
        val frozenOn = stringResource(Res.string.bag_frozen_on)
        Row(BagRow.FrozenOn, frozenOn, dayText(bag.frozenOn, today)) {
            // Une vieille poche garde sa date, même si la roue d'une nouvelle ne remonte pas si loin.
            DayWheel(bag.frozenOn, minOf(bag.frozenOn, firstFrozenOn(today))..today, frozenOn) { onChange(bag.frozenOn(it, true, today)) }
        }
        Row(BagRow.Expiry, stringResource(Res.string.bag_until_label), dayText(bag.expiry, today)) { ExpiryWheel(bag, today, onChange) }
        Row(BagRow.Note, stringResource(Res.string.bag_note), note.text.toString().ifBlank { stringResource(Res.string.bag_optional) }) { NoteField(note) }
    }
}
