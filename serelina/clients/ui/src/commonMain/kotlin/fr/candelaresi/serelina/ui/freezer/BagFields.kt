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
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.Stepper
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.components.Typing
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.bag_change
import fr.candelaresi.serelina.ui.resources.bag_expires_on
import fr.candelaresi.serelina.ui.resources.bag_frozen_on
import fr.candelaresi.serelina.ui.resources.bag_label
import fr.candelaresi.serelina.ui.resources.bag_note
import fr.candelaresi.serelina.ui.resources.bag_optional
import fr.candelaresi.serelina.ui.resources.bag_reference
import fr.candelaresi.serelina.ui.resources.child_today
import fr.candelaresi.serelina.ui.resources.child_yesterday
import fr.candelaresi.serelina.ui.resources.log_other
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

/** « Congelée le » : aujourd'hui, hier, ou un jour de la roue. */
@Composable
internal fun FrozenOnFields(bag: BagDraft, today: LocalDate, onChange: (BagDraft) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    val title = stringResource(Res.string.bag_frozen_on)
    GroupName(title)
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    Column {
        SingleChoiceChips(
            listOf(stringResource(Res.string.child_today), stringResource(Res.string.child_yesterday), stringResource(Res.string.log_other)),
            when {
                bag.otherDay -> 2
                bag.frozenOn == today -> 0
                bag.frozenOn == yesterday -> 1
                else -> null
            },
            { index -> onChange(bag.frozenOn(if (index == 0) today else if (index == 1) yesterday else bag.frozenOn, other = index == 2, today)) },
        )
        Appearing(bag.frozenOn.takeIf { bag.otherDay }) { day ->
            DayWheel(day, today.minus(FROZEN_BACK_MONTHS, DateTimeUnit.MONTH)..today, title, Modifier.padding(top = Space.m)) {
                if (bag.otherDay) onChange(bag.frozenOn(it, other = true, today))
            }
        }
    }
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
                val references = BagDraft.references(next)
                val number = bag.reference ?: next
                val label = stringResource(Res.string.bag_reference)
                GroupName(label)
                Stepper(
                    "$number",
                    "",
                    "1",
                    label,
                    { onChange(bag.copy(reference = number - 1)) },
                    { onChange(bag.copy(reference = number + 1)) },
                    canDecrease = number > references.first,
                    canIncrease = number < references.last,
                    typing = Typing(fits = { (it.toIntOrNull() ?: Int.MAX_VALUE) <= references.last }, onComplete) { typed ->
                        val read = typed.toIntOrNull()?.takeIf { it in references }
                        if (read != null) onChange(bag.copy(reference = read))
                        read != null
                    },
                )
                val limit = stringResource(Res.string.bag_expires_on)
                GroupName(limit)
                val first = maxOf(today, bag.frozenOn)
                DayWheel(bag.expiry, first..first.plus(EXPIRY_AHEAD_MONTHS, DateTimeUnit.MONTH), limit) { onChange(bag.copy(expiresOn = it)) }
            }
        }
        ListRow(stringResource(Res.string.bag_note), value = stringResource(Res.string.bag_optional)) { noteOpen = !noteOpen }
        Appearing(Unit.takeIf { noteOpen }) {
            TextField(
                note,
                stringResource(Res.string.bag_note),
                Modifier.padding(vertical = Space.m),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            )
        }
    }
}
