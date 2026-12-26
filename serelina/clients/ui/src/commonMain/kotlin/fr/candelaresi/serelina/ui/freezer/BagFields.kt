package fr.candelaresi.serelina.ui.freezer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.DayWheel
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.RecentDayChips
import fr.candelaresi.serelina.ui.components.Stepper
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.components.Typing
import fr.candelaresi.serelina.ui.freezer.stock.expiry
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bag_change
import fr.candelaresi.serelina.ui.resources.bag_expires_on
import fr.candelaresi.serelina.ui.resources.bag_frozen_on
import fr.candelaresi.serelina.ui.resources.bag_label
import fr.candelaresi.serelina.ui.resources.bag_note
import fr.candelaresi.serelina.ui.resources.bag_optional
import fr.candelaresi.serelina.ui.resources.bag_reference
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource

/** Jusqu'où remonte la roue de « Congelée le » : au-delà de 4 mois, une poche est périmée. */
private const val FROZEN_BACK_MONTHS = KEEP_MONTHS

/** Jusqu'où va la date limite : un congélateur à part garde le lait plus longtemps, sur avis de la maternité. */
private const val EXPIRY_AHEAD_MONTHS = 12

/** La plus vieille poche qu'on puisse encore noter. */
internal fun firstFrozenOn(today: LocalDate) = today.minus(FROZEN_BACK_MONTHS, DateTimeUnit.MONTH)

/** « Congelée le » : aujourd'hui, hier, ou un jour de la roue. */
@Composable
internal fun FrozenOnFields(bag: BagDraft, today: LocalDate, onChange: (BagDraft) -> Unit) =
    RecentDayChips(stringResource(Res.string.bag_frozen_on), bag.frozenOn, bag.otherDay, firstFrozenOn(today), today) { day, other ->
        onChange(bag.frozenOn(day, other, today))
    }

/** Ce qu'on change rarement, replié : le numéro et la date limite, puis la note. [onComplete] : voir [Typing]. */
@Composable
internal fun BagDetails(bag: BagDraft, next: Int, today: LocalDate, note: TextFieldState, onComplete: (Boolean) -> Unit, onChange: (BagDraft) -> Unit) {
    var labelOpen by rememberSaveable { mutableStateOf(false) }
    var noteOpen by rememberSaveable { mutableStateOf(false) }
    ListCard {
        ListRow(stringResource(Res.string.bag_label), value = stringResource(Res.string.bag_change), divider = !labelOpen) { labelOpen = !labelOpen }
        Appearing(Unit.takeIf { labelOpen }) {
            Column(Modifier.padding(vertical = Space.m), Arrangement.spacedBy(Space.m)) {
                GroupName(stringResource(Res.string.bag_reference))
                ReferenceStepper(bag.reference ?: next, next, onComplete) { onChange(bag.copy(reference = it)) }
                GroupName(stringResource(Res.string.bag_expires_on))
                ExpiryWheel(bag, today, onChange)
            }
        }
        ListRow(stringResource(Res.string.bag_note), value = stringResource(Res.string.bag_optional)) { noteOpen = !noteOpen }
        Appearing(Unit.takeIf { noteOpen }) {
            NoteField(note, Modifier.padding(vertical = Space.m))
        }
    }
}

/** Le numéro écrit sur la poche, jusqu'à dix de plus que le plus grand. [next] : le prochain libre. [onComplete] : voir [Typing]. */
@Composable
internal fun ReferenceStepper(number: Int, next: Int, onComplete: (Boolean) -> Unit, onChange: (Int) -> Unit) {
    val references = BagDraft.references(next)
    Stepper(
        "$number",
        "",
        "1",
        stringResource(Res.string.bag_reference),
        { onChange(number - 1) },
        { onChange(number + 1) },
        canDecrease = number > references.first,
        canIncrease = number < references.last,
        typing = Typing(fits = { (it.toIntOrNull() ?: Int.MAX_VALUE) <= references.last }, onComplete) { typed ->
            val read = typed.toIntOrNull()?.takeIf { it in references }
            read?.let(onChange)
            read != null
        },
    )
}

/** La date limite : au plus tôt aujourd'hui, une poche périmée ne se note pas. */
@Composable
internal fun ExpiryWheel(bag: BagDraft, today: LocalDate, onChange: (BagDraft) -> Unit) {
    val first = maxOf(today, bag.frozenOn)
    DayWheel(bag.expiry, first..first.plus(EXPIRY_AHEAD_MONTHS, DateTimeUnit.MONTH), stringResource(Res.string.bag_expires_on)) { onChange(bag.copy(expiresOn = it)) }
}

@Composable
internal fun NoteField(note: TextFieldState, modifier: Modifier = Modifier) = TextField(
    note,
    stringResource(Res.string.bag_note),
    modifier,
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
)
