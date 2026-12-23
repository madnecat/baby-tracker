package fr.candelaresi.serelina.ui.freezer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.VolumeStepper
import fr.candelaresi.serelina.ui.components.insetSurface
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.age_months
import fr.candelaresi.serelina.ui.resources.bag_another
import fr.candelaresi.serelina.ui.resources.bag_done
import fr.candelaresi.serelina.ui.resources.bag_expired
import fr.candelaresi.serelina.ui.resources.bag_first
import fr.candelaresi.serelina.ui.resources.bag_from_last
import fr.candelaresi.serelina.ui.resources.bag_number
import fr.candelaresi.serelina.ui.resources.bag_on
import fr.candelaresi.serelina.ui.resources.bag_quantity
import fr.candelaresi.serelina.ui.resources.bag_reference_taken
import fr.candelaresi.serelina.ui.resources.bag_save
import fr.candelaresi.serelina.ui.resources.bag_saved_until
import fr.candelaresi.serelina.ui.resources.bag_until
import fr.candelaresi.serelina.ui.resources.bag_until_months
import fr.candelaresi.serelina.ui.resources.bag_write
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.ic_snowflake
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayAndLongMonth
import fr.candelaresi.serelina.ui.units.volumeText
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** La toute première poche : de quoi partir. */
private const val START_ML = 100
private const val NOTE_MAX_LENGTH = 200

/** « Congeler une poche » (planches H2.20 et H2.27). [next] : son numéro. [lastMl] : la quantité de la dernière. */
@Composable
internal fun FreezeBagSheet(next: Int, lastMl: Int?, form: BagForm, onSaved: (FreezerBagResponse) -> Unit) {
    val today = LocalHouseholdClock.current.today()
    var bag by rememberSerializable(stateSerializer = BagDraft.serializer()) { mutableStateOf(BagDraft(lastMl ?: START_ML, today)) }
    val note = rememberTextFieldState()
    var typed by remember { mutableStateOf(true) }
    val number = form.pendingReference ?: next
    OwnsSending(form)
    OnDone(form, onSaved)

    val quantity = stringResource(Res.string.bag_quantity)
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        GroupName(quantity)
        VolumeStepper(bag.quantityMl, BagDraft.Quantities, quantity, { typed = it }) { bag = bag.copy(quantityMl = it) }
    }
    InfoNote(
        if (lastMl == null) stringResource(Res.string.bag_first)
        else stringResource(Res.string.bag_from_last, volumeText(BagDraft.Quantities.first), volumeText(BagDraft.Quantities.last)),
    )
    FrozenOnFields(bag, today) { bag = it }
    BagLabel(bag, number)
    BagDetails(bag, number, today, note, { typed = it }) { bag = it }
    if (form.problem.refusal == ErrorCode.FREEZER_REFERENCE_TAKEN) {
        // Aujourd'hui s'est rechargé : la note du dessus donne déjà le numéro suivant.
        InfoNote(stringResource(Res.string.bag_reference_taken), icon = Res.drawable.ic_circle_alert)
    } else NotSavedNote(form.problem)
    val expired = bag.expired(today)
    if (expired) InfoNote(stringResource(Res.string.bag_expired), icon = Res.drawable.ic_circle_alert)
    PrimaryButton(
        stringResource(Res.string.bag_save),
        { form.save(bag.toRequest(number, note.text.toString().take(NOTE_MAX_LENGTH))) },
        Modifier.fillMaxWidth(),
        enabled = !expired && typed,
        busy = form.sending,
    )
}

/** Ce qu'il faut écrire sur la poche : son numéro, et jusqu'à quand la donner. */
@Composable
private fun BagLabel(bag: BagDraft, next: Int) = Row(
    Modifier.fillMaxWidth().insetSurface(Shapes.field).padding(horizontal = Space.m, vertical = 10.dp).semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(Space.s),
) {
    val until = dayAndLongMonth(bag.expiry)
    Icon(Res.drawable.ic_snowflake, label = null, size = Sizes.iconSmall)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(Res.string.bag_number, bag.reference ?: next), style = Serelina.type.labelStrong)
        Text(
            if (bag.expiresOn == null) stringResource(Res.string.bag_until_months, until, pluralStringResource(Res.plurals.age_months, KEEP_MONTHS, KEEP_MONTHS))
            else stringResource(Res.string.bag_until, until),
            color = Serelina.colors.text2,
            style = Serelina.type.label,
        )
    }
}

/** « Poche n°13 enregistrée » (planche H2.21) : le numéro, en grand, tant qu'on a le feutre en main. */
@Composable
internal fun BagFrozenSheet(reference: Int, quantityMl: Int, expiresOn: LocalDate, onAnother: () -> Unit, close: () -> Unit) {
    Text(
        volumeText(quantityMl) + SEPARATOR + stringResource(Res.string.bag_saved_until, dayAndLongMonth(expiresOn)),
        color = Serelina.colors.text2,
        style = Serelina.type.body,
    )
    val line = Serelina.colors.text2
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.drawBehind {
            val dashes = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
            drawRoundRect(line, cornerRadius = CornerRadius(20.dp.toPx()), style = Stroke(Sizes.buttonLine.toPx(), pathEffect = dashes))
        }.padding(Space.xl),
        Arrangement.spacedBy(Space.xs),
        Alignment.CenterHorizontally,
    ) {
        Text(stringResource(Res.string.bag_write), color = Serelina.colors.text2, style = Serelina.type.body)
        Text("$reference", style = Serelina.type.timer)
        Text(stringResource(Res.string.bag_on), color = Serelina.colors.text2, style = Serelina.type.body)
    }
    SecondaryButton(stringResource(Res.string.bag_another), onAnother, Modifier.fillMaxWidth())
    PrimaryButton(stringResource(Res.string.bag_done), close, Modifier.fillMaxWidth())
}
