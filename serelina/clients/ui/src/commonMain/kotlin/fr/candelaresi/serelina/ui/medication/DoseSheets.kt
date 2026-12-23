package fr.candelaresi.serelina.ui.medication

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.event.doseAmount
import fr.candelaresi.serelina.ui.event.doseUnit
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.log.EntryDraft
import fr.candelaresi.serelina.ui.log.MomentPicker
import fr.candelaresi.serelina.ui.log.SaveButton
import fr.candelaresi.serelina.ui.log.StartsFresh
import fr.candelaresi.serelina.ui.log.rememberEntryId
import fr.candelaresi.serelina.ui.log.rememberMoment
import fr.candelaresi.serelina.ui.log.rememberOptionalMoment
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.dose
import fr.candelaresi.serelina.ui.resources.dose_next
import fr.candelaresi.serelina.ui.resources.dose_no_usual
import fr.candelaresi.serelina.ui.resources.dose_save
import fr.candelaresi.serelina.ui.resources.dose_save_without
import fr.candelaresi.serelina.ui.resources.dose_usual
import fr.candelaresi.serelina.ui.resources.ic_history
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.late_dose_choose
import fr.candelaresi.serelina.ui.resources.late_dose_note
import fr.candelaresi.serelina.ui.resources.late_dose_when
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.medication_card
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlinx.serialization.builtins.nullable
import org.jetbrains.compose.resources.stringResource

/** Sans « Maintenant » : cette dose-là est déjà donnée. */
private val GivenAgo = listOf(10, 30, 60)

/** Une dose (planches H2.14 et H2.24) : sa quantité, son heure, et ce qu'elle change pour la suivante. */
@Composable
internal fun DoseSheet(medication: MedicationResponse, doses: DoseForm, onCard: (() -> Unit)?, onWarned: () -> Unit, close: () -> Unit) {
    val id = rememberEntryId()
    val dose = rememberDose(medication)
    var moment by rememberMoment()
    StartsFresh(doses)
    OnDone(doses) { if (it is DoseOutcome.Warned) onWarned() else if ((it as? DoseOutcome.Saved)?.draftId == id) close() }

    DoseStepper(dose.value, medication.doseUnit, stringResource(Res.string.dose), optional = medication.doseAmount == null) { dose.value = it }
    InfoNote(stringResource(if (medication.doseAmount == null) Res.string.dose_no_usual else Res.string.dose_usual), icon = Res.drawable.ic_info)
    MomentPicker(moment, { moment = it })
    RuleRow(medication, onCard)
    val now = currentMinute()
    val at = moment.at(now)
    val next = DoseRule.of(medication, LocalHouseholdClock.current).nextPossible(at)
    Text(
        listOfNotNull(next?.let { stringResource(Res.string.dose_next, dayTime(at, now), dayTime(it, now)) }, adviceText()).joinToString(" "),
        color = Serelina.colors.text2,
        style = Serelina.type.label,
    )
    SaveButton(
        doses,
        { doses.save(EntryDraft.dose(id, moment, medication, dose.value), warned = false) },
        text = stringResource(if (dose.value == null) Res.string.dose_save_without else Res.string.dose_save),
    )
}

/** « Dose déjà donnée » (planche H2.23) : après « Trop tôt », noter quand même une autre dose, en disant quand. */
@Composable
internal fun LateDoseSheet(medication: MedicationResponse, doses: DoseForm, onCancel: () -> Unit, close: () -> Unit) {
    val id = rememberEntryId()
    val dose = rememberDose(medication)
    var moment by rememberOptionalMoment()
    StartsFresh(doses)
    OnDone(doses) { if ((it as? DoseOutcome.Saved)?.draftId == id) close() }

    val now = currentMinute()
    val last = medication.doses.maxOrNull()
    if (last != null) InfoNote(stringResource(Res.string.late_dose_note, medication.shownName, dayTime(last, now)), icon = Res.drawable.ic_history)
    MomentPicker(moment, { moment = it }, stringResource(Res.string.late_dose_when), GivenAgo)
    DoseStepper(dose.value, medication.doseUnit, stringResource(Res.string.dose), optional = medication.doseAmount == null) { dose.value = it }
    Text(adviceText(), color = Serelina.colors.text2, style = Serelina.type.label)
    SaveButton(
        doses,
        { moment?.let { doses.save(EntryDraft.dose(id, it, medication, dose.value), warned = true) } },
        enabled = moment != null,
        text = stringResource(if (moment == null) Res.string.late_dose_choose else Res.string.dose_save),
    )
    TextAction(stringResource(Res.string.log_cancel), onCancel, Modifier.fillMaxWidth())
}

/** « Toutes les 6 h · 4 par 24 h » et le chemin vers la fiche. [onCard] : `null` pour un aidant, qui ne la change pas. */
@Composable
private fun RuleRow(medication: MedicationResponse, onCard: (() -> Unit)?) {
    val rule = ruleText(medication).replaceFirstChar { it.uppercase() }
    ListCard { if (onCard == null) ListRow(rule) else ListRow(rule, value = stringResource(Res.string.medication_card), onClick = onCard) }
}

/** La dose de la fiche, à changer pour cette fois seulement. */
@Composable
private fun rememberDose(medication: MedicationResponse): MutableState<Dose?> =
    rememberSerializable(medication.id, stateSerializer = Dose.serializer().nullable) { mutableStateOf(Dose.of(medication.doseAmount)) }
