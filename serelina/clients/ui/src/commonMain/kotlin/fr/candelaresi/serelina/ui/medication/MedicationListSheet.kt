package fr.candelaresi.serelina.ui.medication

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.ActionRow
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.navigation.MedicationStep
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.resources.medication_add
import fr.candelaresi.serelina.ui.resources.medication_give
import fr.candelaresi.serelina.ui.resources.medication_give_hint
import fr.candelaresi.serelina.ui.resources.medication_given_at
import fr.candelaresi.serelina.ui.resources.medication_last_at
import fr.candelaresi.serelina.ui.resources.medication_none
import fr.candelaresi.serelina.ui.resources.medication_not_before
import fr.candelaresi.serelina.ui.resources.medication_not_today
import fr.candelaresi.serelina.ui.resources.medication_undo
import fr.candelaresi.serelina.ui.resources.possible_now
import fr.candelaresi.serelina.ui.resources.rule_on_demand
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/**
 * « Médicaments » (planche H2.13) : ce qui peut être donné maintenant, et ce qui attend. [canManage] : faux pour un
 * aidant. [onOpen] : une étape, et pour quelle fiche.
 */
@Composable
internal fun MedicationListSheet(list: MedicationList, doses: DoseForm, canManage: Boolean, onOpen: (MedicationStep, String?) -> Unit) {
    val state by list.list.collectAsState()
    OwnsSending(doses)
    // Une autre dose est trop proche, notée à l'instant par l'autre parent peut-être : une feuille le dit.
    OnDone(doses) { if (it is DoseOutcome.Warned) onOpen(MedicationStep.Warning, it.medicationId) }

    val medications = state.value ?: return NothingYet(state.problem, list::reload)
    val now = currentMinute()
    if (medications.isEmpty()) {
        Text(stringResource(Res.string.medication_none), color = Serelina.colors.text2, style = Serelina.type.body)
    } else {
        ListCard {
            medications.forEachIndexed { index, medication ->
                MedicationRow(medication, now, doses, onOpen, divider = index < medications.lastIndex)
            }
        }
    }
    NotSavedNote(doses.problem ?: state.problem)
    if (canManage) TextAction(stringResource(Res.string.medication_add), { onOpen(MedicationStep.Card, null) }, Modifier.fillMaxWidth(), icon = Res.drawable.ic_plus)
    if (medications.isNotEmpty()) InfoNote(stringResource(Res.string.medication_give_hint) + " " + adviceText(), icon = Res.drawable.ic_info)
}

@Composable
private fun MedicationRow(medication: MedicationResponse, now: Instant, doses: DoseForm, onOpen: (MedicationStep, String?) -> Unit, divider: Boolean) {
    val rule = DoseRule.of(medication, LocalHouseholdClock.current)
    val next = rule.nextPossible()?.takeIf { it > now }
    val quick = doses.quick.find { it.medicationId == medication.id }
    val busy = doses.sending && doses.medicationId == medication.id
    val last = medication.state.lastGivenAt?.let(Instant::parse)
    ActionRow(
        EventKind.Medication.icon,
        medication.shownName,
        when {
            quick != null -> stringResource(Res.string.medication_given_at, dayTime(quick.time, now, inSentence = true))
            next != null && last != null -> stringResource(Res.string.medication_given_at, dayTime(last, now, inSentence = true)) + SEPARATOR + agoText(last, now)
            medication.daily -> stringResource(Res.string.medication_not_today)
            else -> listOfNotNull(
                stringResource(if (rule.onDemand) Res.string.rule_on_demand else Res.string.possible_now),
                last?.let { stringResource(Res.string.medication_last_at, dayTime(it, now, inSentence = true)) },
            ).joinToString(SEPARATOR)
        },
        onClick = { onOpen(if (next != null) MedicationStep.Warning else MedicationStep.Dose, medication.id) },
        note = next?.takeIf { quick == null }?.let { stringResource(Res.string.medication_not_before, nextDoseText(medication, it, now)) },
        divider = divider,
        action = when {
            quick != null -> ({ TextAction(stringResource(Res.string.medication_undo), { doses.undo(quick) }, enabled = !doses.sending || busy) })
            next != null -> null
            else -> ({
                PrimaryButton(
                    stringResource(Res.string.medication_give),
                    // Sans dose habituelle, il faut d'abord la dire.
                    { if (medication.doseAmount == null) onOpen(MedicationStep.Dose, medication.id) else doses.give(medication) },
                    size = ButtonSize.Card,
                    // Une dose à la fois : on voit que celle-ci n'est pas partie.
                    enabled = !doses.sending || busy,
                    busy = busy,
                )
            })
        },
    )
}
