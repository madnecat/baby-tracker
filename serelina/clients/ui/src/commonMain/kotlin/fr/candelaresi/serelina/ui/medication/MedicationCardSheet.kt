package fr.candelaresi.serelina.ui.medication

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.event.medicationName
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.card_exists
import fr.candelaresi.serelina.ui.resources.card_open
import fr.candelaresi.serelina.ui.resources.card_possible_at
import fr.candelaresi.serelina.ui.resources.card_possible_now
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.resources.log_save
import fr.candelaresi.serelina.ui.resources.medication_add_action
import fr.candelaresi.serelina.ui.resources.medication_remove
import fr.candelaresi.serelina.ui.resources.remove_action
import fr.candelaresi.serelina.ui.resources.remove_text
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import org.jetbrains.compose.resources.stringResource

/** La fiche d'un médicament (planches H2.15, H2.16, H2.25 et H2.26). [medication] : `null` pour en ajouter un. [personName] : pour qui. */
@Composable
internal fun MedicationCardSheet(
    medication: MedicationResponse?,
    known: List<MedicationResponse>,
    personName: String,
    form: MedicationCardForm,
    onOpen: (MedicationResponse) -> Unit,
    onRemove: () -> Unit,
    onDone: () -> Unit,
) {
    val name = rememberTextFieldState(medication?.name.orEmpty())
    var card by rememberSerializable(stateSerializer = MedicationCard.serializer()) { mutableStateOf(medication?.let(MedicationCard::of) ?: MedicationCard()) }
    var typed by remember { mutableStateOf(true) }
    OwnsSending(form)
    OnDone(form) { onDone() }

    val typedName = name.text.toString()
    if (medication == null || card.typed) NameFields(card, name, changing = medication != null) { card = it }
    val named = card.recognized(typedName, Presets.associateWith { medicationName(it, it) })
    val existing = named.existingIn(known.filter { it.id != medication?.id }, typedName, named.preset?.let { medicationName(it, it) })
    if (existing != null) return ExistingCard(existing, personName) { onOpen(existing) }

    DoseFields(card, medication?.doseUnit, { typed = it }) { card = it }
    RhythmFields(card, medication?.intervalMinutes) { card = it }
    // Sans écart entre l'écart et le maximum : caché, il ne doit rien ajouter.
    Appearing(card.takeIf { it.asksLimit }) { LimitFields(it, medication?.maxDosesPer24h) { changed -> card = changed } }
    InfoNote(listOfNotNull(medication?.let { possibleText(it, card) }, adviceText()).joinToString(" "), icon = Res.drawable.ic_info)
    // Une fiche déjà enregistrée garde son nom tel quel.
    val request = (if (medication == null) named else card).toRequest(typedName)
    SaveButton(
        form,
        { request?.let { form.save(medication?.id, it) } },
        enabled = request != null && typed,
        text = stringResource(if (medication == null) Res.string.medication_add_action else Res.string.log_save),
    )
    if (medication != null) TextAction(stringResource(Res.string.medication_remove), onRemove, Modifier.fillMaxWidth())
}

/** « Possible maintenant : dernière prise à 2:10. », d'après la règle qu'on est en train de changer. */
@Composable
private fun possibleText(medication: MedicationResponse, card: MedicationCard): String? {
    val last = medication.doses.maxOrNull() ?: return null
    val now = currentMinute()
    val changed = medication.copy(
        intervalMinutes = card.intervalMinutes,
        daily = card.daily,
        maxDosesPer24h = card.maxDosesPer24h,
    )
    val next = DoseRule.of(changed, LocalHouseholdClock.current).nextPossible()
    return if (next == null || next <= now) stringResource(Res.string.card_possible_now, dayTime(last, now, inSentence = true))
    else stringResource(Res.string.card_possible_at, nextDoseText(changed, next, now), dayTime(last, now, inSentence = true))
}

/** « Le paracétamol est déjà dans la liste » : deux fiches ne verraient pas les prises l'une de l'autre. */
@Composable
private fun ExistingCard(existing: MedicationResponse, personName: String, onOpen: () -> Unit) {
    InfoNote(stringResource(Res.string.card_exists, existing.shownName, personName), icon = Res.drawable.ic_info)
    PrimaryButton(stringResource(Res.string.card_open), onOpen, Modifier.fillMaxWidth())
}

/** « Retirer le paracétamol ? » (planche H2.17). Rien n'est perdu : pas de rouge. */
@Composable
internal fun RemoveMedicationSheet(medication: MedicationResponse, personName: String, form: MedicationCardForm, onCancel: () -> Unit, onDone: () -> Unit) {
    OwnsSending(form)
    OnDone(form) { onDone() }
    Text(stringResource(Res.string.remove_text, medication.shownName, personName), style = Serelina.type.body)
    SaveButton(form, { form.remove(medication.id) }, text = stringResource(Res.string.remove_action))
    SecondaryButton(stringResource(Res.string.log_cancel), onCancel, Modifier.fillMaxWidth())
}
